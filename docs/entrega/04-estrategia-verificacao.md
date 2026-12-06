# 4. Estratégia de verificação

## 4.1 Três formas de checar o mesmo contrato

Cada regra de negócio é escrita **uma vez**, como contrato JML no código (§3), e checada de três formas complementares:

| Forma | Ferramenta | O que garante | Custo e limite |
|---|---|---|---|
| **ESC** (verificação estática) | `openjml --esc` + provador Z3 (`scripts/verify-esc.sh`) | Para **todas** as entradas que respeitam as pré-condições, o método cumpre as pós-condições e mantém as invariantes, sem `NullPointerException`, índice fora do array ou overflow. Não executa nada: é uma prova. | Só funciona em código simples o bastante para o provador. Fica restrito ao pacote `domain` (cerca de 25 s). |
| **RAC** (checagem em tempo de execução) | `openjml --rac` (`scripts/verify-rac.sh`) | Compila os contratos como checagens que rodam junto com o código: uma violação numa execução real é acusada na hora. | Só vê os casos executados. Roda nos drivers `RacSmoke` (`Money`) e `PoolRac` (pool de conexões com 12 threads). |
| **Testes JUnit** | `mvn test` | Exemplos concretos de cada regra, inclusive os casos de erro (404, 409, 422), e a paridade com a API Python. | Só vê os exemplos escritos, mas cobre todo o código, inclusive o que o ESC não alcança. |

Além disso, `openjml --check` (`scripts/verify-check.sh`) confere a **sintaxe e os tipos** dos contratos em todo o código de produção. Um contrato mal escrito em qualquer pacote quebra a verificação, mesmo fora do ESC.

Resultados atuais (`docs/verification/RESULTS.md`): **235 métodos provados pelo ESC, 0 inválidos, 0 timeouts**, 27 com `skipesc` justificado e **nenhum `assume`**; `--check` sem erros nem avisos; RAC sem violações; `mvn test` verde.

## 4.2 Separação entre domínio e infraestrutura

A arquitetura foi desenhada para que a parte importante seja provável:

- **`domain`: provado pelo ESC.** Todas as regras de negócio moram aqui: dinheiro, intervalos, agenda, máquinas de estado, histórico de preços, venda, atendimento, fidelidade e pontos, papéis e acesso. As classes não fazem I/O, não usam lambdas e guardam o estado em campos primitivos e arrays, que é o que o provador entende bem. O conjunto alvo é o pacote inteiro (`verification/targets.txt`).
- **`repository`: contratos com atributos de modelo.** As interfaces descrevem o efeito de cada operação sobre `count` e `contents` (§3.8), e as implementações ligam o modelo ao estado real com `represents`. O `--check` confere os contratos, e a suíte abstrata de testes de contrato os exercita.
- **`service`: contratos de erro.** Cada serviço declara, com `normal_behavior` e `exceptional_behavior`, quando lança 404, 409 ou 422. O ESC não roda aqui porque as operações acontecem dentro de transações escritas com lambdas (`tx.inTransaction(() -> ...)`), mas o `--check` confere os contratos, e os testes JUnit os exercitam.
- **`http` e `app`: fora da especificação.** Roteamento, JSON, JWT e CORS são infraestrutura sem regra de negócio, verificados por testes.

A regra prática é: **toda decisão de negócio que um serviço toma é delegada a um método do domínio**, que é provado. O serviço só busca os dados, chama o domínio e grava o resultado.

## 4.3 Limitações

- **Fronteira com `java.time`.** O OpenJML não traz especificação de `LocalDate`/`LocalTime`/`LocalDateTime`. As que usamos estão em `specs/java/time/` e foram escritas por nós, então são **confiadas**, não provadas. Para não depender delas, os invariantes guardam datas e horas também como números (dias e segundos, R7), e os métodos que precisam montar objetos de data, como `Availability.start()` e `AvailabilityPolicy.conflicts`, ficaram com `skipesc` (R14). Os predicados que eles usam (`coversAt`, `coversRange`, `overlapsAny`) são provados sobre os números.
- **Sem somatório.** O ESC não aceita `\sum`. Por isso, o caso de estouro do total de uma venda é especificado com `behavior` (admite as duas saídas, R21), e o total em si é provado por um laço com invariante (§3.6).
- **Coleções do JDK.** Métodos `pure` que montam uma `List` para devolver (cópias de leitura) não são prováveis (R13) e ficaram com `skipesc`. Eles não têm regra de negócio.
- **Serviços, repositórios e HTTP fora do ESC.** Como explicado em §4.2, para eles a garantia vem do `--check` e dos testes, não de prova.
- **Limites artificiais.** Para provar ausência de overflow, os tamanhos têm teto: até `MAX_ENTRIES` (2^20) entradas no histórico de preços, até 1.000 itens por venda (`MAX_ITEMS`) e saldo de pontos até 10^18. São valores muito acima de qualquer uso real.
- **Ferramenta.** O OpenJML 21.0.29 roda só em Linux e macOS; no Windows, pelo WSL. Cada contorno de limitação está registrado com o sintoma em `docs/jml-notes.md` (restrições R1 a R28), e cada `skipesc`, com o motivo, em `docs/verification/RESULTS.md`.

## 4.4 Roteiro da demonstração ao vivo

Duração prevista: **cerca de 8 minutos**, contando a explicação. Os tempos de cada comando foram medidos no ambiente de desenvolvimento; numa máquina mais lenta, podem dobrar. O ensaio no computador da apresentação (issue #43) confirma os tempos reais.

### Antes de apresentar (5 minutos antes)

```bash
cd ~/sig-barbershop-java
```

```bash
export OPENJML_HOME=~/openjml
```

```bash
mvn -q clean test
```

**macOS:** se o `java` padrão for um JDK 25 ou mais novo (o Homebrew instala o mais recente), o JaCoCo do projeto não instrumenta as classes e o `mvn` despeja milhares de linhas de stack trace, embora os testes passem. Antes de tudo, aponte o Maven para o JDK 21 (o OpenJML usa o JDK embutido e não é afetado):

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

O `mvn test` aqui é só para aquecer o cache do Maven e confirmar que está tudo verde. Abra no editor `src/main/java/br/ufrn/sigbarbershop/domain/PointsLedger.java` e `Sale.java`. Aumente a fonte do terminal.

**Plano B:** rode `scripts/verify-all.sh` e `scripts/demo-mutation.sh` uma vez antes. Os logs ficam em `docs/verification/logs/`; se algo falhar ao vivo, mostre o log mais recente com `ls -t docs/verification/logs/ | head` e `cat`.

### Passo 1: mostrar um contrato (1 min, sem comando)

No editor, `PointsLedger.java`: o invariante `0 <= balance` e o contrato de `redeem` (§3.7). Explique os dois casos: saldo suficiente desconta exatamente o custo; saldo insuficiente não muda nada e lança erro 422.

### Passo 2: contratos bem formados em todo o código (cerca de 5 s)

```bash
scripts/verify-check.sh
```

Saída esperada:

```
== openjml --check (148 files) -> docs/verification/logs/check-AAAAMMDD-HHMMSS.log
CHECK OK (0 warnings)
```

### Passo 3: prova estática do domínio (cerca de 30 s)

```bash
scripts/verify-esc.sh
```

Enquanto roda, explique que o Z3 está provando cada método do pacote `domain` para **todas** as entradas possíveis. Saída esperada:

```
== openjml --esc (42 files) -> docs/verification/logs/esc-AAAAMMDD-HHMMSS.log
  Valid:        235
  Invalid:      0
  Timeout:      0
  Error:        0
  Skipped:      27
 TOTAL METHODS: 262
 DURATION:         25.0 secs
ESC OK
```

`Skipped` são os 27 métodos com `skipesc` justificado (§4.3).

### Passo 4: mutação controlada que falha (cerca de 10 s)

```bash
scripts/demo-mutation.sh
```

O script copia o código para uma pasta temporária, **apaga a checagem de saldo insuficiente** de `PointsLedger.redeem` e roda o ESC só nessa classe. O repositório não é alterado. Saída esperada:

```
== mutation: PointsLedger.redeem without the 'cost > balance' check
@@ -127,9 +127,6 @@
         if (cost <= 0) {
             throw new IllegalArgumentException("cost must be > 0");
         }
-        if (cost > balance) {
-            throw new BusinessRuleException(DomainMessages.INSUFFICIENT_POINTS);
-        }
         balance = balance - cost;
     }
 }
== openjml --esc on the mutated PointsLedger -> docs/verification/logs/mutation-AAAAMMDD-HHMMSS.log
  Valid:        23
  Invalid:      1
  Timeout:      0
  Error:        0
  Skipped:      1
-- failed proof obligations:
   PointsLedger.java:126  InvariantExit (method redeem)
   PointsLedger.java:130  Assignable (method redeem)
MUTATION CAUGHT: the ESC rejects the mutated code (expected)
```

Explique as duas falhas: **`InvariantExit`** quer dizer que, sem a checagem, o saldo pode ficar negativo ao sair do método, quebrando `0 <= balance`; **`Assignable`** quer dizer que, no caso de saldo insuficiente, o contrato promete não mudar nada (`assignable \nothing`), mas o código agora muda o saldo. O provador acha o erro **sem executar o programa e sem nenhum teste**.

### Passo 5: checagem em tempo de execução (cerca de 6 s)

```bash
scripts/verify-rac.sh
```

Saída esperada:

```
== RAC RacSmoke
   OK: RAC smoke OK: 106.00
== RAC PoolRac
   OK: RAC pool OK: 2400 borrow/release in 12 threads
RAC OK (log: docs/verification/logs/rac-AAAAMMDD-HHMMSS.log)
```

O `PoolRac` exercita o pool de conexões (infraestrutura, fora do ESC) com 12 threads e os contratos dele ligados.

### Passo 6: testes e métricas (cerca de 30 s)

```bash
mvn -q test 2> /dev/null && echo "TESTES OK"
```

O `2> /dev/null` esconde o log de um teste que provoca um erro 500 de propósito (`ApiServerTest`). Se aparecer só o prompt, sem `TESTES OK`, algum teste falhou: rode de novo sem o redirecionamento para ver qual.

```bash
scripts/metrics.sh | sed -n '9,35p'
```

O primeiro deve terminar com `TESTES OK`. O segundo mostra o resumo das métricas (§5): tipos, métodos com contrato, linhas de JML e métodos provados.

### Se algo der errado

| Sintoma | O que fazer |
|---|---|
| `OPENJML_HOME is not set` | `export OPENJML_HOME=~/openjml` e repetir |
| ESC demorando mais de 1 minuto | Interromper (`Ctrl+C`) e mostrar o último `esc-*.log` do plano B |
| `mvn test` falha só no `SimpleConnectionPoolTest` | Teste sensível a tempo; rodar de novo |
| Sem rede no computador da apresentação | O Maven já foi aquecido antes; usar `mvn -o -q test` (offline) |
| `mvn` imprime milhares de linhas com `Unsupported class file major version` | JDK novo demais para o JaCoCo: `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` (macOS) e repetir |
| Passo 4 termina com `MUTATION NOT CAUGHT` | A mutação não foi aplicada; confira se o `scripts/demo-mutation.sh` está atualizado (a versão antiga usava `sed -i`, que no macOS tem outra sintaxe) |

### Ensaio (issue #43)

Rodado do início ao fim num MacBook (Apple Silicon, macOS, OpenJML 21.0.29 para macOS, Maven com JDK 21), em 06/12/2026. Todas as saídas bateram com as esperadas acima.

| Passo | Comando | Tempo medido |
|---|---|---:|
| Preparação | `mvn -q clean test` | 7 s |
| 2 | `scripts/verify-check.sh` | 5 s |
| 3 | `scripts/verify-esc.sh` (235 provados, 0 inválidos) | 25 s |
| 4 | `scripts/demo-mutation.sh` (`MUTATION CAUGHT`) | 7 s |
| 5 | `scripts/verify-rac.sh` | 9 s |
| 6 | `mvn -q test` + `scripts/metrics.sh` | 6 s |

Repetido no **Linux** (Ubuntu, `amd64`, OpenJML 21.0.29 para Linux, JDK 21, o mesmo ambiente do WSL), em 06/12/2026, já com todas as rotas da #34 e a suíte HTTP da #50. Todas as saídas bateram com as esperadas; só mudaram o número de arquivos do `--check` (148) e o tempo dos testes, que agora sobem a API para testar as 73 rotas:

| Passo | Comando | Tempo medido |
|---|---|---:|
| Preparação | `mvn -q clean test` | 26 s |
| 2 | `scripts/verify-check.sh` (148 arquivos) | 3 s |
| 3 | `scripts/verify-esc.sh` (235 provados, 0 inválidos) | 30 s |
| 4 | `scripts/demo-mutation.sh` (`MUTATION CAUGHT`) | 6 s |
| 5 | `scripts/verify-rac.sh` | 5 s |
| 6 | `mvn -q test` + `scripts/metrics.sh` | 25 s |

Os comandos somam pouco mais de 1 minuto; o restante dos 8 minutos é explicação. O ensaio encontrou e corrigiu dois problemas: o `sed -i` do passo 4 no macOS e o ruído do JaCoCo com JDK novo (acima). Os logs do plano B ficam em `docs/verification/logs/` da máquina onde o ensaio rodou (ignorados pelo git).
