# Validação dos fluxos do frontend original (E9-3, issue #52)

Os testes Cypress do frontend original mockam a API, então não dizem nada sobre a API Java. Aqui o **frontend original, sem nenhuma alteração**, roda contra a API Java, e os fluxos de uso são conferidos por um roteiro automatizado com Playwright (`verification/frontend/flows.js`), que clica nas telas como uma pessoa faria e guarda uma captura de cada fluxo.

## Resultado

Executado em 06/12/2026, no Linux, com a API Java em memória (seed de `db/seed.sql`, `REPOSITORY=memory`) e o frontend original (Next.js 16) em modo de desenvolvimento.

| # | Fluxo | O que é conferido | Resultado | Evidência |
|---|---|---|---|---|
| 0 | Todas as telas | As 23 telas da equipe abrem para admin e funcionário sem mensagem "Resposta inválida" (o frontend valida cada resposta da API com `zod`) e sem chamada à API com erro | ✅ | — |
| 1 | Login nos 3 papéis | Login de admin, funcionário e cliente mostra o nome do usuário (`/auth/me`); senha errada mostra "Email ou senha invalidos" (o único 401 do roteiro, esperado) | ✅ | [fluxo-1](img/fluxo-1.jpg) |
| 2 | Agendamento público | Sem login, escolhe serviço, barbeiro e horário livre; "Confirmar" pede login; depois do login, confirma e mostra "Agendamento confirmado" | ✅ | [fluxo-2](img/fluxo-2.jpg) |
| 3 | CRUD de serviço | Cria "Sobrancelha" e edita o preço do "Corte simples"; a lista mostra os dois | ✅ | [fluxo-3](img/fluxo-3.jpg) |
| 4 | CRUD de produto | Admin cria um produto com preço de custo; a lista mostra o produto | ✅ | [fluxo-4](img/fluxo-4.jpg) |
| 5 | Venda | Cria venda com cliente, caixa, Pix e 2 pomadas; o detalhe mostra o total do backend (R$ 70,00); "Concluir" leva a "Concluída" (paga, com pontos) | ✅ | [fluxo-5](img/fluxo-5.jpg) |
| 6 | Atendimento | Cria pelo painel, com barbeiro, horário livre e serviço; "Iniciar" e "Concluir" mudam o status | ✅ | [fluxo-6](img/fluxo-6.jpg) |
| 7 | Pontos | O extrato do cliente abre com "Venda #2" (o formato da decisão N2 = c; no original essa tela falhava) | ✅ | [fluxo-7](img/fluxo-7.jpg) |
| 8 | Fidelidade | Cria regra para o serviço "Hidratacao"; a lista mostra a regra | ✅ | [fluxo-8](img/fluxo-8.jpg) |

**Observação:** um cliente logado que abre uma tela da equipe (`/clientes`, `/vendas`...) é levado para a página inicial. Isso é o `middleware.ts` do frontend, não a API; a API responde 403 nessas rotas (testado em `RouteChecklistTest`).

## Falta para fechar a issue

O critério de aceite pede os fluxos contra a API **no docker-compose** (issue #48, depende da #47). Quando ela entrar, basta repetir o roteiro abaixo com `docker compose down -v && docker compose up` no lugar dos dois primeiros passos, e atualizar a tabela.

## Como repetir

Pré-requisitos: JDK 21, Maven, Node 20+ e uma cópia do frontend original (`sig-barbershop/frontend`).

1. API Java, recém-iniciada (os fluxos gravam dados e contam com os ids criados depois do seed):
   ```bash
   mvn -q compile && JWT_SECRET=dev-secret-troque-em-producao-32-bytes+ API_PORT=8000 FRONTEND_URL=http://localhost:3000 java -cp target/classes br.ufrn.sigbarbershop.app.Main
   ```
2. Frontend original, em outro terminal, na pasta dele:
   ```bash
   pnpm install && NEXT_PUBLIC_API_URL=http://localhost:8000 pnpm dev
   ```
   O `JWT_SECRET` padrão do frontend é o mesmo do passo 1; ele confere o token no `middleware.ts`.
3. Roteiro, em um terceiro terminal, na raiz deste repositório:
   ```bash
   cd verification/frontend && npm install && npx playwright install chromium && npm run flows
   ```
   Termina com uma linha `PASS`/`FAIL` por fluxo e código de saída `0` se todos passarem. As capturas vão para `docs/frontend/img/` (em PNG; as deste documento foram convertidas para JPG).
