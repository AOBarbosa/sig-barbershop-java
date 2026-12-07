# 6. Roteiro da apresentação

Roteiro completo para a entrega em sala (07 ou 09/12): **o que fazer no computador** (comandos prontos para copiar e colar) e **o que dizer em cada slide**. A ordem segue o que o professor pede: descrição do problema, diagrama de classes, principais partes do código anotado, estratégia de verificação e execução da verificação.

- **Duração alvo:** cerca de 15 minutos, mais perguntas. Os comandos da verificação ao vivo somam menos de 1 minuto.
- **Quem fala (sugestão):** **André** abre, apresenta o problema e os diagramas e fecha com os resultados; **Fernando** apresenta o código anotado e a verificação. Quem estiver no teclado roda os comandos; o outro narra.
- **Slides:** `docs/entrega/07-slides.pdf` (18 slides). Os slides tratam só deste projeto; a origem em Python é comentada na abertura, sem slide.

Sumário: [Parte A — Guia de execução](#parte-a--guia-de-execução-copie-e-cole) · [Parte B — Fala por slide](#parte-b--fala-por-slide) · [Parte C — Perguntas prováveis](#parte-c--perguntas-prováveis)

---

## Parte A — Guia de execução (copie e cole)

Todos os comandos supõem o projeto em `~/Documents/logica-software/sig-babershop-java` e o OpenJML em `~/openjml`, como no computador do André, onde todos foram testados (07/12). Em outro computador, troque só a primeira linha do bloco A1.

> **Importante:** os `export` valem só para o terminal em que foram digitados. Rode o bloco A1 **no mesmo terminal** em que vai fazer a demo.

### A0. Na véspera (uma vez)

Confere se tudo está instalado. Cada linha deve imprimir uma versão:

```bash
java -version 2>&1 | head -1; mvn -version 2>&1 | head -1; ~/openjml/openjml --version; /usr/libexec/java_home -v 21
```

Esperado: um Java, o Maven 3.9+, `openjml 21.0.29` e um caminho de JDK 21. Sem o JDK 21, instale com `brew install openjdk@21`.

Se forem mostrar as telas (bloco A4), monte as imagens do Docker na véspera, porque a primeira vez demora alguns minutos: faça o bloco A4 inteiro uma vez e depois `docker compose down`.

### A1. Quinze minutos antes: preparar o terminal

1. Abra o Terminal, aumente a fonte (⌘ e + algumas vezes) e deixe a janela grande.
2. Cole o bloco inteiro:

```bash
cd ~/Documents/logica-software/sig-babershop-java
export OPENJML_HOME=~/openjml
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
clear
```

> Por que o JDK 21: o Java padrão do Homebrew é mais novo do que o JaCoCo (cobertura) aceita; com ele, o Maven despeja milhares de linhas de erro, embora os testes passem.

3. Aqueça o Maven e confira que tudo está verde (cerca de 10 s):

```bash
mvn -q clean test 2> /dev/null && echo "TESTES OK"
```

4. Gere os logs do **plano B** (cerca de 1 min). Se algo falhar ao vivo, você mostra estes:

```bash
scripts/verify-all.sh && scripts/demo-mutation.sh && clear && echo "PRONTO PARA A DEMO"
```

5. Desligue as notificações (Central de Controle › Foco › Não Perturbe) e abra os slides em tela cheia.

### A2. A demo da verificação (seção 4 da apresentação)

Rode um bloco por vez, **no terminal do passo A1**. O que dizer enquanto cada um roda está na Parte B, slide 14.

**Passo 1 — mostrar o contrato que vai ser verificado** (o invariante e o `redeem` de `PointsLedger`):

```bash
clear; sed -n '20p;111,134p' src/main/java/br/ufrn/sigbarbershop/domain/PointsLedger.java
```

**Passo 2 — os contratos estão bem escritos em todo o código** (cerca de 5 s). Esperado: `CHECK OK (0 warnings)`.

```bash
clear; scripts/verify-check.sh
```

**Passo 3 — a prova estática do domínio** (cerca de 25 s). Esperado: `Valid: 235`, `Invalid: 0`, `ESC OK`.

```bash
clear; scripts/verify-esc.sh
```

**Passo 4 — tirar uma linha e ver o provador acusar** (cerca de 7 s). Esperado: as duas falhas (`InvariantExit` e `Assignable`) e `MUTATION CAUGHT`. O repositório não é alterado.

```bash
clear; scripts/demo-mutation.sh
```

**Passo 5 — os contratos checados durante a execução** (cerca de 9 s). Esperado: `RAC OK`.

```bash
clear; scripts/verify-rac.sh
```

**Passo 6 — os testes** (cerca de 5 s). Esperado: `TESTES OK`.

```bash
clear; mvn -q test 2> /dev/null && echo "TESTES OK"
```

**Extra, se pedirem os números:**

```bash
clear; scripts/metrics.sh | sed -n '9,35p'
```

### A3. Opcional: a API rodando (em memória, sem banco)

Mostra o sistema respondendo de verdade, com os dados de exemplo carregados na memória. Use **dois terminais**. Não rode junto com o bloco A4: os dois usam a porta 8000.

**Terminal 1 — subir a API** (fica rodando; para parar, `Ctrl + C`):

```bash
cd ~/Documents/logica-software/sig-babershop-java && mvn -q compile && JWT_SECRET=dev-secret-troque-em-producao-32-bytes+ API_PORT=8000 java -cp target/classes br.ufrn.sigbarbershop.app.Main
```

Pronto quando aparecer `SIG Barbershop API on http://localhost:8000`.

**Terminal 2 — conversar com a API.** Cole um bloco por vez:

1. Está no ar:

```bash
curl -s http://localhost:8000/health; echo
```

2. Sem login, a lista de pessoas mostra **só os barbeiros**, sem CPF nem e-mail (regra de acesso):

```bash
curl -s http://localhost:8000/pessoas; echo
```

3. A comissão do barbeiro aparece **só para o administrador**: primeiro sem login (`null`), depois logado como admin (`45.0`):

```bash
curl -s http://localhost:8000/barbeiros/7; echo
curl -s -c /tmp/sig-admin.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/auth/login -d '{"email":"roberto@email.com","senha":"admin123"}'; echo
curl -s -b /tmp/sig-admin.txt http://localhost:8000/barbeiros/7; echo
```

4. O cliente faz login e agenda com o barbeiro 6 na segunda, 14/12, às 10:00. Esperado: o atendimento criado, com `"status":"AGENDADO"`:

```bash
curl -s -c /tmp/sig-cliente.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/auth/login -d '{"email":"carlos@email.com","senha":"cliente123"}'; echo
curl -s -b /tmp/sig-cliente.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/atendimentos -d '{"CLIENTE_PESSOA_id_pessoa":1,"BARBEIRO_PESSOA_id_pessoa":6,"data_hora_inicio":"2026-12-14T10:00:00"}'; echo
```

5. As regras da agenda, uma por linha: **mesmo horário** ("Horario indisponivel", 409), **antes da disponibilidade**, que começa às 08:00 ("Horario fora da disponibilidade", 422), e **para outro cliente** ("Cliente so pode agendar atendimento para si mesmo", 403):

```bash
curl -s -b /tmp/sig-cliente.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/atendimentos -d '{"CLIENTE_PESSOA_id_pessoa":1,"BARBEIRO_PESSOA_id_pessoa":6,"data_hora_inicio":"2026-12-14T10:00:00"}'; echo
curl -s -b /tmp/sig-cliente.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/atendimentos -d '{"CLIENTE_PESSOA_id_pessoa":1,"BARBEIRO_PESSOA_id_pessoa":6,"data_hora_inicio":"2026-12-14T07:00:00"}'; echo
curl -s -b /tmp/sig-cliente.txt -H 'Content-Type: application/json' -X POST http://localhost:8000/atendimentos -d '{"CLIENTE_PESSOA_id_pessoa":2,"BARBEIRO_PESSOA_id_pessoa":6,"data_hora_inicio":"2026-12-14T11:00:00"}'; echo
```

6. Os horários ocupados do barbeiro 6 nesse dia (é o que a tela de agendamento usa). Esperado: `[{"data_hora_inicio":"2026-12-14T10:00:00"}]`:

```bash
curl -s "http://localhost:8000/barbeiros/6/horarios-ocupados?inicio=2026-12-14T00:00:00&fim=2026-12-14T23:59:59"; echo
```

Os dados ficam só na memória: ao parar e subir a API de novo, tudo volta ao seed, e a sequência pode ser repetida. Os mesmos comandos funcionam com a API do bloco A4 (sobre o MySQL); lá, para repetir, é preciso voltar o banco ao seed (`docker compose down -v`).

### A4. Opcional: o sistema completo com telas (Docker: MySQL + API + frontend)

Precisa do **Docker Desktop aberto**. A primeira vez demora alguns minutos (baixa imagens e monta o frontend): **faça na véspera**, e na sala só suba de novo (passo 2, que então leva segundos).

1. Abra o Docker Desktop e espere o ícone da baleia parar de animar:

```bash
open -a Docker
```

2. Suba tudo (MySQL, API Java e o frontend):

```bash
cd ~/Documents/logica-software/sig-babershop-java && DB_PORT=3307 FRONTEND_DIR=~/Documents/bd/sig-babershop/frontend docker compose up --build -d
```

> `DB_PORT=3307`: no Mac do André, a porta 3306 já é do MySQL instalado no sistema; sem isso, o Docker falha com `port is already allocated` / `address already in use`. `FRONTEND_DIR`: onde está o frontend original.

3. Confira que os três estão no ar (`db` deve aparecer como `healthy`):

```bash
docker compose ps
```

4. Abra o sistema no navegador (espere uns 10 segundos depois do passo 2) e entre com um dos logins:

```bash
open http://localhost:3000
```

| Papel | E-mail | Senha |
|---|---|---|
| Administrador | `roberto@email.com` | `admin123` |
| Funcionário (barbeiro) | `marcos@email.com` | `func123` |
| Cliente | `carlos@email.com` | `cliente123` |

5. Ao terminar, pare tudo (os dados ficam guardados no MySQL do Docker):

```bash
docker compose down
```

Para voltar os dados ao seed original (apaga o banco do Docker):

```bash
docker compose down -v
```

### A5. Se algo der errado

| Sintoma | O que fazer |
|---|---|
| `OPENJML_HOME is not set` | Você está em outro terminal: cole de novo o bloco A1. |
| Milhares de linhas com `Unsupported class file major version` | Faltou o JDK 21: cole de novo o bloco A1. |
| ESC demorando mais de 1 minuto | `Ctrl + C` e mostre o log do plano B (próxima linha). |
| Qualquer passo da demo falhou | Mostre o log da execução de antes: `ls -t docs/verification/logs/ \| head` e depois `cat docs/verification/logs/<arquivo>`. Não tente depurar ao vivo. |
| `mvn test` falha só no `SimpleConnectionPoolTest` | Teste sensível a tempo: rode de novo. |
| Sem internet na sala | O Maven já foi aquecido no A1; use `mvn -o -q test`. Os slides em PDF não precisam de internet. |
| `Address already in use` ao subir a API | Já há algo na porta 8000 (outra API ou o Docker): pare o outro (`Ctrl + C` ou `docker compose down`). |
| `curl: (7) Failed to connect` | A API não está no ar: veja o terminal 1 (ou `docker compose ps`). |
| Docker: `Cannot connect to the Docker daemon` | O Docker Desktop não está aberto: `open -a Docker` e espere. |
| Docker: `port is already allocated` na 3306 | Faltou o `DB_PORT=3307` no passo 2 do A4. |
| Tela de login do frontend recusa o login | Os dados do Docker podem estar de uma versão antiga: `docker compose down -v` e suba de novo. |

---

## Parte B — Fala por slide

Texto sugerido, para falar com suas palavras. Os tempos somam cerca de 15 minutos.

### Seção 1 — Descrição do problema (≈ 2 min) · André

**Slide 1 — Capa (20 s).**
"Boa tarde. Somos o André e o Fernando, e vamos apresentar o SIG Barbershop em Java com JML. A apresentação segue cinco partes: o problema, o diagrama de classes, o código anotado, a estratégia de verificação, com a verificação rodando ao vivo, e os resultados."

**Fala de abertura, sem slide (40 s).**
"Um contexto rápido: o SIG Barbershop foi feito por nós na disciplina de Banco de Dados, em Python. Para esta disciplina, reescrevemos o backend em Java puro, sem frameworks, e especificamos as regras de negócio em JML, verificadas com o OpenJML. A interface web continua a mesma. Daqui em diante, tudo o que vamos mostrar é este projeto em Java."

**Slide 2 — Um sistema de gestão para a barbearia (1 min).**
"O sistema cobre o dia a dia de uma barbearia. Toda pessoa tem um cadastro único, e o papel dela, administrador, funcionário ou cliente, é calculado a cada requisição. Cada barbeiro tem uma disponibilidade semanal: marcar fora dela é erro 422, e marcar num horário já ocupado é 409. O atendimento passa por estados: agendado, em execução, concluído ou cancelado; ao concluir, o cliente ganha pontos. Os preços têm histórico com vigência, e o preço é copiado na hora do lançamento. A venda nasce aberta e pode ser paga, cancelada ou estornada. E, na fidelidade, cada regra vale para um serviço ou para um produto, e o saldo de pontos nunca fica negativo. São exatamente essas regras que viraram contratos JML."

*Transição:* "Para que essas regras pudessem ser provadas, o código foi organizado de um jeito específico."

### Seção 2 — Diagrama de classes (≈ 2 min 30) · André

**Slide 3 — Camadas (50 s).**
"O código tem quatro camadas, e a forma de verificar muda em cada uma. Em cima, o HTTP: rotas, JSON, autenticação; verificado por testes. Depois os serviços, que executam os casos de uso dentro de transações e declaram em contrato quando devolvem 404, 409 ou 422. Os repositórios têm contratos sobre um modelo abstrato, que vale tanto para a memória quanto para o MySQL. E embaixo, o domínio: regras puras, sem banco e sem rede. É ele que o provador prova inteiro. A regra que seguimos foi: toda decisão de negócio que um serviço toma é delegada a um método do domínio."

**Slide 4 — Modelo do domínio (50 s).**
"Este é o diagrama de classes do domínio, com os atributos principais. Cliente, barbeiro e caixa são papéis de uma pessoa: apontam para Person pelo id. O atendimento liga um cliente a um barbeiro e é composto de itens; a venda liga um cliente a um caixa e também tem itens. Cada movimentação de pontos tem exatamente uma origem: uma venda ou um atendimento. As setas tracejadas são referências por id, porque as entidades guardam ids, não objetos; o losango cheio é composição."

**Slide 5 — Núcleo verificado (50 s).**
"Aqui estão as classes que o provador verifica, cada uma com as invariantes de negócio tiradas direto do código. Três exemplos: o dinheiro é guardado em centavos e limitado ao que cabe na coluna do banco; o histórico de preços nunca tem duas entradas vigentes ao mesmo tempo; e o saldo de pontos nunca é negativo. Esses diagramas são gerados a partir do código por um script, então não ficam desatualizados."

*Transição (passa para o Fernando):* "Agora vamos ver como essas regras estão escritas no código."

### Seção 3 — Código fonte anotado (≈ 4 min) · Fernando

**Slide 6 — Onde cada regra está (30 s).**
"Esta tabela é o mapa: cada regra de negócio foi escrita uma vez, como contrato JML, na classe do domínio que a implementa. Vou mostrar cinco delas no código."

**Slide 7 — Máquina de estados (45 s).**
"Este é o `changeStatus` do atendimento. Ele tem dois comportamentos, e as pré-condições deles não se sobrepõem: ou a transição é válida, ou não é. Se é válida, só o status muda, e o método devolve se o atendimento rende pontos. Se não é, `assignable \nothing` garante que nada muda, e o erro vira 409. Como CONCLUIDO é um estado final, concluir duas vezes é impossível, e não existe ponto em dobro."

**Slide 8 — Histórico de preços (45 s).**
"Aqui o invariante usa um quantificador universal: para todo par de entradas do histórico, nunca as duas estão vigentes ao mesmo tempo. E a pós-condição de `changePrice` usa `\old` para dizer que a nova entrada vira a vigente e as antigas continuam onde estavam. Como o preço é copiado no lançamento, mudar o catálogo não altera atendimentos e vendas antigos."

**Slide 9 — Laço com invariante (45 s).**
"O total de uma venda é uma soma num laço. O `maintaining` é o invariante do laço: depois de `i` voltas, a soma é no máximo `i` vezes o maior valor de uma linha, então ela nunca estoura o `long`. O `decreases` mostra que o laço termina. O ESC não aceita somatório, e este laço anotado prova o limite sem precisar dele. O projeto tem 21 laços especificados assim."

**Slide 10 — Saldo de pontos (45 s).**
"Este é o trecho que vamos usar na demo. O invariante diz que o saldo nunca é negativo. O resgate desconta exatamente o custo, `\old(balance) - cost`; e, se o saldo não basta, não muda nada e lança o erro 'Saldo de pontos insuficiente'. Guardem a linha em destaque: é ela que vamos apagar ao vivo."

**Slide 11 — Contrato de repositório (30 s).**
"Por último, um repositório. A interface não tem campos, então o contrato fala de atributos de modelo: `count`, quantas linhas existem, e `contents`. O `save` promete gerar um id novo e aumentar a contagem em um. Cada implementação liga o modelo ao seu estado real com `represents`, e assim a mesma especificação vale para a versão em memória e para o MySQL."

*Transição:* "Escrever o contrato é metade do trabalho. A outra metade é checar."

### Seção 4 — Estratégia e execução da verificação (≈ 5 min) · Fernando narra; demo ao vivo

**Slide 12 — Três formas de checar (45 s).**
"Cada contrato é checado de três formas. O ESC é a prova estática: o OpenJML, com o provador Z3, mostra que o método cumpre o contrato para todas as entradas possíveis, sem executar nada. O RAC compila os contratos como checagens que rodam junto com o programa e acusam uma violação na hora. E os testes dão exemplos concretos de cada regra e de cada erro. Além disso, o `--check` confere a sintaxe e os tipos dos contratos em todo o código."

**Slide 13 — O que não é provado (40 s).**
"Faz parte da estratégia ser claro sobre o que não é provado. O OpenJML não traz especificação das classes de data do Java, então guardamos datas e horas também como números e deixamos a fronteira com datas fora da prova. Somatórios são provados com laços anotados. Os serviços usam transações com expressões lambda, que o provador não acompanha; por isso toda decisão fica no domínio. São 27 métodos fora da prova, cada um com o motivo registrado, e nenhum `assume`, que é a forma de mandar o provador aceitar algo sem provar."

**Slide 14 — Ao vivo (15 s) → terminal.**
"Agora vamos rodar a verificação ao vivo." *(Ir para o terminal e seguir o bloco A2.)*

Durante a demo:
- **Passo 1 (contrato):** "Este é o contrato que acabamos de ver: o invariante do saldo e os casos do resgate. No código há também um terceiro caso, custo menor ou igual a zero, que o slide simplificou."
- **Passo 2 (`verify-check`):** "Primeiro, o OpenJML confere que todos os contratos estão bem escritos, em todos os arquivos do projeto. Zero erros, zero avisos."
- **Passo 3 (`verify-esc`):** "Agora a prova. Enquanto roda: o Z3 está provando cada método do domínio para todas as entradas possíveis." *(Ao terminar:)* "235 métodos provados, nenhum inválido."
- **Passo 4 (`demo-mutation`):** "Agora vamos apagar a checagem de saldo insuficiente, aquela linha em destaque, numa cópia do código, e rodar a prova de novo." *(Ao terminar:)* "O provador acusou duas falhas, sem executar nada e sem precisar de teste."
- **Passo 5 (`verify-rac`):** "Agora os contratos durante a execução, inclusive no pool de conexões com 12 threads. Nenhuma violação."
- **Passo 6 (testes):** "E os testes, que cobrem também o que o provador não alcança."

**Slide 15 — A mutação (40 s).** *(Voltar aos slides.)*
"Explicando as duas falhas. `InvariantExit`: sem a checagem, o saldo pode sair negativo, e o invariante quebra. `Assignable`: o caso de erro promete não mudar nada, mas agora o código muda o saldo. O provador encontrou o erro só a partir do contrato."

*(Se houver tempo e quiserem mostrar o sistema rodando: blocos A3 ou A4, 1 a 2 minutos.)*

### Seção 5 — Resultados (≈ 1 min 30) · André

**Slide 16 — O que a verificação entrega (40 s).**
"Resumindo: 235 métodos do domínio provados, nenhum inválido e nenhum `assume`. 495 testes, com 96,3% das linhas cobertas. 73 rotas, funcionando em memória e sobre MySQL, e nenhum erro na checagem dos contratos. Todos esses números saem dos scripts do repositório."

**Slide 17 — Quantitativos (30 s).**
"Estes são os números da planilha que entregamos no SIGAA, também gerados por script a partir do código: 136 classes e 431 métodos com contrato, 86 invariantes, mais de 900 pré e pós-condições e 21 laços especificados."

**Slide 18 — Obrigado.**
"Obrigado. Ficamos à disposição para perguntas."

---

## Parte C — Perguntas prováveis

| Pergunta | Resposta curta |
|---|---|
| Por que o ESC não roda nos serviços? | As operações acontecem dentro de transações escritas com lambdas, que o provador não acompanha. Por isso toda decisão de negócio fica no domínio, que é provado; nos serviços, o `--check` confere os contratos e os testes os exercitam. |
| O que é `skipesc`? Não é trapaça? | Desliga o ESC num método específico. São 27, todos na fronteira com `java.time` ou em cópias de coleções, sem regra de negócio, e cada um tem o motivo registrado em `docs/verification/RESULTS.md`. A regra que eles usam é provada em outro método (por exemplo, `coversRange`). |
| E `assume`? | Nenhum. Um `assume` faria o provador aceitar algo sem provar; usamos só como andaime e removemos todos. |
| As especificações de `java.time` são confiáveis? | São nossas (`specs/java/time/`) e declaram só a pureza de métodos como `isBefore` e `toSecondOfDay` e alguns limites de valores; por isso são confiadas, não provadas. Para não depender delas, os invariantes guardam datas e horas também como números. |
| A mutação não é combinada? | O script só apaga uma linha numa cópia e roda o mesmo ESC. Qualquer outra mudança que quebre o contrato também é pega; se quiserem, dá para apagar outra checagem no editor e rodar `scripts/verify-esc.sh`. |
| Por que guardar dinheiro em centavos? | Para não ter arredondamento de `double` e para o ESC provar a ausência de overflow com limites inteiros (a coluna `DECIMAL(10,2)` do MySQL). |
| Qual a diferença entre ESC e RAC? | O ESC prova sem executar, para todas as entradas; o RAC checa os contratos enquanto o programa roda, só nos casos executados. Usamos o ESC no domínio e o RAC onde o ESC não alcança, como o pool de conexões com várias threads. |
| *(se mencionarem a versão Python)* Como sabem que a versão Java faz o mesmo? | Um script manda as mesmas 159 requisições às duas APIs a partir do mesmo seed e compara as respostas; toda diferença está documentada em `docs/DIVERGENCES.md` e foi decidida pelo grupo. |

## Entrega no SIGAA (arquivo compactado)

O zip deve ter até **10 MB**, com três itens soltos na raiz:

```
07-slides.pdf
planilha-quantitativos.xlsx
sig-babershop-java/      (o projeto, sem .git, target e dist)
```

O `scripts/package.sh --test` gera o zip do projeto já sem `.git`, `target`, `dist` e logs, e o testa numa pasta limpa. Compactar a pasta pelo Finder leva o `.git` e os arquivos `__MACOSX`/`.DS_Store`, e passa de 10 MB.
