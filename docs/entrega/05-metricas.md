# 5. Métricas

Gerado por `scripts/metrics.sh` em 2026-12-07. Não edite à mão: rode o script de novo.

- **Fonte:** `src/main/java` (produção) e `src/test/java` (testes), lidos com o parser do próprio JDK.
- **JML:** contado nos comentários `//@` e `/*@ ... @*/`.
- **Provas:** log do ESC `docs/verification/logs/esc-20261207-092213.log`.

## 5.1 Resumo

| Métrica | Valor |
|---|---:|
| Arquivos `.java` de produção | 158 |
| Tipos (classes + interfaces + enums + records) | 207 |
| Classes | 121 |
| Interfaces | 22 |
| Enums | 9 |
| Records | 55 |
| Métodos (sem construtores) | 989 |
| Construtores | 114 |
| Métodos e construtores com contrato JML | 431 |
| Tipos com invariante JML | 48 |
| Linhas totais | 14950 |
| Linhas de código (LOC, sem comentários e linhas em branco) | 9157 |
| Linhas de especificação JML | 2335 |
| Linhas de comentário comum | 1700 |
| Anotações JML (soma das palavras-chave da §5.3) | 3418 |
| Métodos provados pelo ESC | 235 |
| Métodos com `skipesc` (justificados em `docs/verification/RESULTS.md`) | 27 |
| Arquivos de teste | 63 |
| Métodos `@Test` | 437 |
| Linhas de código de teste (LOC) | 6844 |

## 5.2 Por pacote

| Pacote | Arquivos | Tipos | Métodos | Construtores | Com contrato | Com invariante | LOC | Linhas JML | Provados (ESC) | `skipesc` |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `app` | 9 | 11 | 50 | 8 | 13 | 0 | 649 | 14 | 0 | 0 |
| `domain` | 42 | 42 | 219 | 38 | 235 | 23 | 1695 | 1360 | 235 | 27 |
| `http` | 31 | 64 | 225 | 29 | 1 | 0 | 2928 | 1 | 0 | 0 |
| `repository` | 43 | 58 | 368 | 25 | 101 | 25 | 2256 | 462 | 0 | 0 |
| `service` | 33 | 32 | 127 | 14 | 81 | 0 | 1629 | 498 | 0 | 0 |
| **Total** | 158 | 207 | 989 | 114 | 431 | 48 | 9157 | 2335 | 235 | 27 |

## 5.3 Anotações JML por palavra-chave (produção)

| Palavra-chave | `app` | `domain` | `http` | `repository` | `service` | Total |
|---|---:|---:|---:|---:|---:|---:|
| `normal_behavior` | 0 | 198 | 0 | 97 | 59 | 354 |
| `exceptional_behavior` | 0 | 54 | 0 | 2 | 56 | 112 |
| `behavior` | 0 | 9 | 0 | 2 | 18 | 29 |
| `also` | 0 | 59 | 0 | 4 | 56 | 119 |
| `requires` | 1 | 245 | 1 | 54 | 129 | 430 |
| `ensures` | 0 | 297 | 0 | 141 | 86 | 524 |
| `signals` | 0 | 2 | 0 | 1 | 12 | 15 |
| `signals_only` | 1 | 66 | 0 | 3 | 75 | 145 |
| `assignable` | 0 | 46 | 0 | 36 | 0 | 82 |
| `assigns` | 0 | 0 | 0 | 0 | 0 | 0 |
| `invariant` | 0 | 58 | 0 | 28 | 0 | 86 |
| `initially` | 0 | 0 | 0 | 0 | 0 | 0 |
| `constraint` | 0 | 9 | 0 | 0 | 0 | 9 |
| `represents` | 0 | 0 | 0 | 12 | 0 | 12 |
| `model` | 0 | 0 | 0 | 24 | 0 | 24 |
| `\datagroup` | 0 | 0 | 0 | 12 | 0 | 12 |
| `maintaining` | 0 | 46 | 0 | 0 | 0 | 46 |
| `loop_invariant` | 0 | 0 | 0 | 0 | 0 | 0 |
| `decreases` | 0 | 21 | 0 | 0 | 0 | 21 |
| `loop_writes` | 0 | 4 | 0 | 0 | 0 | 4 |
| `assert` | 0 | 0 | 0 | 0 | 0 | 0 |
| `pure` | 12 | 156 | 0 | 27 | 2 | 197 |
| `spec_pure` | 0 | 46 | 0 | 31 | 0 | 77 |
| `spec_public` | 0 | 97 | 0 | 28 | 73 | 198 |
| `helper` | 0 | 57 | 0 | 0 | 0 | 57 |
| `nullable` | 7 | 45 | 105 | 58 | 69 | 284 |
| `skipesc` | 0 | 26 | 0 | 0 | 0 | 26 |
| `\forall` | 0 | 39 | 0 | 4 | 0 | 43 |
| `\exists` | 0 | 7 | 0 | 1 | 0 | 8 |
| `\old` | 0 | 47 | 0 | 46 | 0 | 93 |
| `\result` | 0 | 246 | 0 | 67 | 98 | 411 |

## 5.4 Como os números são contados

- **Tipos e métodos:** inclui tipos aninhados (como os records de DTO) e métodos abstratos de interfaces (104 no total). Construtores implícitos não contam.
- **Com contrato:** o método ou construtor tem logo antes de si um comentário JML com `requires`, `ensures`, `assignable`, `signals`, `*_behavior` ou `pure`.
- **LOC:** linhas com código Java. Linhas só de JML ou só de comentário ficam de fora; uma linha com código e uma anotação curta, como `/*@ nullable @*/ String x;`, conta como código.
- **Palavras-chave:** cada ocorrência conta uma vez. `behavior` não inclui `normal_behavior`/`exceptional_behavior`, e `pure` não inclui `spec_pure`.
- **Testes:** `@Test` conta os métodos escritos. O Maven executa mais casos, porque a suíte abstrata de contrato dos repositórios roda uma vez para cada implementação.
- **Provados:** métodos com `Completed proof ... - no warnings` no log do ESC, que roda só no conjunto alvo (`verification/targets.txt`).

## 5.5 Planilha de quantitativos da disciplina

Valores da `docs/entrega/planilha-quantitativos.xlsx`, na ordem das colunas da planilha (código de produção).

| Coluna | Campo da planilha | Valor | Como é contado |
|---|---|---:|---|
| B | Número de Classes com Anotações JML | 136 | classes, enums e records com JML no próprio corpo (tipos aninhados contam à parte) |
| C | Quantidade de Métodos com Anotações JML | 431 | métodos e construtores com contrato logo antes (§5.4) |
| D | Quantidade de Subclasses com Anotações JML (Especificação de Herança) | 20 | classes com `extends` e JML |
| E | Quantidade de Interfaces/Classes Abstratas com Anotações JML | 22 | interfaces e classes `abstract` com JML |
| F | Quantidade de Classes que Implementam Interfaces com Anotações JML | 27 | classes, enums e records com `implements` e JML |
| G | invariant | 86 |  |
| H | initially | 0 |  |
| I | constraint | 9 |  |
| J | requires | 430 |  |
| K | ensures | 524 |  |
| L | assignable ou assigns | 82 |  |
| M | pure | 197 | só `pure`; `spec_pure`: 77 |
| N | helper | 57 |  |
| O | normal_behaviour | 354 | grafado `normal_behavior` no código |
| P | exceptional_behaviour | 112 | grafado `exceptional_behavior` no código |
| Q | signals_only | 145 |  |
| R | also | 119 |  |
| S | \forall | 43 |  |
| T | \exists | 8 |  |
| U | assert | 0 | `assert` em JML (0) e do Java (0), que o OpenJML também verifica |
| V | Loops especificados | 21 | laços com `maintaining`/`loop_invariant`/`decreases`/`loop_writes` logo acima (de 103 laços) |
| W | Modelos (represents) | 12 | cláusulas `represents`; atributos `model`: 24 |
