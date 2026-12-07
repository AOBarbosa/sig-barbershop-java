# Divergências em relação à API Python original

A API Java mantém o contrato da original (rotas, nomes de campos, ordem das chaves, mensagens de erro, cookie e JWT) para que o **frontend original rode sem alterações**. Este documento lista **tudo** em que ela se comporta de outro jeito, de propósito. Fora daqui, qualquer diferença é bug.

A comparação lado a lado (`scripts/compare-apis.py`, issue #51) manda a mesma sequência de requisições às duas APIs a partir do mesmo seed. O resultado está em [`verification/PARIDADE.md`](verification/PARIDADE.md): cada diferença encontrada aponta para um item desta lista, e **nenhuma ficou de fora**.

As decisões foram tomadas pelo grupo e estão registradas no [`PLAN.md`](../PLAN.md) (decisões D1–D5) e no [`MIGRATION_PLAN.md`](MIGRATION_PLAN.md) (achados P1–P7, N1–N12).

## 1. Correções de regra de negócio

Defeitos do original confirmados na análise. A especificação JML descreve a regra correta; reproduzir o defeito exigiria um contrato que descrevesse um comportamento errado.

| Id | No original | Na API Java | Rotas | Decisão |
|---|---|---|---|---|
| **P1** | `/pessoas` era público: qualquer visitante lia CPF, e-mail e data de nascimento de todos e podia criar, alterar e apagar pessoas, inclusive administradores | Anônimo e cliente veem **só barbeiros**, com `cpf`, `email` e `data_nascimento` nulos e `admin=false` (o formato não muda; a página pública de agendamento continua funcionando). Pessoa de outro papel → 404. Escrever pessoas e listar telefones exige funcionário (401/403); criar ou alterar alguém com `admin=true`, ou mudar o campo `admin`, exige administrador (403) | #6–#11 | correção autorizada (MP §5.3) |
| **P2** | Nenhuma transição de status era bloqueada; `POST /atendimentos` aceitava qualquer `status`; `PUT /atendimentos` mudava o status **sem creditar pontos**; concluir duas vezes creditava em dobro | Máquinas de estado: atendimento `AGENDADO → {EM_EXECUCAO, CANCELADO}`, `EM_EXECUCAO → {CONCLUIDO, CANCELADO}`; venda `ABERTA → {PAGA, CANCELADA}`, `PAGA → {ESTORNADA}`. Transição inválida ou para o mesmo estado → **409** "Transicao de status invalida". Atendimento novo só `AGENDADO` (outro valor → 422). O `PUT` passa pela mesma máquina e pelo mesmo crédito de pontos | #57–#59, #64 | correção autorizada (MP §5.3) |
| **P3** | Conflito de agenda comparava só o **início exato** (`data_hora_inicio = %s`): um atendimento de 60 min às 10:00 não impedia outro às 10:30 | Conflito por **sobreposição do intervalo efetivo** `[início, início + Σ durações)`, com mínimo de 30 min, ignorando cancelados (409). `horarios-ocupados` devolve também os inícios da grade de 30 min cobertos por atendimentos longos (mesmo formato), e considera atendimentos que começaram antes da janela | #30, #55, #57, #58 | correção autorizada (MP §5.3) |
| **D4** | Só o início precisava cair na disponibilidade | O **intervalo efetivo inteiro** precisa caber numa disponibilidade ativa (17:45 + 30 min com a agenda até 18:00 → 422); adicionar um serviço que estende o atendimento sobre outro → 409, ou para além da disponibilidade → 422, sem alterar o atendimento | #55, #57, #58 | opções recomendadas (MP §10); constantes em `AppointmentService` |
| **P7a** | Serviços podiam ser adicionados ou removidos de atendimento concluído ou cancelado | Só com o atendimento aberto (`AGENDADO`/`EM_EXECUCAO`); senão 409 "Atendimento nao esta aberto" | #55, #56 | correção autorizada (MP §5.3) |
| **D1** (P4) | Os pontos de um atendimento concluído geravam uma **venda fictícia** (`PAGA`, `OUTRO`, primeiro caixa) e falhavam com 422 se não houvesse caixa | A movimentação tem **exatamente uma origem**, venda **ou** atendimento (`HISTORICO_PONTOS.ATENDIMENTO_id_atendimento`, `CHECK` no schema). Não há venda fictícia nem o 422 "Nenhum caixa cadastrado". Atendimento com pontos não pode ser apagado (409 "Atendimento possui historico de pontos") | #59, #60 | D1 = A |
| **D3** (P6) | O uso de pontos nunca era registrado; o estorno de venda não mexia nos pontos | Resgate: **rota aditiva** `POST /clientes/{id}/pontos/resgates` (funcionário), custo = `pontos_uso` da regra, saldo ≥ custo (422 "Saldo de pontos insuficiente"), regra ativa com custo > 0, origem numa venda ou atendimento do próprio cliente. Estorno `PAGA → ESTORNADA` lança um USA compensatório; se o saldo não cobrir, o estorno é recusado (422) | #21, #64, resgate | D3 = A |
| **N1** | `GET /caixas` só para administrador, mas o formulário de venda do funcionário chama essa rota (403 e tela quebrada) | `GET /caixas` e `GET /caixas/{id}` liberados para funcionário; escrita continua só para administrador | #23, #24 | opção recomendada |
| **N2** | O extrato de pontos não tinha os campos que o frontend espera, e a tela de pontos falhava sempre que havia movimentações | Extrato no formato do frontend: `id_historico` (= id, mantendo `id_movimentacao`), `ATENDIMENTO_id_atendimento`, `tipo_movimentacao` `"acumulo"`/`"resgate"` e `descricao` ("Venda #2", "Atendimento #6") | #22 | N2 = c |
| **N3** | Excluir serviço ou produto com histórico de preços, venda com pontos ou regra já usada dava **500** (FK) | Serviço/produto sem vínculos: apaga junto o histórico (204). Com vínculo → 409: serviço com atendimentos, produto vendido, item com regra de fidelidade, venda com pontos, regra já usada no histórico | #45, #51, #65, #73 | D5 |
| **N4** | `POST /clientes/completo` descartava `preferencias` e `observacoes` | Grava os dois campos | #19 | opção recomendada |
| **N5** | O `desconto` da venda era gravado e ignorado no total | `valor_total = max(0, Σ quantidade × preço − desconto)` | #62–#64 | D5 |
| **N6** | Itens podiam ser lançados em venda paga, cancelada ou estornada | Itens só em venda `ABERTA`; senão 409 "Venda nao esta aberta" | #67, #68 | D5 |
| **N7** | Várias regras **ativas** para o mesmo item; o cálculo pegava uma arbitrária | No máximo uma regra ativa por item: 409 "Item ja possui regra de fidelidade ativa" | #71, #72 | D5 |
| **N8** | `POST /disponibilidades` ignorava o campo `ativo` (sempre 1) | Respeita o `ativo` enviado | #37 | opção recomendada |
| **N9** | Telefone duplicado, ou regra de fidelidade com serviço/produto inexistente, davam 500 | Telefone duplicado → 409 "Telefone ja cadastrado para esta pessoa"; item inexistente na regra → 404 | #13, #71 | D5 |
| **N13** | `PUT /disponibilidades/{id}` mudando só um dos horários dava **500** (`TypeError` ao comparar `datetime.time` do banco com `str` do corpo). Achado da comparação lado a lado (#51) | Atualização parcial funciona: 200, 422 "hora_fim deve ser posterior a hora_inicio" ou 409 de sobreposição | #38 | correção (defeito sem efeito no contrato) |

## 2. Diferenças de forma

Não mudam regra nem dados. A comparação as trata como abaixo.

| Id | No original | Na API Java |
|---|---|---|
| **F1** | Histórico de preços ordenado só por `data_inicio DESC`: duas alterações no mesmo dia saem em ordem indefinida (a do banco) | Desempate por id decrescente (a mais recente primeiro) |
| **F2** | Erros 422 do Pydantic, com `msg` e `input` detalhados e o nome do parâmetro de caminho da função Python em `loc` (ex.: `["path", "pessoa_id"]`) | Mesma estrutura (`type`, `loc`, `msg`, `input`); as mensagens são aproximadas e o parâmetro de caminho se chama `id` (o frontend só transforma o 422 numa mensagem genérica). A comparação confere os pares (`type`, `loc`) |
| **F3** | Exceção não tratada → 500 com corpo em texto (`Internal Server Error`), sem CORS | 500 com `{"detail": "Internal Server Error"}` |
| **F4** | Barra final (`/atendimentos/`) → 307 para a rota sem barra | A rota responde direto, com ou sem barra |
| **F5** | Sem campo de data informado, instantes "agora" vêm do relógio do container | Relógio injetado (`Clock`) no fuso `APP_TIMEZONE` (padrão: o do sistema), como no original |

## 3. Infraestrutura e segurança

Mudanças pedidas na proposta (Java puro, sem frameworks) ou impostas por ela.

| Id | No original | Na API Java |
|---|---|---|
| **S1** | Senhas em bcrypt (`$2b$12$...`) | PBKDF2-HMAC-SHA256 (`pbkdf2_sha256$iterações$salt$hash`, 600 000 iterações por padrão). O seed foi regenerado com as **mesmas senhas de teste**; um volume MySQL antigo (bcrypt) não faz login e precisa ser recriado |
| **S2** | `JWT_SECRET` com valor padrão no `.env.example`; o `docker-compose` não o passava ao frontend, e o `middleware.ts` rejeitava todo token | `JWT_SECRET` **obrigatório**: a API não sobe sem ele, e não há valor padrão no código (P7b). O `docker-compose` (só para desenvolvimento) passa **o mesmo** segredo à API e ao frontend, com um valor padrão que pode ser sobrescrito pela variável de ambiente |
| **S3** | O PyJWT aceita token sem `exp` | `exp` obrigatório. A original sempre o emite, então nenhum token legítimo muda de comportamento. O token emitido é idêntico byte a byte ao do PyJWT |
| **S4** | — | Valor de cookie cortado no primeiro espaço: o `HttpServer` do JDK cola na linha do `Cookie` um cabeçalho seguinte escrito sem espaço após `:` (ex.: `Content-Type:application/json`), o que invalidaria o token |
| **S5** | Schema sem `CHECK` | `CHECK` do XOR serviço/produto em `FIDELIDADE` (D2) e de origem única e `pontos > 0` em `HISTORICO_PONTOS` (D1); exige MySQL ≥ 8.0.16 |
| **S6** | `MySQLConnectionPool` (5 conexões) | `SimpleConnectionPool` próprio, também com 5 conexões, rollback de transação aberta na devolução e contratos verificados por RAC |
| **S7** | Só MySQL | `REPOSITORY=memory` (padrão, com o seed carregado pelo `SeedLoader`) ou `REPOSITORY=mysql` |

## 4. O que **não** diverge (decisões de manter a paridade)

- **N10:** `PUT /servicos` e `PUT /produtos` criam uma nova linha de histórico mesmo sem mudança de valores. Mantido; o contrato JML exige só "no máximo uma linha vigente" e `data_fim ≥ data_inicio`.
- **N11:** qualquer funcionário edita a disponibilidade de qualquer barbeiro, e a checagem de sobreposição considera as disponibilidades inativas. Mantido.
- **Seed:** as inconsistências do seed original (a venda 3 vende o produto 4, mas os pontos usam a regra 7; os atendimentos concluídos não têm pontos) foram mantidas, porque a paridade exige os mesmos dados.
