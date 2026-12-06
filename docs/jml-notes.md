# Notas de verificação JML (OpenJML)

Registro do que foi descoberto ao rodar o OpenJML no projeto: versão, comandos, restrições e tudo o que **não** for provado (com motivo). Complementa as [diretrizes JML](jml-guidelines.md).

## 1. Ambiente validado (E6-1)

| Item | Valor |
|---|---|
| OpenJML | **21.0.29** (`openjml-ubuntu-24.04-21.0.29.zip`, releases do GitHub do OpenJML) |
| JDK usado pelo OpenJML | o JDK 21 **embutido** no zip (pasta `jdk/`) — não depende do JDK do sistema |
| Provador | Z3 5.1.0 (embutido, pasta `Solvers-linux/`) |
| Sistema | Ubuntu 26.04 no WSL2 (Windows), `amd64`. O build para Ubuntu 24.04 funciona no 26.04 |
| JDK do Maven | OpenJDK 21.0.13 + Maven 3.9.12 (`mvn test` independente do OpenJML) |

Instalação:

```bash
unzip openjml-ubuntu-24.04-21.0.29.zip -d ~/openjml
echo 'export OPENJML_HOME=~/openjml' >> ~/.bashrc && source ~/.bashrc
$OPENJML_HOME/openjml --version    # openjml 21.0.29
```

Para outra arquitetura (ARM) existe `openjml-ubuntu-arm64-...`; no macOS, `openjml-macos-...`. Windows só via WSL.

## 2. Comandos

Todos a partir da raiz do repositório.

**ESC (estático):**

```bash
$OPENJML_HOME/openjml --esc --progress src/main/java/br/ufrn/sigbarbershop/domain/Money.java
```

Classes com dependências dentro do projeto precisam do caminho dos fontes:

```bash
$OPENJML_HOME/openjml --esc --progress --source-path src/main/java --specs-path specs \
    src/main/java/br/ufrn/sigbarbershop/domain/PriceHistory.java
```

`--specs-path specs` acrescenta as especificações do projeto para classes do JDK (pasta `specs/`, ver R4); as especificações internas do OpenJML continuam valendo.

**RAC (em tempo de execução):** compila com as checagens de contrato embutidas e executa pelo `openjml-run`. `verification/rac/RacSmoke.java` é um driver mínimo, fora do build Maven:

```bash
mkdir -p target/rac
$OPENJML_HOME/openjml --rac -d target/rac \
    src/main/java/br/ufrn/sigbarbershop/domain/Money.java verification/rac/RacSmoke.java
$OPENJML_HOME/openjml-run -cp target/rac RacSmoke    # esperado: RAC smoke OK: 106.00
```

Use o `openjml-run`, não `java -cp ...:jmlruntime.jar`: só o `jmlruntime.jar` não basta (falta `org.jmlspecs.lang.internal.bigint`). O script usa o JDK embutido com os módulos/exports do OpenJML.

Uma violação de contrato durante a execução aparece como mensagem do runtime JML no stderr.

Os scripts `scripts/verify-check.sh`, `verify-esc.sh`, `verify-rac.sh` e `verify-all.sh` (E6-2) automatizam esses comandos; o conjunto alvo do ESC está em `verification/targets.txt` (todo o domínio, cerca de 1 minuto). Serviços e repositórios ficam fora do ESC (transações com lambdas, I/O, coleções do JDK): os contratos deles passam pelo `--check` e pelos testes JUnit.

## 3. Primeira execução do ESC (`Money`)

Antes das correções: 9 de 13 métodos provados. Os 4 que falharam não eram erros de regra de negócio, e sim de como o código estava escrito (restrições R1–R3 abaixo). `plus`, `minus`, `times` (aritmética sem overflow), `compareTo` e `toPlainString` foram provados de primeira.

Segunda execução (`Money`, `Percentage`, `PriceHistory`, `PriceEntry`, com `--specs-path specs`): `Money` e `Percentage` **provados por completo** (exceto os `skipesc`); `PriceHistory`/`PriceEntry`: 23 válidos, 6 inválidos, 1 erro interno, que levaram a R6–R11.

Terceira execução (depois de R6–R11): **`PriceEntry` provado por completo** (confirma R7); `PriceHistory`: 4 métodos inválidos, que levaram a R12–R15.

Quarta execução: `append` provado; restaram `changePrice` e `of`, que levaram a R16–R17.

Quinta execução: só `changePrice` inválido (2 pós-condições), o que levou ao ajuste de R15 e a R18.

Sexta execução: **`PriceHistory` e `PriceEntry` provados** — 14 métodos válidos, 0 inválidos, 2 `skipesc` (`entries`, `of`; ver §5), em 3,5 s. Inclui `changePrice` com a invariante "no máximo uma entrada vigente".

### Estado atual

| Classe | ESC | Observação |
|---|---|---|
| `Money` | provado | `hashCode`/`toString` com `skipesc` (R3) |
| `Percentage` | provado | `hashCode`/`toString` com `skipesc` (R3) |
| `PriceEntry` | provado | |
| `PriceHistory` | provado | `entries`/`of` com `skipesc` (R13, R17) |
| `SaleItem` | provado | |
| `Sale` | provado | `items` com `skipesc` (R13); `addItem` admite `ArithmeticException` sem alterar a venda (R21) |
| `LoyaltyRule`, `PointsMovement`, `LoyaltyCalculator` | provados | somas com limites provados; valores por testes (sem `\sum`) |
| `PointsLedger` | provado | `redeem`: `balance == \old(balance) - cost`; invariante `balance >= 0` |
| `DomainException` e subclasses | provados (construtores `pure`, R19/R22) | |
| `Availability` | provado | invariantes sobre segundos do dia (R7); `of`, `start`, `end` com `skipesc` (R14) |
| `AvailabilityPolicy` | provado (`coversAt`, `coversRange`, `overlapsAny`) | `covers`, `coversWhole`, `conflicts`, `occupiedSlotStarts` com `skipesc` (R14, R13); cobertos por testes |
| `ServicePriceEntry`, `ProductPriceEntry` | provados | |
| `TimeRange`, `DateTimeInterval` | provados (E6-3) | limites também em segundos (R7); `hashCode`/`toString` com `skipesc` (R3); `ofMinutes` admite `DateTimeException` (R21) |
| `AccessPolicy`, `Role`, `DayOfWeekPt` | provados (E6-3) | R12, R27; `level`/`javaDay` com `spec_public` |
| **Pacote `domain` inteiro (E6-3)** | **235 provados, 0 inválidos** | ver `docs/verification/RESULTS.md` |

Comando usado:

```bash
$OPENJML_HOME/openjml --esc --progress --source-path src/main/java --specs-path specs \
    src/main/java/br/ufrn/sigbarbershop/domain/{Money,Percentage,PriceHistory}.java
```

#13/#14 (`Sale`, `SaleItem`, fidelidade): quatro rodadas até **81 válidos, 0 inválidos** (R19–R22).

RAC confirmado com o `openjml-run`: `RacSmoke` executa sem violações (`RAC smoke OK: 106.00`).

**RAC do pool (#45, `SimpleConnectionPool`):** o driver `verification/rac/PoolRac.java` faz 2.400 borrow/release em 12 threads (mais threads que conexões) e testa o esgotamento. Execução limpa, sem violações: invariantes `borrowedCount == (\num_of ...)`, `0 <= borrowedCount <= size`, "emprestada ⇒ não nula" e os contratos de `borrow`/`release`. Na primeira execução, o RAC apontou uma variável local sem `nullable` (R24).

```bash
mkdir -p target/rac-pool
$OPENJML_HOME/openjml --rac -d target/rac-pool \
    src/main/java/br/ufrn/sigbarbershop/repository/jdbc/{SimpleConnectionPool,PoolExhaustedException}.java
javac --release 21 -cp target/rac-pool -d target/rac-pool verification/rac/PoolRac.java   # R23
$OPENJML_HOME/openjml-run -cp target/rac-pool PoolRac    # esperado: RAC pool OK: 2400 borrow/release in 12 threads
```

## 4. Restrições encontradas

| # | Restrição | Sintoma | Regra adotada |
|---|---|---|---|
| R1 | Constante `static final` inicializada com objeto (`ZERO = new Money(0)`) | aviso "Use a static_initializer clause to specify the values of static final fields" em **todo** método da classe | Evitar constantes de objeto; usar fábrica `pure` (`Money.zero()`) |
| R2 | Concatenar string na mensagem da exceção (`"x: " + valor`) | `signals_only` não provado: a concatenação pode lançar uma exceção fora da lista | Mensagens de exceção constantes nas classes verificadas |
| R3 | `hashCode()` e `toString()` sobrescritos | falham contra a especificação de `Object.jml` (atributos de modelo `theHashCode` e `modelString`) | `//@ skipesc` nesses dois métodos; não são regra de negócio e são cobertos por testes JUnit |
| R4 | O OpenJML não traz especificação de `java.time` (só `Instant`) | "A non-pure method is being called where it is not permitted: java.time.LocalDate.isBefore" em todo contrato com datas | Especificações do projeto em `specs/java/time/` (`LocalDate`, `LocalTime`, `LocalDateTime`) declarando `isBefore`/`isAfter` como `pure`, e `--specs-path specs` em todo comando. **Suposição explícita:** só a pureza é declarada (verdadeira no JDK); o significado das comparações fica não interpretado |
| R5 | Contrato acessando campo `private /*@ spec_public @*/` de outra classe através de um tipo genérico (`E extends PriceEntry`) | erro de tipo "startDate has private access" e o ESC não roda | Nos contratos, usar os getters `pure` (`startDate()`) em vez dos campos |
| R6 | Método que devolve **objeto** usado em contrato marcado só com `pure` (ex.: `startDate()`, `current()`) | "A non-pure method is being called where it is not permitted" | Usar `spec_pure` quando o retorno é objeto (`pure` basta para primitivos), como já dizem as diretrizes §2 |
| R7 | Invariante com chamada a método de biblioteca (`!endDate.isBefore(startDate)`) | o construtor e `close()` não provam a invariante mesmo checando exatamente a condição: o provador não sabe que o resultado de `isBefore` continua igual depois que um campo muda | Guardar o valor também como primitivo (`startDay`/`endDay` = `toEpochDay()`) e escrever invariantes só sobre primitivos; em pós-condições, usar `\old(today.toEpochDay())`. A API continua com `LocalDate` |
| R8 | `assignable entries[*].endDate` (campo de elementos de array) | "JML internal problem ... BasicBlocker2.visitIndexed" e erro do Z3 ("unknown constant") | Evitar esse store-ref; em `changePrice` foi usado `assignable \everything` (quadro mais fraco, mas as pós-condições continuam completas) |
| R9 | Método `helper` acessando array do objeto | índice/tamanho do array não provados: `helper` não assume as invariantes da classe | Repetir os limites necessários em `requires` do `helper`; limitar o crescimento do array (`MAX_ENTRIES`) para provar ausência de overflow |
| R10 | `.jml` de classe do JDK que sobrescreve método de interface | aviso "[strict-jml] ... should begin with 'also'" | Começar a especificação com `also` |
| R11 | Método `pure` que cria e altera um objeto novo (`PriceHistory.of`) e `loop_writes` sobre ele | "Assignable" não provado | Não marcar como `pure` fábricas que preenchem estruturas; `of` (fronteira com o banco) ficou com contrato leve (`behavior` + `signals_only`) e checagens em tempo de execução |
| R12 | Getter com contrato **leve** (só `ensures`, sem `normal_behavior`) chamado no código de outro método | "ExceptionList"/"ExceptionalPostcondition": para o provador, um contrato leve não proíbe exceções | Getters e consultas usadas por outros métodos com `public normal_behavior` |
| R13 | Acessor `pure` que preenche um `ArrayList` local (`entries()`) | "Assignable ... values" no `copy.add` | `skipesc` (acessor de conveniência, coberto por testes) |
| R14 | Chamada a `java.time` (`today.toEpochDay()`) no meio de um método verificado | o provador perde o estado do objeto ("NullField", "InvariantEntrance") | Não chamar `java.time` no código verificado; em `PriceHistory.changePrice` a data de encerramento passou a vir da própria entrada nova (`next.startDate()` / `next.startDay()`), sem parâmetro `today` |
| R15 | Gravar em array de tipo declarado `PriceEntry[]` | "PossiblyBadArrayAssignment": o array poderia ser, em tempo de execução, de um subtipo | Invariante `\typeof(entries) == \type(PriceEntry[])` (a forma com `\elemtype` deu "IllegalArgument" quando usada numa pós-condição chamada por outro método) |
| R16 | Invariante que chama método de outro objeto (`entries[i].isCurrent()`) | o método não mantém a invariante nem num caminho que só lança exceção ("InvariantEntrance"/"InvariantExit") | Escrever invariantes e pós-condições sobre os **campos** (`hasEnd`, `active`); para objetos de tipo genérico (R5), usar uma versão não genérica da consulta (`currentEntry()`) |
| R17 | Laço que chama um método que pode trocar o array do objeto (`append` com crescimento) | "Assignable ... entries[*]" no `loop_writes` | `PriceHistory.of` (fronteira com o banco) ficou com `skipesc`; coberto por testes e RAC |
| R18 | Chamada de método dentro de `\old(...)` numa pós-condição (`\old(currentEntry())`) | "InvariantEntrance" na saída do método | Escrever a pós-condição sobre campos com `\old` só em expressões de campo (`\old(entries[k].active)`) |
| R19 | Construtor de exceção com contrato leve (`requires message != null;`) | aviso "has 'assignable \everything', making its caller likely impossible to verify"; todo `throw new ...Exception(...)` quebra as invariantes de quem lança | Construtores de `DomainException` e subclasses com `normal_behavior` + `pure` (só guardam a mensagem) |
| R20 | Atribuir `null` a posição de array de objetos (`items[last] = null`) | "PossiblyNullAssignment": elementos de array são `non_null` por padrão | Não limpar posições fora do tamanho lógico, ou declarar `/*@ nullable @*/ T /*@ non_null @*/ []` |
| R21 | `normal_behavior` em método que lança quando os dados são inconsistentes, sem poder descrever a condição (precisaria de `\sum`) | "ExceptionalPostcondition" | `public behavior` com `ensures` + `signals_only` (admite as duas saídas) |
| R22 | Retornar `getMessage()` de `Throwable` | "PossiblyNullReturn" | Guardar a mensagem num campo próprio não nulo (`DomainException.detail`) |
| R23 | `openjml --rac` de um driver com lambda contendo `switch` | "A catastrophic JML internal error occurred ... MISMATCHED BLOCKS" | Compilar com `--rac` só as classes especificadas; o driver vai pelo `javac --release 21` comum (o `jdk/bin/javac` do OpenJML exige as specs internas) |
| R24 | Variável local que recebe posição de array `nullable` (`Connection current = all[slot]`) | RAC: "JML null initialization of non_null field current" | Locais também são `non_null` por padrão: marcar `/*@ nullable @*/` |
| R25 | `represents` de um atributo de modelo lendo um campo que não está nele | erro "Because 'count' reads 'n' in a represents clause, 'n' must be 'in' the model field 'count'" | Na implementação, marcar os campos lidos com `//@ in count;` (e `count` fica `in contents` na interface) |
| R26 | Chamada genérica usada como instrução, com lambda que devolve `null` (`tx.inTransaction(() -> { ...; return null; })`) | `openjml --check`: "method inTransaction ... cannot be applied to given types" (o `javac` aceita) | Indicar o tipo: `tx.<Void>inTransaction(...)`; o mesmo quando o lambda devolve um primitivo (`tx.<Long>inTransaction(...)`) |
| R27 | Pré-condição que depende do **valor** de um campo de constante de `enum` (`role.atLeast(STAFF)` implica `role != ANONYMOUS` pelos níveis 0..3) | "ExceptionalPostcondition": o provador não vê os valores dos campos das constantes | Explicitar a consequência na pré-condição (`role != Role.ANONYMOUS && role.atLeast(Role.STAFF)`) |
| R28 | Exceção citada **só** em comentário JML (`signals_only ForbiddenException`) sem `import` | `--check`: "cannot find symbol" (o `javac` não reclama, porque para ele é comentário) | Importar as classes usadas nos contratos |
| R29 | Constante `long` inicializada com literal `int` (`static final long T = 10_000;`) | `--check`: "Initializer does not match compiled value: 10000 vs. 10000" | Escrever o literal como `long` (`10_000L`). Nos repositórios JDBC, as chamadas genéricas `db.withConnection(...)` também levam o tipo explícito (`db.<Integer>withConnection`, `db.<Void>withConnection`), como na R26 |

R3, R4 e R7 valem também para as classes já existentes que sobrescrevem `hashCode`/`toString` ou comparam datas e horas (ex.: `TimeRange`, `DateTimeInterval`): por R7, invariantes como `start.isBefore(end)` provavelmente não serão provadas; a saída é guardar também minutos/segundos do dia (`LocalTime.toSecondOfDay()`) ou epoch (`LocalDateTime`) como primitivos.

### Interfaces de repositório (E3-1)

Padrão das 12 interfaces em `repository/` (`openjml --check` sem erros):

- Estado abstrato: `//@ public model instance \datagroup contents;` (quadro de tudo o que está guardado) e `//@ public model instance int count; //@ in contents;` (número de linhas), com `invariant count >= 0`.
- Consultas: `findById` é `spec_pure` (devolve objeto, R6), `nullable` e garante `\result == null || \result.id() == id`; `exists(id) == (findById(id) != null)`. Os contratos comparam por **id**, nunca por referência, porque o JDBC devolve objetos novos.
- `save`: `requires x.id() == 0`, `assignable contents, x.id`, `ensures x.id() > 0 && !\old(exists(x.id())) && exists(x.id()) && count == \old(count) + 1` (id positivo e único). Papéis com id da pessoa (`Customer`, `Cashier`, `Barber`) exigem `!exists(id)`.
- `update`/`delete`: `requires exists(id)`; `count` igual / menos 1.
- Checagens de vínculo para os 409 (`existsByClient`, `existsByCashier`, `existsByProduct`, ...) ficam no repositório dono da FK.
- As ordenações do SQL original estão no Javadoc de cada `findAll`/`findBy...`.
- Implementações (E3-2): campos `//@ in count;` (R25) e `//@ public represents count = ...;`.

As entidades ganharam `id` com `assignId` (uma vez, `> 0`; `constraint \old(id) != 0 ==> id == \old(id)`). Entidades novas (`Person`, `Phone`, `Customer`, `Cashier`, `Barber`, `ServiceOffering`, `Product`): ESC 37 válidos, 0 inválidos. Classes que ganharam `id` (`Availability`, `LoyaltyRule`, `PointsMovement`, `PriceEntry`, `Sale`, `Appointment`): continuam sem falhas; as falhas que aparecem junto são de `DateTimeInterval` e `DayOfWeekPt`, já existentes (R3, R6, R7).

## 5. Métodos excluídos do ESC (`skipesc`)

| Classe | Método | Motivo |
|---|---|---|
| `Money` | `hashCode`, `toString` | R3 |
| `Percentage` | `hashCode`, `toString` | R3 |
| `PriceHistory` | `entries` | R13 |
| `PriceHistory` | `of` | R17 |
| `Sale` | `items` | R13 |
| `Availability` | `of`, `start`, `end` | R14 (fronteira com `java.time`) |
| `AvailabilityPolicy` | `covers`, `coversWhole` | R14; os predicados verificados são `coversAt` e `coversRange` (o `ensures` com `getDayOfWeek`/`toLocalTime` não é aceito, R4) |
| `AvailabilityPolicy` | `conflicts` (2) | R14: `effectiveInterval()` cria um intervalo novo a cada chamada, o invariante de laço não relaciona a chamada do código com a do contrato |
| `AvailabilityPolicy` | `occupiedSlotStarts` e auxiliares | R13, R14 |

## 6. Pendências

- Nenhuma no conjunto alvo: `scripts/verify-all.sh` verde (E6-3). Resultado por classe em [`docs/verification/RESULTS.md`](verification/RESULTS.md).
- `assume`: nenhum.
- Fora do ESC por decisão (ver §2): serviços, repositórios e HTTP, cobertos por `--check` e testes.
