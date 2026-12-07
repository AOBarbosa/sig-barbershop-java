#!/usr/bin/env python3
"""Gera os diagramas de classes (PlantUML) a partir do código Java atual (issue #40).

Uso, a partir da raiz do repositório:

    python3 scripts/class-diagram.py            # escreve docs/entrega/02-*.puml
    python3 scripts/class-diagram.py --png      # e também os PNGs (requer `plantuml` e Graphviz)

Lê os fontes de domain/, repository/ e service/ com expressões regulares (o código segue as
diretrizes do projeto: uma classe pública por arquivo, membros indentados com 4 espaços). Extrai
declarações, campos de instância, constantes de enum, componentes de record, atributos de modelo
das interfaces (``//@ public model instance``) e as invariantes JML (``//@ public invariant``).
Os diagramas mostram só os atributos principais, sem métodos (veja ``main_fields``). Só a
biblioteca padrão do Python 3 é usada.

Saídas:
  docs/entrega/02-diagrama-classes.puml        três diagramas: domínio, repositórios, serviços
  docs/entrega/02-diagrama-classes-nucleo.puml para slide: modelo do domínio e núcleo verificado
"""

from __future__ import annotations

import os
import re
import subprocess
import sys
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/br/ufrn/sigbarbershop"
OUT = ROOT / "docs/entrega"

# Núcleo verificado: as regras de negócio do domínio (o pacote inteiro é provado pelo ESC, docs/verification/RESULTS.md).
CORE = [
    "Money", "Percentage",
    "PriceEntry", "ServicePriceEntry", "ProductPriceEntry", "PriceHistory",
    "Sale", "SaleItem", "SaleStatus",
    "Appointment", "AppointmentItem", "AppointmentStatus",
    "LoyaltyRule", "LoyaltyCalculator", "PointsLedger", "PointsMovement",
    "Availability", "AvailabilityPolicy", "TimeRange", "DateTimeInterval",
]

DECL = re.compile(
    r"^public\s+(?:(?:final|abstract|sealed)\s+)*(class|enum|interface|record)\s+(\w+)"
    r"(<[^{]*?>)?\s*(\((?P<components>[^)]*)\))?"
    r"(?:\s+extends\s+(?P<extends>[\w<>, ]+?))?"
    r"(?:\s+implements\s+(?P<implements>[\w<>, ]+?))?\s*\{",
    re.S | re.M,
)
FIELD = re.compile(r"^    private\s+(?!static)(?:final\s+)?(?P<type>[\w<>\[\], ?]+?)\s+(?P<name>\w+)\s*(?:=[^;]*)?;", re.M)
METHOD = re.compile(
    r"^    public\s+(?P<mods>(?:(?:static|final|synchronized|abstract|default)\s+)*)"
    r"(?:<[^>]+>\s+)?(?P<ret>[\w<>\[\], ?.]+?\s+)?(?P<name>\w+)\s*\((?P<params>[^)]*)\)",
    re.M,
)
IFACE_METHOD = re.compile(
    r"^    (?:(?:default|static)\s+)?(?P<ret>[\w<>\[\], ?.]+?)\s+(?P<name>\w+)\s*\((?P<params>[^)]*)\)\s*;", re.M
)
JML_BLOCK = re.compile(r"/\*@.*?@\*/", re.S)
# Referências por id entre entidades do domínio (o domínio guarda ids, não objetos): campo -> classe.
ID_REFS = {
    "personId": "Person", "clientId": "Customer", "barberId": "Barber", "cashierId": "Cashier",
    "serviceId": "ServiceOffering", "productId": "Product", "ruleId": "LoyaltyRule",
    "saleId": "Sale", "appointmentId": "Appointment",
}
# Invariantes de representação omitidas no slide (continuam no código e no diagrama completo).
TECHNICAL = re.compile(r"^id >= 0$|\\typeof|\] != null\)$|items\.length|entries\.length")
# Modelo do domínio para slide: as entidades, seus atributos principais e como se relacionam.
MODEL = [
    "Person", "Customer", "Barber", "Cashier", "Phone", "Availability",
    "ServiceOffering", "Product", "PriceHistory", "PriceEntry", "ServicePriceEntry", "ProductPriceEntry",
    "Appointment", "AppointmentItem", "Sale", "SaleItem", "LoyaltyRule", "PointsMovement",
]
# Linhas do diagrama do núcleo (cada linha é uma fileira no slide).
CORE_ROWS = [
    ["Money", "Percentage", "PriceEntry", "ServicePriceEntry", "ProductPriceEntry", "PriceHistory"],
    ["Sale", "SaleItem", "SaleStatus", "Appointment", "AppointmentItem", "AppointmentStatus"],
    ["LoyaltyRule", "LoyaltyCalculator", "PointsLedger", "PointsMovement"],
    ["Availability", "AvailabilityPolicy", "TimeRange", "DateTimeInterval"],
]


@dataclass
class JavaType:
    package: str
    kind: str
    name: str
    generics: str = ""
    extends: list[str] = field(default_factory=list)
    implements: list[str] = field(default_factory=list)
    fields: list[tuple[str, str]] = field(default_factory=list)
    methods: list[str] = field(default_factory=list)
    constants: list[str] = field(default_factory=list)
    invariants: list[str] = field(default_factory=list)


def clean(text: str) -> str:
    """Remove comentários JML em bloco e anotações, para os tipos ficarem limpos."""
    text = JML_BLOCK.sub("", text)
    text = re.sub(r"@\w+(\([^)]*\))?\s*", "", text)
    return re.sub(r"\s+", " ", text).strip()


def simple_params(params: str) -> str:
    parts = [clean(p) for p in split_top(params) if clean(p)]
    return ", ".join(p.rsplit(" ", 1)[0] if " " in p else p for p in parts)


def split_top(text: str) -> list[str]:
    """Divide por vírgulas fora de < >."""
    out, depth, cur = [], 0, ""
    for ch in text:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        if ch == "," and depth == 0:
            out.append(cur)
            cur = ""
        else:
            cur += ch
    if cur.strip():
        out.append(cur)
    return out


def invariants(source: str) -> list[str]:
    """Junta as linhas ``//@ public invariant`` com as continuações ``//@`` seguintes."""
    result, current = [], None
    for line in source.splitlines():
        stripped = line.strip()
        if stripped.startswith("//@ public invariant"):
            if current:
                result.append(current)
            current = stripped[len("//@ public invariant"):].strip()
        elif current is not None and stripped.startswith("//@") and not re.match(r"//@\s*(public|also|requires|ensures|pure)", stripped):
            current += " " + stripped[3:].strip()
        else:
            if current:
                result.append(current)
            current = None
    if current:
        result.append(current)
    return [re.sub(r"\s+", " ", i).rstrip(";") for i in result]


def parse(path: Path, package: str) -> JavaType | None:
    original = path.read_text(encoding="utf-8")
    # Comentários JML em bloco (/*@ spec_public @*/, /*@ nullable @*/) ficam entre os modificadores
    # e o tipo; sem eles, as expressões regulares de campo e método funcionam.
    source = re.sub(r"/\*@.*?@\*/[ \t]*", "", original, flags=re.S)
    m = DECL.search(source)
    if not m:
        return None
    kind, name, generics = m.group(1), m.group(2), (m.group(3) or "")
    t = JavaType(package, kind, name, clean(generics))
    if m.group("extends"):
        t.extends = [clean(x).split("<")[0] for x in split_top(m.group("extends"))]
    if m.group("implements"):
        t.implements = [clean(x).split("<")[0] for x in split_top(m.group("implements"))]
    if kind == "record" and m.group("components"):
        for comp in split_top(m.group("components")):
            c = clean(comp)
            if " " in c:
                typ, fname = c.rsplit(" ", 1)
                t.fields.append((fname, typ))
    body = source[m.end():]
    if kind == "enum":
        head = body.split(";", 1)[0]
        head = re.sub(r"\([^()]*\)", "", head)  # argumentos das constantes, ex.: CLIENT(1, "cliente")
        t.constants = [c.strip() for c in head.split(",") if re.fullmatch(r"\s*[A-Z_][A-Z0-9_]*\s*", c)]
    for fm in FIELD.finditer(body):
        t.fields.append((fm.group("name"), clean(fm.group("type"))))
    pattern = IFACE_METHOD if kind == "interface" else METHOD
    seen = set()
    for mm in pattern.finditer(body):
        mname = mm.group("name")
        if mname in ("equals", "hashCode", "toString") or mname in seen and kind != "interface":
            continue
        seen.add(mname)
        ret = clean(mm.group("ret") or "")
        params = simple_params(mm.group("params"))
        static = "{static} " if "static" in (mm.groupdict().get("mods") or "") else ""
        if mname == name and not ret:
            t.methods.append(f"{static}<<create>> {mname}({params})")
        else:
            t.methods.append(f"{static}{mname}({params}){(' : ' + ret) if ret else ''}")
    t.invariants = invariants(original)
    if kind == "interface":
        for typ, fname in re.findall(r"//@\s*public\s+model\s+instance\s+(\\?[\w<>]+)\s+(\w+)\s*;", original):
            t.fields.append((fname, "<<model>> " + typ.lstrip("\\")))
    return t


def load(package: str) -> dict[str, JavaType]:
    types = {}
    for path in sorted((SRC / package).glob("*.java")):
        if path.name == "package-info.java":
            continue
        t = parse(path, package)
        if t:
            types[t.name] = t
    return types


def referenced(typ: str, names: set[str]) -> tuple[str, str] | None:
    """Tipo do projeto citado pelo campo e a multiplicidade (1, 0..1 ou *)."""
    many = "[]" in typ or typ.startswith("List<") or typ.startswith("Set<")
    for n in sorted(names, key=len, reverse=True):
        if re.search(rf"\b{n}\b", typ):
            return n, "*" if many else "1"
    return None


def render_type(t: JavaType, with_members: bool = True, with_invariants: bool = False) -> list[str]:
    stereo = {"enum": "enum", "interface": "interface", "record": "class"}.get(t.kind, "class")
    abstract = "abstract " if t.kind == "class" and "DomainException" == t.name else ""
    tag = " <<record>>" if t.kind == "record" else ""
    lines = [f"{abstract}{stereo} {t.name}{t.generics}{tag} {{"]
    if with_members:
        lines += [f"  {c}" for c in t.constants]
        lines += [f"  - {n} : {ty}" if t.kind != "record" else f"  + {n} : {ty}" for n, ty in main_fields(t)]
    if with_invariants and t.invariants:
        shown = [i for i in t.invariants if not TECHNICAL.search(i)]
        if shown:
            lines.append("  ==")
            lines += [f"  <size:11><i>inv: {readable(i)}</i></size>" for i in shown]
    lines.append("}")
    return lines


def main_fields(t: JavaType) -> list[tuple[str, str]]:
    """Os atributos principais: sem os campos que só existem para a prova (docs/jml-notes.md, R7).
    Saem ``size`` (tamanho lógico dos arrays), as cópias numéricas de datas e horas (``startDay``
    quando há ``startDate``, ``startSecond`` quando há ``start``) e ``hasEnd`` quando há ``endDate``."""
    names = {n for n, _ in t.fields}
    kept = []
    for name, typ in t.fields:
        if name == "size" and t.kind != "record":
            continue
        if name == "hasEnd" and "endDate" in names:
            continue
        base = re.sub(r"(Day|Second)$", "", name)
        if base != name and (base in names or base + "Date" in names):
            continue
        kept.append((name, typ))
    return kept


def readable(invariant: str) -> str:
    """Quantificadores JML como símbolos (e sem barra invertida, que o PlantUML trataria como escape)."""
    text = invariant.replace("\\forall ", "∀ ").replace("\\exists ", "∃ ")
    return text.replace("\\", "")


def relations(types: dict[str, JavaType], visible: set[str], by_id: bool = False) -> list[str]:
    """Herança, composição/associação por tipo de campo e, com ``by_id``, as referências por id
    (``Appointment.clientId`` -> ``Customer``), desenhadas tracejadas com o nome do campo."""
    out = []
    for t in types.values():
        if t.name not in visible:
            continue
        for parent in t.extends + t.implements:
            if parent in visible:
                arrow = "..|>" if parent in t.implements else "--|>"
                out.append(f"{t.name} {arrow} {parent}")
        done = set()
        for _, typ in t.fields:
            ref = referenced(typ, visible - {t.name})
            if ref and ref[0] not in done and ref[0] not in t.extends:
                done.add(ref[0])
                if t.kind in ("class", "record") and ref[1] == "*":
                    out.append(f'{t.name} "1" *-- "{ref[1]}" {ref[0]}')
                else:
                    out.append(f"{t.name} --> {ref[0]}")
        if by_id:
            for name, typ in t.fields:
                target = ID_REFS.get(name)
                if typ == "int" and target in visible and target != t.name:
                    out.append(f"{t.name} ..> {target} : {name}")
    return out


HEADER = """skinparam classAttributeIconSize 0
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam class {
  BackgroundColor #FDFDFD
  BorderColor #555555
}
hide empty members"""


def grid(names: list[str], per_row: int) -> list[str]:
    """Ligações ocultas que quebram uma lista longa de classes em fileiras de ``per_row``."""
    return [f"{names[i]} -[hidden]down- {names[i + per_row]}" for i in range(len(names) - per_row)]


def diagram(name: str, title: str, packages: list[tuple[str, dict[str, JavaType], bool]],
            extra: list[str] | None = None, invariants: bool = False, members: bool = True,
            per_row: int = 0, by_id: bool = False, header_extra: str = "") -> str:
    visible = {n for _, ts, _ in packages for n in ts}
    lines = [f"@startuml {name}"] + ([f"title {title}"] if title else []) + [HEADER, header_extra, ""]
    for label, ts, show in packages:
        if label:
            lines.append(f'package "{label}" {{')
        for t in ts.values():
            lines += ["  " + line for line in render_type(t, members and show, invariants)]
        if label:
            lines.append("}")
    all_types = {k: v for _, ts, _ in packages for k, v in ts.items()}
    lines += relations(all_types, visible, by_id)
    lines += extra or []
    if per_row:
        for _, ts, _ in packages:
            lines += grid(list(ts), per_row)
    lines.append("@enduml")
    return "\n".join(lines) + "\n"


def main() -> None:
    domain = load("domain")
    repos = load("repository")
    services = load("service")

    noise = {"DomainMessages"}
    exceptions = {n: t for n, t in domain.items() if n.endswith("Exception")}
    entities = {n: t for n, t in domain.items() if n not in exceptions and n not in noise}

    commands = {n: t for n, t in services.items() if t.kind == "record"}
    svc = {n: t for n, t in services.items() if t.kind != "record" and n != "PersonRules"}

    # 1) Domínio completo
    dom = diagram("02-dominio", "SIG Barbershop — domínio (br.ufrn.sigbarbershop.domain)",
                  [("domain", entities, True), ("exceções (HTTP)", exceptions, False)], per_row=8,
                  by_id=True)

    # 2) Interfaces de repositório (contratos com atributos de modelo) e as entidades que guardam
    stored = {n: t for n, t in repos.items()}
    repo_targets = []
    for r in stored.values():
        target = r.name.replace("Repository", "")
        if target in domain:
            repo_targets.append(f"{r.name} ..> {target} : guarda")
    rep = diagram("02-repositorios", "SIG Barbershop — interfaces de repositório (br.ufrn.sigbarbershop.repository)",
                  [("repository", stored, True),
                   ("domain", {n: domain[n] for n in sorted({x.split(' ')[2] for x in repo_targets})}, False)],
                  extra=repo_targets, per_row=6)

    # 3) Serviços: os atributos de cada serviço são os repositórios que ele usa (injetados pelo
    # construtor), sem setas, para o diagrama não virar um emaranhado.
    ser = diagram("02-servicos", "SIG Barbershop — serviços (br.ufrn.sigbarbershop.service)",
                  [("service", svc, True), ("comandos e visões (records)", commands, False)], per_row=5)

    full = OUT / "02-diagrama-classes.puml"
    full.write_text(
        "' Gerado por scripts/class-diagram.py a partir do código atual. Não edite à mão.\n"
        "' Três diagramas: domínio, interfaces de repositório e serviços.\n\n" + dom + "\n" + rep + "\n" + ser,
        encoding="utf-8")

    # 4) Núcleo verificado, para slide: só nomes e invariantes
    core = {n: domain[n] for n in CORE if n in domain}
    rows = []
    for upper, lower in zip(CORE_ROWS, CORE_ROWS[1:]):
        rows.append(f"{upper[0]} -[hidden]down- {lower[0]}")
    nucleo = diagram("02-nucleo-verificado",
                     "Núcleo verificado com OpenJML (ESC) — classes e invariantes de negócio",
                     [("domain (núcleo verificado)", core, False)], extra=rows, invariants=True, members=False)
    model = {n: domain[n] for n in MODEL if n in domain}
    # Sem título nem moldura: a vista vai num slide, que já tem o título.
    modelo = diagram("02-modelo-dominio", "",
                     [("", model, True)], by_id=True,
                     header_extra="left to right direction\nskinparam linetype polyline\nskinparam nodesep 15\nskinparam ranksep 170\nscale 2")
    (OUT / "02-diagrama-classes-nucleo.puml").write_text(
        "' Gerado por scripts/class-diagram.py a partir do código atual. Não edite à mão.\n"
        "' Dois diagramas para slide: o modelo do domínio e o núcleo verificado com as invariantes.\n\n"
        + modelo + "\n" + nucleo,
        encoding="utf-8")

    print(f"domínio: {len(entities)} tipos + {len(exceptions)} exceções; repositórios: {len(stored)}; "
          f"serviços: {len(svc)} + {len(commands)} records; núcleo: {len(core)}")

    if "--png" in sys.argv:
        for f in ("02-diagrama-classes.puml", "02-diagrama-classes-nucleo.puml"):
            # O PlantUML corta imagens acima de 4096 px; o diagrama completo do domínio é maior.
            env = dict(os.environ, PLANTUML_LIMIT_SIZE="16384")
            subprocess.run(["plantuml", "-tpng", "-o", str(OUT / "img"), str(OUT / f)], check=True, env=env)
        print("PNGs em", OUT / "img")


if __name__ == "__main__":
    main()
