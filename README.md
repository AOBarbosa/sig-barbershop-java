# sig-barbershop-java

Backend do **sig-barbershop** (sistema de gestão de barbearia) reescrito em **Java 17 puro** — sem Spring ou qualquer framework — com regras de negócio especificadas em **JML** e verificadas com **OpenJML** (ESC estático e RAC em runtime).

Projeto da disciplina *Lógica Aplicada à Engenharia de Software* (UFRN). Versão original (Python/FastAPI + MySQL) desenvolvida na disciplina de Banco de Dados; o frontend Next.js original continua consumindo a mesma API REST.

> **Status:** concluído. As 73 rotas da API original estão implementadas, em memória e sobre MySQL, e o frontend original roda sem alterações. O pacote `domain` inteiro é provado pelo ESC do OpenJML. As diferenças em relação à API Python estão todas documentadas em [`docs/DIVERGENCES.md`](docs/DIVERGENCES.md).

## Resultados
| O quê | Resultado | Detalhes |
|---|---|---|
| Verificação estática (ESC) do pacote `domain` | **235 métodos provados, 0 inválidos**, 27 `skipesc` justificados, nenhum `assume` | [`docs/verification/RESULTS.md`](docs/verification/RESULTS.md) |
| `openjml --check` em todo o código de produção | **0 erros, 0 avisos** (158 arquivos) | `scripts/verify-check.sh` |
| Verificação em execução (RAC) | **sem violações** (`Money`; pool de conexões com 12 threads) | `scripts/verify-rac.sh` |
| Testes JUnit | **495 testes**, todos verdes (os da suíte JDBC exigem MySQL) | `mvn test` |
| Cobertura (JaCoCo) | **96,3% das linhas, 86,2% dos ramos, 97,9% dos métodos** | [`docs/verification/COBERTURA.md`](docs/verification/COBERTURA.md) |
| Comparação lado a lado com a API Python | **159 passos** (as 73 rotas): 118 iguais, 41 divergências documentadas, **0 não documentadas** | [`docs/verification/PARIDADE.md`](docs/verification/PARIDADE.md) |
| Frontend original contra a API Java (Playwright) | as 23 telas da equipe abrem; login nos 3 papéis, agendamento público, serviços, produtos, venda, atendimento, pontos e fidelidade | [`docs/frontend/VALIDACAO.md`](docs/frontend/VALIDACAO.md) |

Métricas de código e de JML (tipos, LOC, linhas de especificação, contratos): [`docs/entrega/05-metricas.md`](docs/entrega/05-metricas.md).

## Stack
| Função | Escolha |
|---|---|
| Linguagem | Java 17 (compilado com `--release 17`) |
| Build | Maven |
| HTTP | `com.sun.net.httpserver.HttpServer` + `ExecutorService` |
| Banco | MySQL 8 via JDBC puro (MySQL Connector/J) + pool próprio |
| JSON / JWT / senha | implementação própria (`javax.crypto`: HMAC-SHA256 e PBKDF2) |
| Testes | JUnit 5 + JaCoCo |
| Especificação/verificação | JML + OpenJML |

Dependências permitidas: **somente** MySQL Connector/J e JUnit 5 (mais plugins de build).

## Estrutura
```
src/main/java/br/ufrn/sigbarbershop/
├── domain/              regras de negócio puras (alvo principal do ESC)
├── repository/          interfaces com contratos JML
│   ├── memory/          implementação em memória
│   └── jdbc/            implementação MySQL + pool de conexões
├── service/             casos de uso, transações, exceções de domínio
├── http/                servidor, roteador, handlers, DTOs, JWT, CORS
│   └── json/            parser/serializador JSON próprio
└── app/                 configuração e injeção de dependência (AppFactory, Main)
db/                      schema.sql e seed.sql (copiados do projeto original)
scripts/                 scripts de verificação/empacotamento
specs/                   especificações JML do projeto para classes do JDK (java.time)
verification/            lista de classes verificadas pelo ESC
docs/                    documentação (em português)
```

## Pré-requisitos
- JDK 17 ou superior (o build usa `--release 17`).
- Maven 3.9+.
- OpenJML **21.0.29** (validado), só para a verificação. Roda em macOS e Linux; no Windows, somente via WSL. Veja a seção abaixo.
- **macOS com Homebrew:** se o `java` padrão for um JDK 25 ou mais novo, o JaCoCo do projeto não instrumenta as classes e o `mvn` despeja milhares de linhas de erro (os testes passam). Use o JDK 21: `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`.

## Comandos
```bash
mvn -q compile        # compila
mvn -q test           # testes unitários
mvn verify            # testes + relatório de cobertura (target/site/jacoco)
python3 scripts/coverage-report.py       # resume a cobertura em docs/verification/COBERTURA.md
scripts/verify-all.sh      # verificação JML completa (requer OPENJML_HOME; ver abaixo)
python3 scripts/class-diagram.py --png   # regenera os diagramas de classes em docs/entrega/
```

## Executar a API (em memória)
Sem banco: os dados de exemplo de `db/seed.sql` são carregados na memória ao subir (`REPOSITORY=memory`, o padrão).
```bash
mvn -q compile
JWT_SECRET=dev-secret-troque-em-producao-32-bytes+ API_PORT=8000 java -cp target/classes br.ufrn.sigbarbershop.app.Main
curl http://localhost:8000/health          # {"status":"ok"}
```
Logins do seed: `roberto@email.com` / `admin123` (admin), `marcos@email.com` / `func123` (funcionário) e `carlos@email.com` / `cliente123` (cliente).

| Variável | Padrão | Uso |
|---|---|---|
| `JWT_SECRET` | — (**obrigatória**) | segredo do JWT; o frontend precisa do mesmo valor |
| `API_PORT` | `8000` | porta HTTP |
| `REPOSITORY` | `memory` | `memory` ou `mysql` |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `localhost`, `3306`, `sig_barbershop`, `root`, vazio | conexão com `REPOSITORY=mysql` |
| `JWT_EXPIRE_MINUTES` | `60` | validade do token |
| `FRONTEND_URL` | `http://localhost:3000` | origem liberada no CORS |
| `APP_TIMEZONE` | fuso do sistema | relógio usado em datas "de hoje" |
| `PBKDF2_ITERATIONS` | `600000` | custo do hash das senhas novas |

## Banco MySQL
- `db/schema.sql` e `db/seed.sql` sobem num MySQL 8 limpo (≥ 8.0.16, que aplica `CHECK`).
- Diferenças em relação ao schema original: `CHECK` do XOR serviço/produto em `FIDELIDADE` (D2) e origem dos pontos em `HISTORICO_PONTOS` como venda **ou** atendimento (D1), com `CHECK` de origem única e `pontos > 0`.
- As senhas do seed estão em PBKDF2 (`app.SeedPasswordTool`); as credenciais de teste continuam `roberto@email.com` / `admin123`, `marcos@email.com` / `func123` e `carlos@email.com` / `cliente123`.
- **Volumes antigos:** um volume MySQL criado com o schema/seed do projeto Python (hashes bcrypt) não faz login nem tem as colunas novas. Recrie-o:
  ```bash
  docker compose down -v
  ```
- **API sobre o MySQL (sem Docker):** com o banco criado por `db/schema.sql` + `db/seed.sql`, rode a API com `REPOSITORY=mysql` e as variáveis `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD`:
  ```bash
  mvn -q package -DskipTests dependency:copy-dependencies -DincludeScope=runtime
  REPOSITORY=mysql DB_USER=barbershop DB_PASSWORD=barbershop JWT_SECRET=dev-secret-troque-em-producao-32-bytes+ java -cp "target/sig-barbershop-java-0.1.0-SNAPSHOT.jar:target/dependency/*" br.ufrn.sigbarbershop.app.Main
  ```
- **Testes contra o MySQL (#47):** a suíte de contrato dos repositórios e o `JdbcTransactionRunnerTest` também rodam sobre os repositórios JDBC quando `MYSQL_TEST_URL` aponta para um banco **vazio**, criado só com o `db/schema.sql` (as tabelas são esvaziadas antes de cada teste). Sem a variável, esses testes são pulados.
  ```bash
  MYSQL_TEST_URL="jdbc:mysql://127.0.0.1:3306/sig_test?user=sig&password=sig&allowPublicKeyRetrieval=true&useSSL=false" mvn test
  ```

## Docker (API + MySQL + frontend original)
`docker-compose.yml` sobe três serviços: MySQL 8 (criado com `db/schema.sql` + `db/seed.sql`), a API Java (`Dockerfile`, Maven → JRE 17, `REPOSITORY=mysql`) e o **frontend original, sem alterações**.

1. Clone o projeto original ao lado deste repositório (o compose procura o frontend em `../sig-barbershop/frontend`; para outro lugar, defina `FRONTEND_DIR`):
   ```bash
   git clone https://github.com/AOBarbosa/sig-barbershop.git ../sig-barbershop
   ```
2. Opcional: `cp .env.example .env` para mudar portas, senhas ou o segredo. Sem `.env`, valem os padrões de desenvolvimento do compose.
3. Suba tudo:
   ```bash
   docker compose up --build
   ```
   Frontend em http://localhost:3000 e API em http://localhost:8000, com os logins do seed (`roberto@email.com` / `admin123`, `marcos@email.com` / `func123`, `carlos@email.com` / `cliente123`).

- **Mesmo `JWT_SECRET` na API e no frontend:** o `middleware.ts` do frontend confere o token da sessão; o compose original não passava o segredo ao frontend, e os logins eram rejeitados.
- **Imagem do frontend:** o `Dockerfile` original copia `.next/standalone`, que o `next.config` dele não gera; por isso o compose monta a imagem com `next build` + `next start`, sem tocar no código do frontend.
- **Voltar ao seed** (ou depois de mudar o schema): `docker compose down -v`.

## Verificação com OpenJML
1. Baixe o zip do seu sistema na página de releases do OpenJML no GitHub (`openjml-ubuntu-24.04-21.0.29.zip` para Linux/WSL `amd64`). Ele traz o próprio JDK e o provador Z3.
2. Instale:
   ```bash
   unzip openjml-ubuntu-24.04-21.0.29.zip -d ~/openjml
   export OPENJML_HOME=~/openjml
   ```
3. Na raiz do repositório, a verificação completa (cerca de 1 minuto):
   ```bash
   scripts/verify-all.sh
   ```
   Ela roda, em sequência:
   - `scripts/verify-check.sh`: `openjml --check` em **todo** o código (tipagem dos contratos JML);
   - `scripts/verify-esc.sh`: ESC (verificação estática) no conjunto alvo de `verification/targets.txt` (o domínio);
   - `scripts/verify-rac.sh`: RAC (contratos checados em execução) com os drivers de `verification/rac/`.

   Cada script grava o log completo em `docs/verification/logs/` e termina com código `0` (ok), `1` (falha) ou `2` (OpenJML não configurado). O resultado por classe fica em [`docs/verification/RESULTS.md`](docs/verification/RESULTS.md).

Restrições encontradas e o que não é provado: [`docs/jml-notes.md`](docs/jml-notes.md).

## Comparação com a API Python original
`scripts/compare-apis.py` manda a mesma sequência de requisições (159 passos, cobrindo as 73 rotas) à API Python original e à API Java, a partir do mesmo seed, e compara status e JSON, inclusive a ordem das chaves. Cada diferença precisa corresponder a um item de [`docs/DIVERGENCES.md`](docs/DIVERGENCES.md); senão, o script falha.
```bash
python3 scripts/compare-apis.py --python http://localhost:8001 --java http://localhost:8002
```
O docstring do script explica como subir as duas APIs (a Python com o `schema.sql` e o `seed.sql` originais). O roteiro altera dados, então recarregue o seed antes de cada execução. Resultado: [`docs/verification/PARIDADE.md`](docs/verification/PARIDADE.md).

## Pacote de entrega
O material da disciplina fica em [`docs/entrega/`](docs/entrega/). Para gerar as métricas e o zip, na raiz do repositório:
```bash
scripts/verify-all.sh          # deixa um log do ESC atualizado
scripts/metrics.sh             # gera docs/entrega/05-metricas.md (só precisa do JDK)
scripts/package.sh --test      # gera dist/sig-barbershop-java-AAAAMMDD.zip e o testa
```
- **`metrics.sh`:** conta classes, interfaces, métodos, LOC, anotações JML por palavra-chave, métodos com contrato e métodos provados (do log mais recente do ESC). Com `--esc`, roda o ESC antes.
- **`package.sh`:** monta o zip com os arquivos do Git que não estão no `.gitignore`, sem `target/`, `.git`, `dist/` e logs. Com `--test`, extrai o zip numa pasta vazia e roda `mvn clean test` e `scripts/verify-all.sh` lá (o segundo só com `OPENJML_HOME` definido).

## Documentação
- [`PLAN.md`](PLAN.md) — planejamento e issues.
- [`docs/MIGRATION_PLAN.md`](docs/MIGRATION_PLAN.md) — análise do sistema original, inventário de endpoints, decisões.
- [`docs/DIVERGENCES.md`](docs/DIVERGENCES.md) — tudo em que a API Java difere da original, de propósito (correções, forma, infraestrutura).
- [`docs/verification/RESULTS.md`](docs/verification/RESULTS.md), [`COBERTURA.md`](docs/verification/COBERTURA.md) e [`PARIDADE.md`](docs/verification/PARIDADE.md) — resultados da verificação JML, da cobertura e da comparação com a API Python.
- [`docs/jml-guidelines.md`](docs/jml-guidelines.md) — diretrizes de especificação JML do projeto.
- [`docs/jml-notes.md`](docs/jml-notes.md) — versão do OpenJML, comandos, restrições encontradas e o que não é provado.
- [`docs/frontend/VALIDACAO.md`](docs/frontend/VALIDACAO.md) — fluxos do frontend original validados contra a API Java (roteiro Playwright e capturas).
- [`docs/entrega/`](docs/entrega/) — pacote de entrega: descrição do problema, diagramas, trechos anotados, estratégia de verificação e roteiro da demo, métricas, planilha de quantitativos, roteiro da apresentação e os slides (`07-slides.pdf`).

## Equipe
André de Oliveira Barbosa e Fernando Simonetti Meira Pires de Araújo.
