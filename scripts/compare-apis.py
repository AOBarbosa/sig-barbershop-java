#!/usr/bin/env python3
"""Comparação lado a lado da API Python original com a API Java (issue #51).

As duas APIs precisam estar no ar, partindo do MESMO seed (db/seed.sql do original no MySQL da
API Python; SeedLoader na API Java com REPOSITORY=memory, ou o seed MySQL do projeto Java). O
script envia a mesma sequência de requisições às duas, na mesma ordem, e compara status HTTP e
corpo JSON (inclusive a ordem das chaves). Cada diferença esperada aponta para um item de
docs/DIVERGENCES.md; qualquer outra diferença é "não documentada" e faz o script falhar.

Uso:
    python3 scripts/compare-apis.py --python http://localhost:8001 --java http://localhost:8002 \\
        [--report docs/verification/PARIDADE.md]

Saída: 0 = nenhuma diferença fora do DIVERGENCES.md; 1 = há diferença não documentada; 2 = erro.
Só a biblioteca padrão do Python 3 é usada.

Como subir as duas APIs (o roteiro altera dados: recarregue o seed antes de cada execução):

    # API Python original: MySQL com api/app/db/schema.sql + seed.sql do projeto original, e
    cd <sig-babershop>/api && DB_HOST=127.0.0.1 DB_PORT=3306 DB_USER=... DB_PASSWORD=... \
        DB_NAME=sig_barbershop JWT_SECRET=... uvicorn app.main:app --port 8001
    # API Java, em memória (o SeedLoader reproduz o mesmo seed)
    JWT_SECRET=... API_PORT=8002 java -cp target/classes br.ufrn.sigbarbershop.app.Main
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from http.cookiejar import CookieJar
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Rotas do inventário (MIGRATION_PLAN §4.1): o roteiro precisa exercitar todas.
ROUTES = 73

# Campos cujo valor é "agora" no servidor: comparados só quanto à presença.
VOLATILE_KEYS = {"data_movimentacao"}

USERS = {
    "admin": ("roberto@email.com", "admin123"),
    "func": ("marcos@email.com", "func123"),
    "cli": ("carlos@email.com", "cliente123"),
}


@dataclass
class Step:
    """Uma requisição do roteiro. ``div``: item do DIVERGENCES.md quando a diferença é esperada."""

    route: str
    role: str | None
    method: str
    path: str
    body: object = None
    save: dict[str, str] = field(default_factory=dict)  # variável -> chave do JSON de resposta
    div: str | None = None
    note: str = ""


# Monday 2026-12-14: barber 6 works 08-18, barber 7 09-17 (seed).
MON = "2026-12-14"

STEPS: list[Step] = [
    # ---- leitura: saúde, autenticação, pessoas -------------------------------------------
    Step("#1", None, "GET", "/health"),
    Step("#5", "admin", "GET", "/auth/me"),
    Step("#5", "func", "GET", "/auth/me"),
    Step("#5", "cli", "GET", "/auth/me"),
    Step("#5", None, "GET", "/auth/me"),
    Step("#2", None, "POST", "/auth/login", {"email": "roberto@email.com", "senha": "errada"}),
    Step("#2", None, "POST", "/auth/login", {"email": "roberto@email.com"}),
    Step("#6", None, "GET", "/pessoas", div="P1"),
    Step("#6", "cli", "GET", "/pessoas", div="P1"),
    Step("#6", "func", "GET", "/pessoas"),
    Step("#7", None, "GET", "/pessoas/1", div="P1"),
    Step("#7", None, "GET", "/pessoas/7", div="P1"),
    Step("#7", "func", "GET", "/pessoas/1"),
    Step("#7", "func", "GET", "/pessoas/99"),
    Step("#7", "func", "GET", "/pessoas/abc", div="F2"),
    Step("#8", None, "GET", "/pessoas/1/telefones", div="P1"),
    Step("#8", "func", "GET", "/pessoas/1/telefones"),
    Step("#12", "func", "GET", "/telefones/1/84991110001"),
    Step("#12", "func", "GET", "/telefones/1/000"),
    # ---- clientes, pontos e caixas ----------------------------------------------------------
    Step("#16", "func", "GET", "/clientes"),
    Step("#16", "cli", "GET", "/clientes"),
    Step("#17", "func", "GET", "/clientes/1"),
    Step("#17", "func", "GET", "/clientes/99"),
    Step("#21", "cli", "GET", "/clientes/1/pontos"),
    Step("#21", "cli", "GET", "/clientes/2/pontos"),
    Step("#21", "func", "GET", "/clientes/2/pontos"),
    Step("#22", "func", "GET", "/clientes/2/pontos/historico", div="N2"),
    Step("#23", "admin", "GET", "/caixas"),
    Step("#23", "func", "GET", "/caixas", div="N1"),
    Step("#24", "admin", "GET", "/caixas/5"),
    Step("#24", "admin", "GET", "/caixas/1"),
    # ---- barbeiros e disponibilidades -------------------------------------------------------
    Step("#27", None, "GET", "/barbeiros"),
    Step("#27", "admin", "GET", "/barbeiros"),
    Step("#28", None, "GET", "/barbeiros/7"),
    Step("#28", "admin", "GET", "/barbeiros/7"),
    Step("#28", None, "GET", "/barbeiros/99"),
    Step("#29", None, "GET", "/barbeiros/6/disponibilidades"),
    Step("#29", None, "GET", "/barbeiros/99/disponibilidades"),
    Step("#30", None, "GET", "/barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59", div="P3"),
    Step("#30", None, "GET", "/barbeiros/7/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59", div="P3"),
    Step("#30", None, "GET", "/barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00"),
    Step("#36", None, "GET", "/disponibilidades/1"),
    Step("#36", None, "GET", "/disponibilidades/99"),
    # ---- catálogo ---------------------------------------------------------------------------
    Step("#40", None, "GET", "/servicos"),
    Step("#41", None, "GET", "/servicos/4"),
    Step("#41", None, "GET", "/servicos/99"),
    Step("#42", None, "GET", "/servicos/1/historico"),
    Step("#46", None, "GET", "/produtos"),
    Step("#46", "admin", "GET", "/produtos"),
    Step("#47", None, "GET", "/produtos/1"),
    Step("#48", None, "GET", "/produtos/1/historico"),
    Step("#48", "admin", "GET", "/produtos/1/historico"),
    # ---- atendimentos, vendas e fidelidade (leitura) ----------------------------------------
    Step("#52", "cli", "GET", "/atendimentos"),
    Step("#52", "func", "GET", "/atendimentos"),
    Step("#52", None, "GET", "/atendimentos"),
    Step("#53", "cli", "GET", "/atendimentos/1"),
    Step("#53", "cli", "GET", "/atendimentos/2"),
    Step("#53", "func", "GET", "/atendimentos/99"),
    Step("#54", "func", "GET", "/atendimentos/2/servicos"),
    Step("#61", "func", "GET", "/vendas"),
    Step("#61", "cli", "GET", "/vendas"),
    Step("#62", "func", "GET", "/vendas/2"),
    Step("#66", "func", "GET", "/vendas/2/produtos"),
    Step("#69", "func", "GET", "/fidelidades"),
    Step("#70", "func", "GET", "/fidelidades/5"),
    Step("#70", "func", "GET", "/fidelidades/99"),
    # ---- pessoas e telefones (escrita) -----------------------------------------------------
    Step("#9", None, "POST", "/pessoas", {"nome": "Anonimo"}, div="P1"),
    Step("#9", "func", "POST", "/pessoas", {}),
    Step("#9", "func", "POST", "/pessoas",
         {"nome": "Paridade Um", "cpf": "90000000001", "email": "p1@email.com", "data_nascimento": "2000-01-02"},
         save={"p1": "id_pessoa"}),
    Step("#9", "func", "POST", "/pessoas", {"nome": "Paridade Dup", "cpf": "90000000001"}),
    Step("#9", "func", "POST", "/pessoas", {"nome": "Paridade Admin", "admin": True}, div="P1"),
    Step("#10", "func", "PUT", "/pessoas/{p1}", {"nome": "Paridade Um Alterada", "email": None}),
    Step("#10", "func", "PUT", "/pessoas/{p1}", {"email": "carlos@email.com"}),
    Step("#13", "func", "POST", "/telefones", {"PESSOA_id_pessoa": "{p1}", "telefone": "84990000001"}),
    Step("#13", "func", "POST", "/telefones", {"PESSOA_id_pessoa": "{p1}", "telefone": "84990000001"}, div="N9"),
    Step("#13", "func", "POST", "/telefones", {"PESSOA_id_pessoa": 99, "telefone": "84990000009"}),
    Step("#14", "func", "PUT", "/telefones/{p1}/84990000001", {"telefone": "84990000002"}),
    Step("#14", "func", "PUT", "/telefones/{p1}/000", {"telefone": "84990000003"}),
    Step("#15", "func", "DELETE", "/telefones/{p1}/84990000002"),
    # ---- clientes e caixas (escrita) --------------------------------------------------------
    Step("#18", "func", "POST", "/clientes", {"PESSOA_id_pessoa": "{p1}", "preferencias": "Curto"}),
    Step("#18", "func", "POST", "/clientes", {"PESSOA_id_pessoa": "{p1}"}),
    Step("#11", "func", "DELETE", "/pessoas/{p1}"),
    Step("#20", "func", "DELETE", "/clientes/{p1}"),
    Step("#20", "func", "DELETE", "/clientes/1"),
    Step("#19", "func", "POST", "/clientes/completo",
         {"nome": "Paridade Dois", "email": "p2@email.com", "preferencias": "Barba", "observacoes": "Obs"},
         save={"p2": "id_pessoa"}, div="N4"),
    Step("#3", None, "POST", "/auth/registrar-cliente",
         {"nome": "Paridade Tres", "email": "p3@email.com", "senha": "segredo123", "preferencias": "Curto"},
         save={"p3": "id_pessoa"}),
    Step("#3", None, "POST", "/auth/registrar-cliente", {"nome": "Dup", "email": "p3@email.com", "senha": "segredo123"}),
    Step("#3", None, "POST", "/auth/registrar-cliente", {"nome": "Curta", "email": "p4@email.com", "senha": "123"}),
    Step("#25", "func", "POST", "/caixas", {"PESSOA_id_pessoa": "{p1}"}),
    Step("#25", "admin", "POST", "/caixas", {"PESSOA_id_pessoa": "{p1}"}),
    Step("#25", "admin", "POST", "/caixas", {"PESSOA_id_pessoa": "{p1}"}),
    Step("#26", "admin", "DELETE", "/caixas/{p1}"),
    Step("#26", "admin", "DELETE", "/caixas/5"),
    Step("#11", "func", "DELETE", "/pessoas/{p1}"),
    Step("#11", "func", "DELETE", "/pessoas/{p1}"),
    # ---- barbeiros e disponibilidades (escrita) ---------------------------------------------
    Step("#32", "admin", "POST", "/barbeiros/completo",
         {"nome": "Paridade Barbeiro", "email": "pb@email.com", "apelido": "PB", "comissao_percentual": 33.33},
         save={"b1": "id_pessoa"}),
    Step("#31", "admin", "POST", "/barbeiros", {"PESSOA_id_pessoa": "{b1}"}),
    Step("#31", "func", "POST", "/barbeiros", {"PESSOA_id_pessoa": "{p2}"}),
    Step("#34", "admin", "PUT", "/barbeiros/{b1}", {"apelido": None}),
    Step("#33", "admin", "PUT", "/barbeiros/{b1}/completo", {"nome": "Paridade Barbeiro 2", "comissao_percentual": 40}),
    Step("#37", "func", "POST", "/disponibilidades",
         {"BARBEIRO_PESSOA_id_pessoa": "{b1}", "dia_semana": "SEGUNDA", "hora_inicio": "08:00", "hora_fim": "12:00",
          "ativo": False}, save={"d1": "id_disponibilidade"}, div="N8"),
    Step("#37", "func", "POST", "/disponibilidades",
         {"BARBEIRO_PESSOA_id_pessoa": "{b1}", "dia_semana": "SEGUNDA", "hora_inicio": "11:00", "hora_fim": "14:00"}),
    Step("#37", "func", "POST", "/disponibilidades",
         {"BARBEIRO_PESSOA_id_pessoa": "{b1}", "dia_semana": "TERCA", "hora_inicio": "12:00", "hora_fim": "08:00"}),
    Step("#38", "func", "PUT", "/disponibilidades/{d1}", {"hora_fim": "13:00", "ativo": True}, div="N13"),
    Step("#38", "func", "PUT", "/disponibilidades/{d1}", {"hora_inicio": "14:00"}, div="N13"),
    Step("#39", "func", "DELETE", "/disponibilidades/{d1}"),
    Step("#35", "admin", "DELETE", "/barbeiros/{b1}"),
    Step("#35", "admin", "DELETE", "/barbeiros/6"),
    # ---- catálogo (escrita) -----------------------------------------------------------------
    Step("#43", "func", "POST", "/servicos",
         {"nome": "Paridade Servico", "preco": "30.00", "duracao_em_minutos": 30, "pontos_gerados": 5},
         save={"s1": "id_servico"}),
    Step("#44", "func", "PUT", "/servicos/{s1}", {"preco": "32.50"}),
    Step("#42", None, "GET", "/servicos/{s1}/historico", div="F1"),
    Step("#45", "func", "DELETE", "/servicos/{s1}", div="N3"),
    Step("#45", "func", "DELETE", "/servicos/1", div="N3"),
    Step("#49", "func", "POST", "/produtos",
         {"nome": "Paridade Produto", "categoria": "Teste", "preco_venda": "10.00", "preco_custo": "4.00"},
         save={"pr1": "id_produto"}),
    Step("#50", "func", "PUT", "/produtos/{pr1}", {"categoria": None, "preco_venda": "11.00"}),
    Step("#51", "func", "DELETE", "/produtos/{pr1}", div="N3"),
    # ---- fidelidade (escrita) ---------------------------------------------------------------
    Step("#71", "func", "POST", "/fidelidades", {"PRODUTO_id_produto": 4, "pontos_acumulados": 2, "pontos_uso": 20},
         save={"f1": "id_fidelidade"}),
    Step("#71", "func", "POST", "/fidelidades", {"SERVICO_id_servico": 1, "PRODUTO_id_produto": 1}),
    Step("#72", "func", "PUT", "/fidelidades/{f1}", {"pontos_acumulados": 3}),
    Step("#71", "func", "POST", "/fidelidades", {"PRODUTO_id_produto": 1, "pontos_acumulados": 1}, div="N7"),
    Step("#71", "func", "POST", "/fidelidades", {"PRODUTO_id_produto": 99, "pontos_acumulados": 1}, div="N9"),
    # ---- vendas (antes dos atendimentos: a API Python cria venda ao concluir) -----------------
    Step("#63", "func", "POST", "/vendas",
         {"CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": 5, "data_hora": f"{MON}T09:00:00",
          "forma_pagamento": "PIX", "desconto": "5.00"}, save={"v1": "id_venda"}),
    Step("#67", "func", "POST", "/vendas/{v1}/produtos", {"PRODUTO_id_produto": 4, "quantidade": 2}),
    Step("#67", "func", "POST", "/vendas/{v1}/produtos", {"PRODUTO_id_produto": 4, "quantidade": 1}),
    Step("#67", "func", "POST", "/vendas/{v1}/produtos", {"PRODUTO_id_produto": 1, "quantidade": 1}),
    Step("#68", "func", "DELETE", "/vendas/{v1}/produtos/1"),
    Step("#66", "func", "GET", "/vendas/{v1}/produtos"),
    Step("#62", "func", "GET", "/vendas/{v1}", div="N5"),
    Step("#64", "func", "PATCH", "/vendas/{v1}/status", {"status": "PAGA"}, div="N5"),
    Step("#21", "func", "GET", "/clientes/3/pontos"),
    Step("#64", "func", "PATCH", "/vendas/{v1}/status", {"status": "PAGA"}, div="P2"),
    Step("#64", "func", "PATCH", "/vendas/{v1}/status", {"status": "ESTORNADA"}, div="N5"),
    Step("#21", "func", "GET", "/clientes/3/pontos", div="D3",
         note="Estorno: a API Java lança um USA compensatório com os pontos que a venda gerou; a Python não mexe nos pontos."),
    Step("D3", "func", "POST", "/clientes/3/pontos/resgates", {"FIDELIDADE_id_fidelidade": "{f1}", "VENDA_id_venda": "{v1}"},
         div="D3", note="Rota aditiva, só na API Java: o saldo (4) não cobre o custo da regra (20)."),
    Step("#67", "func", "POST", "/vendas/{v1}/produtos", {"PRODUTO_id_produto": 2, "quantidade": 1}, div="N6"),
    Step("#65", "func", "DELETE", "/vendas/{v1}", div="N3"),
    Step("#73", "func", "DELETE", "/fidelidades/{f1}", div="N3"),
    # ---- atendimentos (escrita) -------------------------------------------------------------
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T10:00:00"},
         save={"a1": "id_atendimento"}),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 2, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T11:00:00"}),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T10:00:00"}),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T07:00:00"}),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T17:45:00"}, div="D4"),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T12:00:00",
          "status": "CONCLUIDO"}, div="P2"),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T13:00:00",
          "extra": 1}),
    Step("#55", "cli", "POST", "/atendimentos/{a1}/servicos", {"SERVICO_id_servico": 4}),
    Step("#55", "cli", "POST", "/atendimentos/{a1}/servicos", {"SERVICO_id_servico": 4}),
    Step("#54", "cli", "GET", "/atendimentos/{a1}/servicos"),
    Step("#57", "cli", "POST", "/atendimentos",
         {"CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": 6, "data_hora_inicio": f"{MON}T10:30:00"}, div="P3"),
    Step("#30", None, "GET", f"/barbeiros/6/horarios-ocupados?inicio={MON}T00:00:00&fim={MON}T23:59:59", div="P3"),
    Step("#58", "func", "PUT", "/atendimentos/{a1}", {"observacoes": "Paridade"}),
    Step("#59", "func", "PATCH", "/atendimentos/{a1}/status", {"status": "CONCLUIDO"}, div="P2"),
    Step("#59", "func", "PATCH", "/atendimentos/{a1}/status", {"status": "EM_EXECUCAO"}),
    Step("#59", "func", "PATCH", "/atendimentos/{a1}/status", {"status": "CONCLUIDO"}),
    Step("#21", "func", "GET", "/clientes/1/pontos", div="P2"),
    Step("#59", "func", "PATCH", "/atendimentos/{a1}/status", {"status": "CONCLUIDO"}, div="P2"),
    Step("#56", "func", "DELETE", "/atendimentos/{a1}/servicos/4", div="P7a"),
    Step("#60", "func", "DELETE", "/atendimentos/{a1}", div="D1"),
    Step("#60", "func", "DELETE", "/atendimentos/99"),
    # ---- logout -----------------------------------------------------------------------------
    Step("#4", None, "POST", "/auth/logout"),
]


class Api:
    """Uma das APIs, com um cookie jar por papel e as variáveis capturadas (ids criados)."""

    def __init__(self, name: str, base: str):
        self.name = name
        self.base = base.rstrip("/")
        self.jars: dict[str | None, CookieJar] = {None: CookieJar()}
        self.vars: dict[str, object] = {}

    def login_all(self) -> None:
        for role, (email, password) in USERS.items():
            self.jars[role] = CookieJar()
            status, _, _ = self.request(role, "POST", "/auth/login", {"email": email, "senha": password})
            if status != 200:
                raise SystemExit(f"{self.name}: login de {role} falhou ({status})")

    def request(self, role: str | None, method: str, path: str, body: object = None) -> tuple[int, str, str]:
        data = None if body is None else json.dumps(body).encode()
        req = urllib.request.Request(self.base + path, data=data, method=method)
        if data is not None:
            req.add_header("Content-Type", "application/json")
        opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jars[role]))
        try:
            with opener.open(req, timeout=30) as resp:
                return resp.status, resp.headers.get("Content-Type", ""), resp.read().decode()
        except urllib.error.HTTPError as e:
            return e.code, e.headers.get("Content-Type", ""), e.read().decode()


def fill(value: object, variables: dict[str, object]) -> object:
    """Substitui ``{var}`` em textos e corpos; ``"{var}"`` sozinho vira o valor (int)."""
    if isinstance(value, str):
        m = re.fullmatch(r"\{(\w+)\}", value)
        if m and m.group(1) in variables:
            return variables[m.group(1)]
        return re.sub(r"\{(\w+)\}", lambda mm: str(variables.get(mm.group(1), mm.group(0))), value)
    if isinstance(value, dict):
        return {k: fill(v, variables) for k, v in value.items()}
    if isinstance(value, list):
        return [fill(v, variables) for v in value]
    return value


ID_KEY = re.compile(r"(^id_|_id_)")


def normalize(status: int, content_type: str, text: str, variables: dict[str, object]) -> object:
    """Corpo comparável: JSON com a ordem das chaves; 422 só com (type, loc); 500 sem corpo.
    Ids criados no roteiro viram o nome da variável (``<p1>``), porque cada API numera os seus."""
    if status >= 500:
        return "<erro 500>"
    if not text:
        return None
    try:
        data = json.loads(text, object_pairs_hook=lambda pairs: [("{", pairs)])
    except json.JSONDecodeError:
        return text
    if status == 422:
        plain = json.loads(text)
        detail = plain.get("detail") if isinstance(plain, dict) else None
        if isinstance(detail, list):
            return {"422": sorted((d.get("type"), json.dumps(d.get("loc"))) for d in detail)}
    names = {v: k for k, v in variables.items() if isinstance(v, int)}
    return mask(data, names)


def mask(value: object, names: dict[int, str]) -> object:
    if isinstance(value, list) and len(value) == 1 and isinstance(value[0], tuple) and value[0][0] == "{":
        return [("{", [(k, masked(k, v, names)) for k, v in value[0][1]])]
    if isinstance(value, list):
        return [mask(v, names) for v in value]
    return value


def masked(key: str, value: object, names: dict[int, str]) -> object:
    if key in VOLATILE_KEYS and value is not None:
        return "<agora>"
    if ID_KEY.search(key) and isinstance(value, int) and value in names:
        return f"<{names[value]}>"
    return mask(value, names)


def plain(value: object) -> object:
    """Volta a forma normalizada para JSON legível (para o relatório)."""
    if isinstance(value, list) and len(value) == 1 and isinstance(value[0], tuple) and value[0][0] == "{":
        return {k: plain(v) for k, v in value[0][1]}
    if isinstance(value, list):
        return [plain(v) for v in value]
    return value


def capture(api: Api, step: Step, text: str) -> None:
    if not step.save:
        return
    try:
        data = json.loads(text)
    except json.JSONDecodeError:
        return
    for var, key in step.save.items():
        node = data
        if isinstance(node, dict) and key not in node:  # {"cliente":..., "pessoa":...} etc.
            for inner in node.values():
                if isinstance(inner, dict) and key in inner:
                    node = inner
                    break
        if isinstance(node, dict) and key in node:
            api.vars[var] = node[key]


def short(value: object, limit: int = 300) -> str:
    text = json.dumps(plain(value), ensure_ascii=False)
    return text if len(text) <= limit else text[:limit] + "…"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--python", default="http://localhost:8001")
    parser.add_argument("--java", default="http://localhost:8002")
    parser.add_argument("--report", default=str(ROOT / "docs/verification/PARIDADE.md"))
    args = parser.parse_args()

    covered = {int(st.route[1:]) for st in STEPS if st.route.startswith("#")}
    missing = sorted(set(range(1, ROUTES + 1)) - covered)
    if missing:
        print(f"rotas do inventário sem passo no roteiro: {missing}")
        return 2

    py, java = Api("python", args.python), Api("java", args.java)
    for api in (py, java):
        api.login_all()

    rows, undocumented, expected_equal = [], 0, 0
    for i, step in enumerate(STEPS, 1):
        results = []
        for api in (py, java):
            path = fill(step.path, api.vars)
            body = fill(step.body, api.vars)
            status, ctype, text = api.request(step.role, step.method, path, body)
            capture(api, step, text)
            results.append((status, normalize(status, ctype, text, api.vars)))
        (ps, pb), (js, jb) = results
        same = ps == js and pb == jb
        if same and step.div:
            verdict, expected_equal = "igual (divergência esperada não ocorreu)", expected_equal + 1
        elif same:
            verdict = "igual"
        elif step.div:
            verdict = f"divergência documentada ({step.div})"
        else:
            verdict, undocumented = "**DIFERENÇA NÃO DOCUMENTADA**", undocumented + 1
        rows.append((i, step, ps, js, pb, jb, same, verdict))

    total = len(rows)
    equal = sum(1 for r in rows if r[6])
    documented = sum(1 for r in rows if not r[6] and r[1].div)
    lines = [
        "# Comparação lado a lado: API Python × API Java",
        "",
        "Gerado por `scripts/compare-apis.py` (issue #51). As duas APIs partem do mesmo seed e recebem a "
        "mesma sequência de requisições; compara-se o status HTTP e o corpo JSON, inclusive a ordem das chaves. "
        "Normalizações: campos com o instante atual (`data_movimentacao`) só quanto à presença; erros 422 só "
        "pelos pares (`type`, `loc`) — o texto das mensagens de validação é aproximado (F2 do "
        "[`DIVERGENCES.md`](../DIVERGENCES.md)); erros 500 só pelo status (F3).",
        "",
        f"- Passos: **{total}** (as 73 rotas do inventário, várias com mais de um papel ou caso de erro, mais a rota aditiva de resgate)",
        f"- Iguais: **{equal}**",
        f"- Divergências documentadas: **{documented}**",
        f"- Diferenças não documentadas: **{undocumented}**",
        "",
        "| # | Rota | Papel | Requisição | Python | Java | Resultado |",
        "|---:|---|---|---|---:|---:|---|",
    ]
    for i, step, ps, js, _, _, _, verdict in rows:
        lines.append(f"| {i} | {step.route} | {step.role or 'anônimo'} | `{step.method} {step.path}` | {ps} | {js} | {verdict} |")
    lines += ["", "## Diferenças", ""]
    for i, step, ps, js, pb, jb, same, verdict in rows:
        if same:
            continue
        lines += [f"### Passo {i}: `{step.method} {step.path}` ({step.role or 'anônimo'}) — {verdict}", ""]
        if step.note:
            lines += [step.note, ""]
        lines += [f"- Python `{ps}`: `{short(pb)}`", f"- Java `{js}`: `{short(jb)}`", ""]

    Path(args.report).write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{total} passos: {equal} iguais, {documented} divergências documentadas, "
          f"{undocumented} não documentadas -> {args.report}")
    for i, step, ps, js, pb, jb, same, verdict in rows:
        if not same and not step.div:
            print(f"  passo {i} {step.method} {step.path} [{step.role}] python={ps} java={js}")
            print(f"     py:   {short(pb, 220)}")
            print(f"     java: {short(jb, 220)}")
    return 1 if undocumented else 0


if __name__ == "__main__":
    sys.exit(main())
