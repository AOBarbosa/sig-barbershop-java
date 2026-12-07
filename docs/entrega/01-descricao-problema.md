# 1. Descrição do problema

**Projeto:** SIG Barbershop em Java, com regras de negócio especificadas em JML e verificadas com OpenJML
**Disciplina:** Lógica Aplicada à Engenharia de Software (UFRN)
**Grupo:** André de Oliveira Barbosa · Fernando Simonetti Meira Pires de Araújo

## 1.1 Contexto

O SIG Barbershop é um sistema de informação para a gestão de uma barbearia, desenvolvido pelo grupo na disciplina de Banco de Dados em Python (FastAPI + MySQL). Neste projeto, o backend foi **reescrito em Java 17 puro**, sem frameworks, e as regras de negócio passaram a ser **especificadas em JML** (*Java Modeling Language*) e **verificadas com o OpenJML**: verificação estática (ESC), verificação em tempo de execução (RAC) e testes JUnit.

O frontend web original (Next.js) continua consumindo a mesma API REST, sem alterações. Por isso, a versão Java preserva os 49 endpoints, os formatos JSON e as mensagens de erro do original. As exceções a isso são os defeitos corrigidos de propósito (§1.4).

| Original (Python) | Versão Java |
|---|---|
| FastAPI + uvicorn | `com.sun.net.httpserver.HttpServer` com `ExecutorService` |
| mysql-connector + `MySQLConnectionPool` | JDBC (MySQL Connector/J) + pool de conexões próprio (`SimpleConnectionPool`) |
| Pydantic (validação) | records Java com validação manual |
| PyJWT | JWT HS256 com `javax.crypto.Mac` (`JwtCodec`), byte a byte igual ao PyJWT |
| bcrypt | PBKDF2-HMAC-SHA256 (`Pbkdf2PasswordHasher`), com as senhas de teste regeneradas |

## 1.2 O domínio

A barbearia precisa controlar todo o ciclo de trabalho:

- **Pessoas e papéis.** Toda pessoa (cliente, barbeiro ou operador de caixa) parte de um cadastro comum, com e-mail, senha e telefones. Uma pessoa pode acumular papéis; no seed, o administrador também é caixa. O papel de acesso é **derivado a cada requisição**, a partir do banco: administrador > funcionário (barbeiro ou caixa) > cliente. Sem nenhum papel, a resposta é 403.
- **Agenda.** Cada barbeiro tem disponibilidades semanais: dia da semana e faixa `[início, fim)`. Um atendimento só pode ser marcado dentro de uma disponibilidade **ativa** (senão 422) e sem conflito com outro atendimento do mesmo barbeiro (senão 409).
- **Atendimentos.** Um atendimento tem um ou mais serviços (corte, barba…) e percorre os estados *agendado → em execução → concluído*, podendo ser *cancelado*. O valor total é a soma dos preços cobrados. Ao ser concluído, o cliente ganha pontos de fidelidade.
- **Catálogo com histórico de preços.** Preço, duração e pontos de serviços, e preço de venda, preço de custo e pontos de produtos, mudam com o tempo. Ficam em históricos com vigência, e **no máximo uma linha é vigente** por item. O preço é **copiado** para o atendimento ou a venda no lançamento, para que registros antigos mostrem o valor da época.
- **Vendas no balcão.** Cada venda tem cliente, operador de caixa e forma de pagamento. Os itens só podem mudar enquanto a venda está *aberta*; depois ela pode ser *paga*, *cancelada* ou *estornada*. O total é `max(0, Σ quantidade × preço − desconto)`. O pagamento credita pontos, e o estorno os debita.
- **Fidelidade.** Cada regra de pontuação vale para **exatamente um** serviço **ou** um produto. O extrato do cliente registra acúmulos e usos, e o saldo (`Σ acúmulos − Σ usos`) **nunca fica negativo**.

## 1.3 Regras de negócio especificadas e onde estão

As regras abaixo são o objeto da verificação. Cada uma está escrita como contrato JML (invariante de classe, pré e pós-condição) na classe indicada.

| Regra | Classe (`domain`) | Forma da especificação | ESC hoje |
|---|---|---|---|
| Dinheiro em centavos, sem `double`, dentro de `DECIMAL(10,2)` | `Money`, `Percentage` | invariante `0 <= cents <= MAX_CENTS`; aritmética sem overflow | provado |
| Histórico de preços: no máximo uma entrada vigente; `fim >= início` | `PriceHistory`, `PriceEntry` | invariante com `\forall` sobre o array de entradas | provado |
| Venda: total, desconto, itens só com a venda aberta, sem produto repetido | `Sale`, `SaleItem` | invariantes, laços com `maintaining`/`decreases`, pré-condições disjuntas | provado |
| Atendimento: total, duração efetiva (mínimo de 30 min), serviços só com o atendimento aberto | `Appointment`, `AppointmentItem` | invariantes e laços com limites provados | provado |
| Disponibilidade semanal e conflito por intervalo | `Availability`, `AvailabilityPolicy` | predicados `\exists` sobre segundos do dia | provado (fronteira com `java.time` em `skipesc`) |
| Intervalos semiabertos `[início, fim)` | `TimeRange`, `DateTimeInterval` | invariante `start.isBefore(end)` (também em segundos, R7), sobreposição | provado |
| Regra de fidelidade XOR (serviço ou produto) | `LoyaltyRule` | invariante `(serviceId > 0) != (productId > 0)` | provado |
| Cálculo de pontos e saldo `>= 0` com resgate | `LoyaltyCalculator`, `PointsLedger`, `PointsMovement` | invariante `balance >= 0`; `redeem` garante `balance == \old(balance) - cost` | provado |
| Máquinas de estado de atendimento e venda | `AppointmentStatus`, `SaleStatus` | `canTransitionTo` totalmente especificado; transição inválida → 409 | provado |
| Papel derivado e regras de acesso | `RoleResolver`, `AccessPolicy`, `ResponseMasking` | pós-condições por caso | provado |

A coluna "ESC hoje" segue `docs/verification/RESULTS.md`: o **pacote `domain` inteiro** (41 classes) é provado pelo ESC, com **235 métodos provados, 0 inválidos e 0 timeouts**, 27 métodos com `skipesc` justificado e **nenhum `assume`**.

As interfaces de repositório (`repository`) têm contratos sobre **atributos de modelo** (`contents`, `count`), de modo que a mesma especificação vale para a implementação em memória e para a JDBC. Os serviços (`service`) declaram, em `normal_behavior` e `exceptional_behavior`, quando cada erro HTTP (404, 409, 422) acontece.

## 1.4 Defeitos do original corrigidos

A análise do código Python encontrou regras de negócio que o original **não** cumpria. A versão Java especifica a regra correta, e não o comportamento defeituoso. As correções que mudam comportamento foram decididas em conjunto (decisões D1–D5 do `PLAN.md`).

| # | Defeito no original | Correção em Java |
|---|---|---|
| P1 | `/pessoas` era público: qualquer um via CPF e e-mail de todos | Anônimo e cliente veem só barbeiros, com dados pessoais mascarados; tornar alguém administrador exige ser administrador |
| P2 | Nenhuma troca de status era bloqueada; o `PUT` mudava o status sem creditar pontos | Máquinas de estado (409) também no `PUT`; pontos só **na transição** para concluído, então nunca há crédito em dobro |
| P3 | Conflito de agenda comparava só o **início exato** | Conflito por sobreposição do intervalo efetivo `[início, início + Σ durações)`, com mínimo de 30 min. O fim também precisa caber na disponibilidade (D4) |
| P4 | Pontos de atendimento geravam uma **venda fictícia** | A movimentação tem exatamente uma origem: venda **ou** atendimento (D1) |
| P6 | O uso de pontos nunca era registrado (`pontos_uso` sem uso) | Resgate no domínio com saldo suficiente; o estorno de venda debita os pontos (D3) |
| N3–N9 | Exclusões com erro 500 por FK, preferências descartadas, desconto ignorado, venda fechada editável, telefone duplicado → 500 | 409/404 com mensagens próprias; preferências gravadas; `total = max(0, Σ − desconto)`; itens só em venda aberta (D5) |

As demais divergências estão documentadas no `docs/MIGRATION_PLAN.md` (§2, §9 e §10).

## 1.5 Arquitetura

O código segue as três camadas do original, com papéis rígidos:

```
http        recebe a requisição, valida o formato (DTOs), autentica (JWT em cookie) e serializa a resposta
service     casos de uso: regras que dependem de dados persistidos e controle de transação (TransactionRunner)
repository  interfaces com contratos JML; implementações em memória (com snapshot/rollback) e JDBC (MySQL)
domain      regras de negócio puras, sem E/S: o alvo principal da verificação estática
```

- `domain` não depende de nenhuma outra camada. É onde ficam as invariantes e as provas.
- `service` depende só de `domain` e das **interfaces** de `repository`. Cada operação roda numa transação, e qualquer exceção desfaz tudo.
- A seleção da implementação dos repositórios (`REPOSITORY=memory|mysql`) e a montagem dos objetos ficam no `app` (`AppFactory`, issue #34), por construtores, sem injeção de dependência por reflexão. Com `REPOSITORY=memory`, os dados de exemplo vêm do `SeedLoader`, que reproduz o `db/seed.sql`.

Os diagramas de classes estão no item 2. Eles mostram os **atributos principais**, sem os métodos e sem os campos que só existem para a prova (o tamanho lógico dos arrays e as cópias numéricas de datas e horas):

- `02-diagrama-classes.puml`: domínio (com as referências por id entre as entidades, tracejadas), interfaces de repositório e serviços (PNGs em `img/02-dominio.png`, `img/02-repositorios.png` e `img/02-servicos.png`);
- `02-diagrama-classes-nucleo.puml`: duas vistas para a apresentação: o **modelo do domínio**, com as entidades, seus atributos principais e como se relacionam (`img/02-modelo-dominio.png`), e o **núcleo verificado**, com as invariantes de negócio (`img/02-nucleo-verificado.png`).

**Relação com o diagrama ER do projeto original.** O projeto de Banco de Dados tinha um diagrama ER/EER conceitual, não um diagrama de classes. O modelo do domínio acima cobre as mesmas entidades, mas segue o que foi de fato implementado, que já diferia do ER:

| No ER original | No sistema implementado (Python e Java) |
|---|---|
| `Agendamento` separado de `Atendimento` | Uma entidade só (`ATENDIMENTO`, `Appointment`) |
| `Estoque` | Não implementado (não existe no schema) |
| `Administrador` como subtipo, especialização disjunta | Campo `admin` da pessoa; papéis sobrepostos (um admin pode ser caixa) |
| Preço, duração e pontos direto em `Serviço`/`Produto` | Histórico com vigência (`PriceHistory`) |
| `Fidelidade` com benefício e pontos necessários | Regra XOR serviço/produto com pontos ganhos e custo de resgate (`LoyaltyRule`) |
| `telefone` como atributo | Entidade própria (`Phone`) |

Eles são **gerados a partir do código atual** por `python3 scripts/class-diagram.py --png` (requer `plantuml` e Graphviz). Basta rodar de novo depois de mudar o código.

## 1.6 O que é verificado e como

| Técnica | Onde | O que garante |
|---|---|---|
| **ESC** (OpenJML + Z3) | pacote `domain` inteiro (§1.3) | os contratos valem para **todas** as entradas que satisfazem as pré-condições: invariantes preservadas, ausência de overflow, laços corretos |
| **RAC** | classes de infraestrutura, como o pool de conexões (`borrowedCount + freeCount() == size`, com várias threads) | os contratos são checados em tempo de execução, em cenários reais |
| **Testes JUnit** | todas as camadas (405 testes) | os casos de cada rota, inclusive os erros, e os trechos que o ESC não alcança (`java.time`, coleções), marcados com `skipesc` e justificados |

O que não é provado, e o motivo, fica registrado em `docs/jml-notes.md` (restrições R1–R29 do OpenJML). `scripts/verify-all.sh` roda tudo: `--check` em todo o código de produção (158 arquivos, 0 erros e 0 avisos), ESC do pacote `domain`, RAC e testes. A estratégia de verificação e os trechos anotados para a demonstração são os itens 3 e 4 da entrega.
