# Resultados da verificação (E6-3)

Ambiente: OpenJML **21.0.29** (Z3 5.1.0 embutido), Ubuntu/WSL, `amd64`. Comando: `scripts/verify-all.sh` (ver o [README](../../README.md#verificação-com-openjml)).

## Resumo

| Etapa | Escopo | Resultado |
|---|---|---|
| `verify-check.sh` (`openjml --check`) | todo o código de produção (129 arquivos: domínio, repositórios, serviços, HTTP) | **0 erros, 0 avisos** |
| `verify-esc.sh` (ESC) | conjunto alvo `verification/targets.txt` = pacote `domain` (41 classes) | **235 métodos provados, 0 inválidos, 0 timeouts**; 27 com `skipesc` justificado; ~25 s |
| `verify-rac.sh` (RAC) | drivers `RacSmoke` (`Money`) e `PoolRac` (`SimpleConnectionPool`, 2.400 borrow/release em 12 threads) | **sem violações** |
| `mvn test` (JUnit) | todo o projeto | verde |
| `assume` no código | — | **nenhum** |

Serviços, repositórios e HTTP ficam fora do ESC (transações com lambdas, I/O, coleções do JDK): os contratos deles passam pelo `--check` e são exercitados pelos testes JUnit (inclusive a suíte de contrato dos repositórios, `repository/contract`).

## Por classe (ESC do pacote `domain`)

| Classe | Métodos provados | `skipesc` (motivo) | Testes JUnit |
|---|---:|---|---|
| `AccessPolicy` | 7 | — | `AccessPolicyTest` |
| `Appointment` | 22 | `effectiveInterval` (R14: monta o intervalo via `java.time`; os minutos são provados em `effectiveMinutes`), `items` (R13), `restore` ×2 (R17) | `AppointmentTest` |
| `AppointmentItem` | 5 | — | `AppointmentTest` |
| `AppointmentStatus` | 4 | — | `StatusMachinesTest` |
| `Availability` | 11 | `of`, `start`, `end` (R14: fronteira com `java.time`) | `AvailabilityPolicyTest` |
| `AvailabilityPolicy` | 4 | `covers`, `coversWhole`, `conflicts` ×2, `occupiedSlotStarts`, `addIfInWindow`, `gridFloor` (R14, R13; os predicados verificados são `coversAt`/`coversRange`/`overlapsAny`) | `AvailabilityPolicyTest` |
| `Barber`, `Cashier`, `Customer`, `Person`, `Phone`, `Product`, `ServiceOffering` | 4, 2, 4, 8, 3, 6, 5 | — | `EntitiesTest` |
| `DateTimeInterval` | 8 | `hashCode`, `toString` (R3) | `IntervalsTest` |
| `DayOfWeekPt` | 3 | — | `IntervalsTest` |
| `DomainException` + 5 subclasses | 2 + 10 | `status` abstrato | `DomainExceptionTest` |
| `DomainMessages`, `MovementType`, `PaymentMethod` | 1, 1, 1 | — | `DomainExceptionTest`, `LoyaltyTest` |
| `LoyaltyCalculator` | 5 | — | `LoyaltyTest` |
| `LoyaltyRule` | 12 | — | `LoyaltyTest` |
| `Money` | 12 | `hashCode`, `toString` (R3) | `MoneyTest` + RAC `RacSmoke` |
| `Percentage` | 5 | `hashCode`, `toString` (R3) | `PercentageTest` |
| `PointsLedger` | 7 | — | `LoyaltyTest` |
| `PointsMovement` | 12 | — | `LoyaltyTest` |
| `PriceEntry`, `ServicePriceEntry`, `ProductPriceEntry` | 10, 5, 5 | — | `PriceHistoryTest` |
| `PriceHistory` | 6 | `entries` (R13), `of` (R17) | `PriceHistoryTest` |
| `ResponseMasking`, `Role`, `RoleResolver` | 4, 4, 2 | — | `AccessPolicyTest` |
| `Sale` | 18 | `items` (R13), `restore` (R17) | `SaleTest` |
| `SaleItem` | 6 | — | `SaleTest` |
| `SaleStatus` | 4 | — | `StatusMachinesTest` |
| `TimeRange` | 7 | `hashCode`, `toString` (R3) | `IntervalsTest` |

Os códigos R* estão em [`docs/jml-notes.md`](../jml-notes.md), §4 (restrições encontradas) e §5 (métodos excluídos do ESC).

## Destaques para a apresentação

- `PriceHistory.changePrice`: invariante "no máximo uma entrada vigente" preservada ao encerrar a vigente e abrir a nova.
- `PointsLedger.redeem`: `requires cost <= balance`, `ensures balance == \old(balance) - cost`, `invariant balance >= 0`.
- `Sale.total()`: `max(0, Σ itens − desconto)` com laço anotado e limites de overflow provados.
- `LoyaltyRule` / `PointsMovement`: invariantes XOR (serviço **ou** produto; venda **ou** atendimento).
- `Money`: aritmética em centavos sem overflow, provada.

## Como reproduzir

```bash
export OPENJML_HOME=~/openjml
scripts/verify-all.sh
```

Os logs de cada execução ficam em `docs/verification/logs/` (ignorados pelo Git).
