# 6. Roteiro da apresentação

Roteiro para a entrega em sala (07 ou 09/12), na ordem que o professor pede: **descrição do problema**, **diagrama de classes**, **principais partes do código fonte anotado** e **estratégia de verificação e execução da verificação**. Os slides seguem essa ordem; cada slide tem notas do apresentador com o mesmo conteúdo, em forma curta.

- **Duração alvo:** cerca de 15 minutos, mais perguntas. A demo ao vivo (seção 4) usa menos de 1 minuto de comandos; o resto é explicação.
- **Quem fala:** sugestão pela divisão das issues: **André** abre, apresenta o problema e os diagramas (#40) e fecha com os resultados; **Fernando** apresenta o código anotado e a estratégia (#41). A demo é rodada por quem estiver no teclado; o outro narra.
- **Computador:** o do grupo, ligado ao projetor (o professor pede computador próprio). O ensaio completo foi feito no Mac do André e no Linux do Fernando (`04-estrategia-verificacao.md`, §4.4).

## Antes de entrar na sala (15 minutos antes)

1. Terminal na pasta do projeto, fonte grande (pelo menos 20 pt), tema claro ou escuro com bom contraste.
2. Ambiente:
   ```bash
   export OPENJML_HOME=~/openjml
   export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # só no Mac (JaCoCo não aceita JDK 25+)
   mvn -q clean test 2> /dev/null && echo "TESTES OK"
   ```
3. **Plano B:** rode uma vez `scripts/verify-all.sh` e `scripts/demo-mutation.sh`. Os logs ficam em `docs/verification/logs/`; se algo falhar ao vivo, mostre o mais recente com `ls -t docs/verification/logs/ | head`.
4. No editor, deixe abertos `src/main/java/br/ufrn/sigbarbershop/domain/PointsLedger.java` (o contrato de `redeem`) e `Sale.java`.
5. Slides abertos em tela cheia. **Sem internet na sala?** Use a versão exportada em PDF, que leva as fontes; a versão web e o `.pptx` dependem delas instaladas ou baixadas.
6. Desligue notificações.

## Seção 1 — Descrição do problema (≈ 3 min) · André

| Slide | Tempo | O que dizer |
|---|---:|---|
| 1. Capa | 0:20 | Apresentar o grupo e o roteiro: problema, diagramas, código anotado, verificação ao vivo, resultados. |
| 2. Um sistema de gestão para a barbearia | 1:00 | O SIG Barbershop foi feito pelo grupo em Banco de Dados, em Python. Passar pelos seis cards: pessoas e papéis, agenda (422 fora da disponibilidade, 409 ocupado), atendimentos com estados, catálogo com histórico de preços, vendas e fidelidade. São essas regras que viraram contratos JML. |
| 3. De Python para Java puro | 0:40 | A proposta pedia Java puro: cada biblioteca do Python foi trocada por uma implementação nossa (servidor HTTP, pool, validação, JWT, PBKDF2), mantendo o contrato da API. **O frontend original roda sem nenhuma alteração.** |
| 4. Regras que o original não cumpria | 1:00 | Antes de converter, analisamos o original e achamos regras que ele não cumpria (P1, P2, P3, D1). Especificar o defeito em JML exigiria um contrato descrevendo comportamento errado, então corrigimos. O N13 foi achado pela comparação automática das duas APIs. Lista completa: `docs/DIVERGENCES.md`. |

**Transição:** "Para que essas regras fossem prováveis, o código foi organizado assim."

## Seção 2 — Diagrama de classes (≈ 2 min 30) · André

| Slide | Tempo | O que dizer |
|---|---:|---|
| 5. Camadas | 0:50 | Quatro camadas; a verificação muda em cada uma. O **domínio** não faz entrada e saída, não usa lambdas e guarda o estado em primitivos e arrays: é o que o provador entende, e é provado inteiro pelo ESC. A regra prática: toda decisão de negócio de um serviço é delegada a um método do domínio. |
| 6. Modelo do domínio | 0:50 | As entidades e como se relacionam. Cliente, barbeiro e caixa são papéis de uma pessoa; o atendimento liga cliente e barbeiro e tem itens; a venda liga cliente e caixa e tem itens; cada movimentação de pontos tem exatamente uma origem. Setas tracejadas: referências por id. Se perguntarem do ER de Banco de Dados: agendamento e atendimento viraram uma entidade só, estoque não foi implementado, preços ficam em histórico (`01-descricao-problema.md`). |
| 7. Núcleo verificado | 0:50 | As mesmas classes, agora com as **invariantes** tiradas direto do código. Mostrar três: `Money` limitado a DECIMAL(10,2); `PriceHistory` com no máximo uma entrada vigente (um ∀ sobre pares); `PointsLedger` com saldo nunca negativo. Os diagramas são gerados do código por script, então não desatualizam. |

**Transição (troca para Fernando):** "Agora o código: como essas regras estão escritas em JML."

## Seção 3 — Código fonte anotado (≈ 4 min) · Fernando

| Slide | Tempo | O que dizer |
|---|---:|---|
| 8. Onde cada regra está | 0:30 | Mapa: cada regra de negócio é escrita uma vez, como contrato, na classe do domínio que a implementa. |
| 9. Máquina de estados | 0:45 | Dois comportamentos com pré-condições **disjuntas**: transição válida muda só o status; inválida tem `assignable \nothing` e vira 409. Só a ida para CONCLUIDO rende pontos, e CONCLUIDO é terminal: não há pontos em dobro (correção P2). |
| 10. Histórico de preços | 0:45 | Invariante com **∀** sobre pares: nunca duas entradas vigentes. A pós-condição de `changePrice` usa `\old` para dizer que as antigas ficam no lugar. |
| 11. Laço com invariante | 0:45 | `maintaining` limita a soma a cada volta (sem estouro de `long`), `decreases` prova que o laço termina. O ESC não aceita `\sum`; o laço anotado prova o limite sem ele. 21 laços do projeto são especificados assim. |
| 12. Saldo de pontos | 0:45 | Invariante `0 <= balance`; o resgate desconta exatamente `\old(balance) - cost`; saldo insuficiente não muda nada (422). **Apontar a linha em âmbar: é a que a demo vai remover.** |
| 13. Contrato de repositório | 0:30 | A interface não tem campos: o contrato fala de **atributos de modelo** (`count`, `contents`), e cada implementação os liga ao seu estado com `represents`. A mesma especificação vale para memória e MySQL. |

**Transição:** "Escrever o contrato é metade. A outra é checar."

## Seção 4 — Estratégia e execução da verificação (≈ 5 min) · Fernando narra, demo ao vivo

| Slide | Tempo | O que dizer |
|---|---:|---|
| 14. Três formas de checar | 0:45 | ESC prova para **todas** as entradas, sem executar; RAC checa os contratos enquanto o código roda; testes dão exemplos concretos de cada regra e erro. E o `--check` confere a sintaxe e os tipos dos contratos em todo o código. |
| 15. O que não é provado | 0:40 | Ser honesto faz parte da estratégia: `java.time` não tem especificação no OpenJML (invariantes também em números), sem `\sum` (laços), coleções do JDK e serviços com lambdas fora do ESC. **27 `skipesc` justificados, nenhum `assume`.** |
| 16. Ao vivo: seis passos | 0:15 | Anunciar a demo e **ir para o terminal**. |
| *(terminal)* Demo | ≈ 2:30 | Ver o roteiro abaixo. |
| 17. A mutação | 0:40 | Voltar aos slides depois do passo 4 se a saída do terminal estiver pequena. `InvariantExit`: sem a checagem, o saldo pode sair negativo. `Assignable`: o caso de erro promete não mudar nada, mas muda. **O provador achou o erro sem executar o programa e sem nenhum teste.** |

### A demo no terminal

| Passo | Comando | Dizer enquanto roda | Saída esperada | Tempo |
|---|---|---|---|---:|
| 1 | *(editor)* `PointsLedger.java` | Mostrar o contrato de `redeem` (o mesmo do slide 12). | — | 30 s |
| 2 | `scripts/verify-check.sh` | Confere a sintaxe e os tipos dos contratos em todo o código de produção. | `CHECK OK (0 warnings)` | 5 s |
| 3 | `scripts/verify-esc.sh` | O Z3 está provando cada método do pacote `domain` para todas as entradas possíveis. | `Valid: 235`, `Invalid: 0`, `ESC OK` | 25 s |
| 4 | `scripts/demo-mutation.sh` | O script copia o código para uma pasta temporária e apaga a checagem de saldo insuficiente; o repositório não é alterado. | `MUTATION CAUGHT` | 7 s |
| 5 | `scripts/verify-rac.sh` | Os contratos rodam junto com o código: `Money` e o pool de conexões com 12 threads. | `RAC OK` | 9 s |
| 6 | `mvn -q test 2> /dev/null && echo "TESTES OK"` | Os testes cobrem todas as camadas, inclusive o que o ESC não alcança. | `TESTES OK` | 5 s |

**Se algo falhar:** não depure ao vivo. Diga "temos o log desta execução" e mostre o último log do plano B (`ls -t docs/verification/logs/ | head`, depois `cat` no arquivo). Sintomas conhecidos e o que fazer: `04-estrategia-verificacao.md`, "Se algo der errado".

## Seção 5 — Resultados (≈ 1 min 30) · André

| Slide | Tempo | O que dizer |
|---|---:|---|
| 18. O que a verificação entrega | 0:40 | 235 métodos provados e 0 inválidos; nenhum `assume`; 495 testes; 96,3% das linhas cobertas; 73 rotas com o frontend original funcionando; e 0 diferenças não documentadas em 159 comparações com a API Python. Tudo reproduzível pelos scripts. |
| 19. Quantitativos | 0:30 | Os números da planilha entregue no SIGAA, gerados por script a partir do código: 136 classes com JML, 431 métodos com contrato, 86 invariantes, 21 laços especificados. |
| 20. Obrigado | — | Abrir para perguntas. |

## Perguntas prováveis

| Pergunta | Resposta curta |
|---|---|
| Por que o ESC não roda nos serviços? | As operações acontecem dentro de transações escritas com lambdas, que o provador não acompanha. Por isso toda decisão de negócio fica no domínio, que é provado; nos serviços, o `--check` confere os contratos e os testes os exercitam. |
| O que é `skipesc`? Não é trapaça? | Desliga o ESC num método específico. São 27, todos na fronteira com `java.time` ou em cópias de coleções, sem regra de negócio, e cada um tem o motivo registrado em `docs/verification/RESULTS.md`. A regra que eles usam é provada em outro método (por exemplo, `coversRange`). |
| E `assume`? | Nenhum. Um `assume` faria o provador aceitar algo sem provar; usamos só como andaime e removemos todos. |
| As especificações de `java.time` são confiáveis? | São nossas (`specs/java/time/`) e declaram só a pureza de métodos como `isBefore` e `toSecondOfDay` e alguns limites de valores; por isso são confiadas, não provadas. Para não depender delas, os invariantes guardam datas e horas também como números. |
| Como sabem que a versão Java faz o mesmo que a original? | Um script manda as mesmas 159 requisições às duas APIs a partir do mesmo seed e compara as respostas; toda diferença está documentada e foi decidida. O frontend original também foi validado contra a API Java. |
| A mutação não é combinada? | O script só apaga uma linha e roda o mesmo ESC. Qualquer outra mutação que quebre o contrato também é pega; se quiserem, dá para apagar outra checagem ao vivo no editor e rodar `scripts/verify-esc.sh`. |
| Por que guardar dinheiro em centavos? | Para não ter arredondamento de `double` e para o ESC conseguir provar a ausência de overflow com limites inteiros (DECIMAL(10,2) do MySQL). |

## Entrega no SIGAA (arquivo compactado)

- Projeto Java com as anotações JML: `scripts/package.sh --test` gera o zip a partir do repositório e o testa.
- Planilha de quantitativos: `docs/entrega/planilha-quantitativos.xlsx`.
- Slides: exportar o deck em PDF (e, se quiserem, `.pptx`) e colocar no zip.
