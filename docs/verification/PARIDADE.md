# Comparação lado a lado: API Python × API Java

Gerado por `scripts/compare-apis.py` (issue #51). As duas APIs partem do mesmo seed e recebem a mesma sequência de requisições; compara-se o status HTTP e o corpo JSON, inclusive a ordem das chaves. Normalizações: campos com o instante atual (`data_movimentacao`) só quanto à presença; erros 422 só pelos pares (`type`, `loc`) — o texto das mensagens de validação é aproximado (F2 do [`DIVERGENCES.md`](../DIVERGENCES.md)); erros 500 só pelo status (F3).

- Passos: **159** (as 73 rotas do inventário, várias com mais de um papel ou caso de erro, mais a rota aditiva de resgate)
- Iguais: **118**
- Divergências documentadas: **41**
- Diferenças não documentadas: **0**

| # | Rota | Papel | Requisição | Python | Java | Resultado |
|---:|---|---|---|---:|---:|---|
| 1 | #1 | anônimo | `GET /health` | 200 | 200 | igual |
| 2 | #5 | admin | `GET /auth/me` | 200 | 200 | igual |
| 3 | #5 | func | `GET /auth/me` | 200 | 200 | igual |
| 4 | #5 | cli | `GET /auth/me` | 200 | 200 | igual |
| 5 | #5 | anônimo | `GET /auth/me` | 401 | 401 | igual |
| 6 | #2 | anônimo | `POST /auth/login` | 401 | 401 | igual |
| 7 | #2 | anônimo | `POST /auth/login` | 422 | 422 | igual |
| 8 | #6 | anônimo | `GET /pessoas` | 200 | 200 | divergência documentada (P1) |
| 9 | #6 | cli | `GET /pessoas` | 200 | 200 | divergência documentada (P1) |
| 10 | #6 | func | `GET /pessoas` | 200 | 200 | igual |
| 11 | #7 | anônimo | `GET /pessoas/1` | 200 | 404 | divergência documentada (P1) |
| 12 | #7 | anônimo | `GET /pessoas/7` | 200 | 200 | divergência documentada (P1) |
| 13 | #7 | func | `GET /pessoas/1` | 200 | 200 | igual |
| 14 | #7 | func | `GET /pessoas/99` | 404 | 404 | igual |
| 15 | #7 | func | `GET /pessoas/abc` | 422 | 422 | divergência documentada (F2) |
| 16 | #8 | anônimo | `GET /pessoas/1/telefones` | 200 | 401 | divergência documentada (P1) |
| 17 | #8 | func | `GET /pessoas/1/telefones` | 200 | 200 | igual |
| 18 | #12 | func | `GET /telefones/1/84991110001` | 200 | 200 | igual |
| 19 | #12 | func | `GET /telefones/1/000` | 404 | 404 | igual |
| 20 | #16 | func | `GET /clientes` | 200 | 200 | igual |
| 21 | #16 | cli | `GET /clientes` | 403 | 403 | igual |
| 22 | #17 | func | `GET /clientes/1` | 200 | 200 | igual |
| 23 | #17 | func | `GET /clientes/99` | 404 | 404 | igual |
| 24 | #21 | cli | `GET /clientes/1/pontos` | 200 | 200 | igual |
| 25 | #21 | cli | `GET /clientes/2/pontos` | 403 | 403 | igual |
| 26 | #21 | func | `GET /clientes/2/pontos` | 200 | 200 | igual |
| 27 | #22 | func | `GET /clientes/2/pontos/historico` | 200 | 200 | divergência documentada (N2) |
| 28 | #23 | admin | `GET /caixas` | 200 | 200 | igual |
| 29 | #23 | func | `GET /caixas` | 403 | 200 | divergência documentada (N1) |
| 30 | #24 | admin | `GET /caixas/5` | 200 | 200 | igual |
| 31 | #24 | admin | `GET /caixas/1` | 404 | 404 | igual |
| 32 | #27 | anônimo | `GET /barbeiros` | 200 | 200 | igual |
| 33 | #27 | admin | `GET /barbeiros` | 200 | 200 | igual |
| 34 | #28 | anônimo | `GET /barbeiros/7` | 200 | 200 | igual |
| 35 | #28 | admin | `GET /barbeiros/7` | 200 | 200 | igual |
| 36 | #28 | anônimo | `GET /barbeiros/99` | 404 | 404 | igual |
| 37 | #29 | anônimo | `GET /barbeiros/6/disponibilidades` | 200 | 200 | igual |
| 38 | #29 | anônimo | `GET /barbeiros/99/disponibilidades` | 404 | 404 | igual |
| 39 | #30 | anônimo | `GET /barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59` | 200 | 200 | divergência documentada (P3) |
| 40 | #30 | anônimo | `GET /barbeiros/7/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59` | 200 | 200 | divergência documentada (P3) |
| 41 | #30 | anônimo | `GET /barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00` | 422 | 422 | igual |
| 42 | #36 | anônimo | `GET /disponibilidades/1` | 200 | 200 | igual |
| 43 | #36 | anônimo | `GET /disponibilidades/99` | 404 | 404 | igual |
| 44 | #40 | anônimo | `GET /servicos` | 200 | 200 | igual |
| 45 | #41 | anônimo | `GET /servicos/4` | 200 | 200 | igual |
| 46 | #41 | anônimo | `GET /servicos/99` | 404 | 404 | igual |
| 47 | #42 | anônimo | `GET /servicos/1/historico` | 200 | 200 | igual |
| 48 | #46 | anônimo | `GET /produtos` | 200 | 200 | igual |
| 49 | #46 | admin | `GET /produtos` | 200 | 200 | igual |
| 50 | #47 | anônimo | `GET /produtos/1` | 200 | 200 | igual |
| 51 | #48 | anônimo | `GET /produtos/1/historico` | 200 | 200 | igual |
| 52 | #48 | admin | `GET /produtos/1/historico` | 200 | 200 | igual |
| 53 | #52 | cli | `GET /atendimentos` | 200 | 200 | igual |
| 54 | #52 | func | `GET /atendimentos` | 200 | 200 | igual |
| 55 | #52 | anônimo | `GET /atendimentos` | 401 | 401 | igual |
| 56 | #53 | cli | `GET /atendimentos/1` | 200 | 200 | igual |
| 57 | #53 | cli | `GET /atendimentos/2` | 403 | 403 | igual |
| 58 | #53 | func | `GET /atendimentos/99` | 404 | 404 | igual |
| 59 | #54 | func | `GET /atendimentos/2/servicos` | 200 | 200 | igual |
| 60 | #61 | func | `GET /vendas` | 200 | 200 | igual |
| 61 | #61 | cli | `GET /vendas` | 403 | 403 | igual |
| 62 | #62 | func | `GET /vendas/2` | 200 | 200 | igual |
| 63 | #66 | func | `GET /vendas/2/produtos` | 200 | 200 | igual |
| 64 | #69 | func | `GET /fidelidades` | 200 | 200 | igual |
| 65 | #70 | func | `GET /fidelidades/5` | 200 | 200 | igual |
| 66 | #70 | func | `GET /fidelidades/99` | 404 | 404 | igual |
| 67 | #9 | anônimo | `POST /pessoas` | 201 | 401 | divergência documentada (P1) |
| 68 | #9 | func | `POST /pessoas` | 422 | 422 | igual |
| 69 | #9 | func | `POST /pessoas` | 201 | 201 | igual |
| 70 | #9 | func | `POST /pessoas` | 409 | 409 | igual |
| 71 | #9 | func | `POST /pessoas` | 201 | 403 | divergência documentada (P1) |
| 72 | #10 | func | `PUT /pessoas/{p1}` | 200 | 200 | igual |
| 73 | #10 | func | `PUT /pessoas/{p1}` | 409 | 409 | igual |
| 74 | #13 | func | `POST /telefones` | 201 | 201 | igual |
| 75 | #13 | func | `POST /telefones` | 500 | 409 | divergência documentada (N9) |
| 76 | #13 | func | `POST /telefones` | 404 | 404 | igual |
| 77 | #14 | func | `PUT /telefones/{p1}/84990000001` | 200 | 200 | igual |
| 78 | #14 | func | `PUT /telefones/{p1}/000` | 404 | 404 | igual |
| 79 | #15 | func | `DELETE /telefones/{p1}/84990000002` | 204 | 204 | igual |
| 80 | #18 | func | `POST /clientes` | 201 | 201 | igual |
| 81 | #18 | func | `POST /clientes` | 409 | 409 | igual |
| 82 | #11 | func | `DELETE /pessoas/{p1}` | 409 | 409 | igual |
| 83 | #20 | func | `DELETE /clientes/{p1}` | 204 | 204 | igual |
| 84 | #20 | func | `DELETE /clientes/1` | 409 | 409 | igual |
| 85 | #19 | func | `POST /clientes/completo` | 201 | 201 | divergência documentada (N4) |
| 86 | #3 | anônimo | `POST /auth/registrar-cliente` | 201 | 201 | igual |
| 87 | #3 | anônimo | `POST /auth/registrar-cliente` | 409 | 409 | igual |
| 88 | #3 | anônimo | `POST /auth/registrar-cliente` | 422 | 422 | igual |
| 89 | #25 | func | `POST /caixas` | 403 | 403 | igual |
| 90 | #25 | admin | `POST /caixas` | 201 | 201 | igual |
| 91 | #25 | admin | `POST /caixas` | 409 | 409 | igual |
| 92 | #26 | admin | `DELETE /caixas/{p1}` | 204 | 204 | igual |
| 93 | #26 | admin | `DELETE /caixas/5` | 409 | 409 | igual |
| 94 | #11 | func | `DELETE /pessoas/{p1}` | 204 | 204 | igual |
| 95 | #11 | func | `DELETE /pessoas/{p1}` | 404 | 404 | igual |
| 96 | #32 | admin | `POST /barbeiros/completo` | 201 | 201 | igual |
| 97 | #31 | admin | `POST /barbeiros` | 409 | 409 | igual |
| 98 | #31 | func | `POST /barbeiros` | 403 | 403 | igual |
| 99 | #34 | admin | `PUT /barbeiros/{b1}` | 200 | 200 | igual |
| 100 | #33 | admin | `PUT /barbeiros/{b1}/completo` | 200 | 200 | igual |
| 101 | #37 | func | `POST /disponibilidades` | 201 | 201 | divergência documentada (N8) |
| 102 | #37 | func | `POST /disponibilidades` | 409 | 409 | igual |
| 103 | #37 | func | `POST /disponibilidades` | 422 | 422 | igual |
| 104 | #38 | func | `PUT /disponibilidades/{d1}` | 500 | 200 | divergência documentada (N13) |
| 105 | #38 | func | `PUT /disponibilidades/{d1}` | 500 | 422 | divergência documentada (N13) |
| 106 | #39 | func | `DELETE /disponibilidades/{d1}` | 204 | 204 | igual |
| 107 | #35 | admin | `DELETE /barbeiros/{b1}` | 204 | 204 | igual |
| 108 | #35 | admin | `DELETE /barbeiros/6` | 409 | 409 | igual |
| 109 | #43 | func | `POST /servicos` | 201 | 201 | igual |
| 110 | #44 | func | `PUT /servicos/{s1}` | 200 | 200 | igual |
| 111 | #42 | anônimo | `GET /servicos/{s1}/historico` | 200 | 200 | divergência documentada (F1) |
| 112 | #45 | func | `DELETE /servicos/{s1}` | 500 | 204 | divergência documentada (N3) |
| 113 | #45 | func | `DELETE /servicos/1` | 500 | 409 | divergência documentada (N3) |
| 114 | #49 | func | `POST /produtos` | 201 | 201 | igual |
| 115 | #50 | func | `PUT /produtos/{pr1}` | 200 | 200 | igual |
| 116 | #51 | func | `DELETE /produtos/{pr1}` | 500 | 204 | divergência documentada (N3) |
| 117 | #71 | func | `POST /fidelidades` | 201 | 201 | igual |
| 118 | #71 | func | `POST /fidelidades` | 422 | 422 | igual |
| 119 | #72 | func | `PUT /fidelidades/{f1}` | 200 | 200 | igual |
| 120 | #71 | func | `POST /fidelidades` | 201 | 409 | divergência documentada (N7) |
| 121 | #71 | func | `POST /fidelidades` | 500 | 404 | divergência documentada (N9) |
| 122 | #63 | func | `POST /vendas` | 201 | 201 | igual |
| 123 | #67 | func | `POST /vendas/{v1}/produtos` | 201 | 201 | igual |
| 124 | #67 | func | `POST /vendas/{v1}/produtos` | 409 | 409 | igual |
| 125 | #67 | func | `POST /vendas/{v1}/produtos` | 201 | 201 | igual |
| 126 | #68 | func | `DELETE /vendas/{v1}/produtos/1` | 204 | 204 | igual |
| 127 | #66 | func | `GET /vendas/{v1}/produtos` | 200 | 200 | igual |
| 128 | #62 | func | `GET /vendas/{v1}` | 200 | 200 | divergência documentada (N5) |
| 129 | #64 | func | `PATCH /vendas/{v1}/status` | 200 | 200 | divergência documentada (N5) |
| 130 | #21 | func | `GET /clientes/3/pontos` | 200 | 200 | igual |
| 131 | #64 | func | `PATCH /vendas/{v1}/status` | 200 | 409 | divergência documentada (P2) |
| 132 | #64 | func | `PATCH /vendas/{v1}/status` | 200 | 200 | divergência documentada (N5) |
| 133 | #21 | func | `GET /clientes/3/pontos` | 200 | 200 | divergência documentada (D3) |
| 134 | D3 | func | `POST /clientes/3/pontos/resgates` | 404 | 422 | divergência documentada (D3) |
| 135 | #67 | func | `POST /vendas/{v1}/produtos` | 201 | 409 | divergência documentada (N6) |
| 136 | #65 | func | `DELETE /vendas/{v1}` | 500 | 409 | divergência documentada (N3) |
| 137 | #73 | func | `DELETE /fidelidades/{f1}` | 500 | 409 | divergência documentada (N3) |
| 138 | #57 | cli | `POST /atendimentos` | 201 | 201 | igual |
| 139 | #57 | cli | `POST /atendimentos` | 403 | 403 | igual |
| 140 | #57 | cli | `POST /atendimentos` | 409 | 409 | igual |
| 141 | #57 | cli | `POST /atendimentos` | 422 | 422 | igual |
| 142 | #57 | cli | `POST /atendimentos` | 201 | 422 | divergência documentada (D4) |
| 143 | #57 | cli | `POST /atendimentos` | 201 | 422 | divergência documentada (P2) |
| 144 | #57 | cli | `POST /atendimentos` | 422 | 422 | igual |
| 145 | #55 | cli | `POST /atendimentos/{a1}/servicos` | 201 | 201 | igual |
| 146 | #55 | cli | `POST /atendimentos/{a1}/servicos` | 409 | 409 | igual |
| 147 | #54 | cli | `GET /atendimentos/{a1}/servicos` | 200 | 200 | igual |
| 148 | #57 | cli | `POST /atendimentos` | 201 | 409 | divergência documentada (P3) |
| 149 | #30 | anônimo | `GET /barbeiros/6/horarios-ocupados?inicio=2026-12-14T00:00:00&fim=2026-12-14T23:59:59` | 200 | 200 | divergência documentada (P3) |
| 150 | #58 | func | `PUT /atendimentos/{a1}` | 200 | 200 | igual |
| 151 | #59 | func | `PATCH /atendimentos/{a1}/status` | 200 | 409 | divergência documentada (P2) |
| 152 | #59 | func | `PATCH /atendimentos/{a1}/status` | 200 | 200 | igual |
| 153 | #59 | func | `PATCH /atendimentos/{a1}/status` | 200 | 200 | igual |
| 154 | #21 | func | `GET /clientes/1/pontos` | 200 | 200 | divergência documentada (P2) |
| 155 | #59 | func | `PATCH /atendimentos/{a1}/status` | 200 | 409 | divergência documentada (P2) |
| 156 | #56 | func | `DELETE /atendimentos/{a1}/servicos/4` | 204 | 409 | divergência documentada (P7a) |
| 157 | #60 | func | `DELETE /atendimentos/{a1}` | 204 | 409 | divergência documentada (D1) |
| 158 | #60 | func | `DELETE /atendimentos/99` | 404 | 404 | igual |
| 159 | #4 | anônimo | `POST /auth/logout` | 204 | 204 | igual |

## Diferenças

### Passo 8: `GET /pessoas` (anônimo) — divergência documentada (P1)

- Python `200`: `[{"nome": "Ana Lima", "cpf": "22233344455", "email": "ana@email.com", "data_nascimento": "1985-07-22", "admin": false, "id_pessoa": 2}, {"nome": "Beatriz Santos", "cpf": "88899900011", "email": "beatriz@email.com", "data_nascimento": "1997-06-14", "admin": false, "id_pessoa": 8}, {"nome": "Carlos Me…`
- Java `200`: `[{"nome": "Beatriz Santos", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 8}, {"nome": "Fernanda Nunes", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 6}, {"nome": "Marcos Oliveira", "cpf": null, "email": null, "data_nascimento"…`

### Passo 9: `GET /pessoas` (cli) — divergência documentada (P1)

- Python `200`: `[{"nome": "Ana Lima", "cpf": "22233344455", "email": "ana@email.com", "data_nascimento": "1985-07-22", "admin": false, "id_pessoa": 2}, {"nome": "Beatriz Santos", "cpf": "88899900011", "email": "beatriz@email.com", "data_nascimento": "1997-06-14", "admin": false, "id_pessoa": 8}, {"nome": "Carlos Me…`
- Java `200`: `[{"nome": "Beatriz Santos", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 8}, {"nome": "Fernanda Nunes", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 6}, {"nome": "Marcos Oliveira", "cpf": null, "email": null, "data_nascimento"…`

### Passo 11: `GET /pessoas/1` (anônimo) — divergência documentada (P1)

- Python `200`: `{"nome": "Carlos Mendes", "cpf": "11122233344", "email": "carlos@email.com", "data_nascimento": "1990-03-15", "admin": false, "id_pessoa": 1}`
- Java `404`: `{"detail": "Pessoa nao encontrada"}`

### Passo 12: `GET /pessoas/7` (anônimo) — divergência documentada (P1)

- Python `200`: `{"nome": "Marcos Oliveira", "cpf": "77788899900", "email": "marcos@email.com", "data_nascimento": "1980-12-25", "admin": false, "id_pessoa": 7}`
- Java `200`: `{"nome": "Marcos Oliveira", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 7}`

### Passo 15: `GET /pessoas/abc` (func) — divergência documentada (F2)

- Python `422`: `{"422": [["int_parsing", "[\"path\", \"pessoa_id\"]"]]}`
- Java `422`: `{"422": [["int_parsing", "[\"path\", \"id\"]"]]}`

### Passo 16: `GET /pessoas/1/telefones` (anônimo) — divergência documentada (P1)

- Python `200`: `[{"telefone": "84991110001", "PESSOA_id_pessoa": 1}]`
- Java `401`: `{"detail": "Nao autenticado"}`

### Passo 27: `GET /clientes/2/pontos/historico` (func) — divergência documentada (N2)

- Python `200`: `[{"id_movimentacao": 3, "CLIENTE_PESSOA_id_pessoa": 2, "VENDA_id_venda": 2, "FIDELIDADE_id_fidelidade": 7, "pontos": 4, "tipo_movimentacao": "ACUMULA", "data_movimentacao": "<agora>"}, {"id_movimentacao": 2, "CLIENTE_PESSOA_id_pessoa": 2, "VENDA_id_venda": 2, "FIDELIDADE_id_fidelidade": 6, "pontos":…`
- Java `200`: `[{"id_movimentacao": 3, "id_historico": 3, "CLIENTE_PESSOA_id_pessoa": 2, "VENDA_id_venda": 2, "ATENDIMENTO_id_atendimento": null, "FIDELIDADE_id_fidelidade": 7, "pontos": 4, "tipo_movimentacao": "acumulo", "descricao": "Venda #2", "data_movimentacao": "<agora>"}, {"id_movimentacao": 2, "id_historic…`

### Passo 29: `GET /caixas` (func) — divergência documentada (N1)

- Python `403`: `{"detail": "Acesso restrito a administradores"}`
- Java `200`: `[{"PESSOA_id_pessoa": 5}]`

### Passo 39: `GET /barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59` (anônimo) — divergência documentada (P3)

- Python `200`: `[{"data_hora_inicio": "2026-06-10T09:00:00"}]`
- Java `200`: `[{"data_hora_inicio": "2026-06-10T09:00:00"}, {"data_hora_inicio": "2026-06-10T09:30:00"}]`

### Passo 40: `GET /barbeiros/7/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59` (anônimo) — divergência documentada (P3)

- Python `200`: `[{"data_hora_inicio": "2026-06-10T10:00:00"}]`
- Java `200`: `[{"data_hora_inicio": "2026-06-10T10:00:00"}, {"data_hora_inicio": "2026-06-10T10:30:00"}]`

### Passo 67: `POST /pessoas` (anônimo) — divergência documentada (P1)

- Python `201`: `{"nome": "Anonimo", "cpf": null, "email": null, "data_nascimento": null, "admin": false, "id_pessoa": 9}`
- Java `401`: `{"detail": "Nao autenticado"}`

### Passo 71: `POST /pessoas` (func) — divergência documentada (P1)

- Python `201`: `{"nome": "Paridade Admin", "cpf": null, "email": null, "data_nascimento": null, "admin": true, "id_pessoa": 11}`
- Java `403`: `{"detail": "Acesso restrito a administradores"}`

### Passo 75: `POST /telefones` (func) — divergência documentada (N9)

- Python `500`: `"<erro 500>"`
- Java `409`: `{"detail": "Telefone ja cadastrado para esta pessoa"}`

### Passo 85: `POST /clientes/completo` (func) — divergência documentada (N4)

- Python `201`: `{"cliente": {"PESSOA_id_pessoa": "<p2>", "preferencias": null, "observacoes": null, "saldo_pontos": 0}, "pessoa": {"nome": "Paridade Dois", "cpf": null, "email": "p2@email.com", "data_nascimento": null, "admin": false, "id_pessoa": "<p2>"}}`
- Java `201`: `{"cliente": {"PESSOA_id_pessoa": "<p2>", "preferencias": "Barba", "observacoes": "Obs", "saldo_pontos": 0}, "pessoa": {"nome": "Paridade Dois", "cpf": null, "email": "p2@email.com", "data_nascimento": null, "admin": false, "id_pessoa": "<p2>"}}`

### Passo 101: `POST /disponibilidades` (func) — divergência documentada (N8)

- Python `201`: `{"dia_semana": "SEGUNDA", "hora_inicio": "08:00:00", "hora_fim": "12:00:00", "ativo": true, "id_disponibilidade": "<d1>", "BARBEIRO_PESSOA_id_pessoa": "<b1>"}`
- Java `201`: `{"dia_semana": "SEGUNDA", "hora_inicio": "08:00:00", "hora_fim": "12:00:00", "ativo": false, "id_disponibilidade": "<d1>", "BARBEIRO_PESSOA_id_pessoa": "<b1>"}`

### Passo 104: `PUT /disponibilidades/{d1}` (func) — divergência documentada (N13)

- Python `500`: `"<erro 500>"`
- Java `200`: `{"dia_semana": "SEGUNDA", "hora_inicio": "08:00:00", "hora_fim": "13:00:00", "ativo": true, "id_disponibilidade": "<d1>", "BARBEIRO_PESSOA_id_pessoa": "<b1>"}`

### Passo 105: `PUT /disponibilidades/{d1}` (func) — divergência documentada (N13)

- Python `500`: `"<erro 500>"`
- Java `422`: `{"detail": "hora_fim deve ser posterior a hora_inicio"}`

### Passo 111: `GET /servicos/{s1}/historico` (anônimo) — divergência documentada (F1)

- Python `200`: `[{"id_historico": "<s1>", "SERVICO_id_servico": "<s1>", "preco": "30.00", "duracao_em_minutos": 30, "pontos_gerados": 5, "data_inicio": "2026-12-07", "data_fim": "2026-12-07", "ativo": false}, {"id_historico": 8, "SERVICO_id_servico": "<s1>", "preco": "32.50", "duracao_em_minutos": 30, "pontos_gerad…`
- Java `200`: `[{"id_historico": 8, "SERVICO_id_servico": "<s1>", "preco": "32.50", "duracao_em_minutos": 30, "pontos_gerados": 5, "data_inicio": "2026-12-07", "data_fim": null, "ativo": true}, {"id_historico": "<s1>", "SERVICO_id_servico": "<s1>", "preco": "30.00", "duracao_em_minutos": 30, "pontos_gerados": 5, "…`

### Passo 112: `DELETE /servicos/{s1}` (func) — divergência documentada (N3)

- Python `500`: `"<erro 500>"`
- Java `204`: `null`

### Passo 113: `DELETE /servicos/1` (func) — divergência documentada (N3)

- Python `500`: `"<erro 500>"`
- Java `409`: `{"detail": "Servico possui regra de fidelidade vinculada"}`

### Passo 116: `DELETE /produtos/{pr1}` (func) — divergência documentada (N3)

- Python `500`: `"<erro 500>"`
- Java `204`: `null`

### Passo 120: `POST /fidelidades` (func) — divergência documentada (N7)

- Python `201`: `{"SERVICO_id_servico": null, "PRODUTO_id_produto": 1, "pontos_acumulados": 1, "pontos_uso": 0, "ativo": true, "id_fidelidade": 9}`
- Java `409`: `{"detail": "Item ja possui regra de fidelidade ativa"}`

### Passo 121: `POST /fidelidades` (func) — divergência documentada (N9)

- Python `500`: `"<erro 500>"`
- Java `404`: `{"detail": "Produto nao encontrado"}`

### Passo 128: `GET /vendas/{v1}` (func) — divergência documentada (N5)

- Python `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "56.00", "status": "ABERTA", "forma_pagamento": "PIX", "desconto": "5.00"}`
- Java `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "51.00", "status": "ABERTA", "forma_pagamento": "PIX", "desconto": "5.00"}`

### Passo 129: `PATCH /vendas/{v1}/status` (func) — divergência documentada (N5)

- Python `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "56.00", "status": "PAGA", "forma_pagamento": "PIX", "desconto": "5.00"}`
- Java `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "51.00", "status": "PAGA", "forma_pagamento": "PIX", "desconto": "5.00"}`

### Passo 131: `PATCH /vendas/{v1}/status` (func) — divergência documentada (P2)

- Python `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "56.00", "status": "PAGA", "forma_pagamento": "PIX", "desconto": "5.00"}`
- Java `409`: `{"detail": "Transicao de status invalida"}`

### Passo 132: `PATCH /vendas/{v1}/status` (func) — divergência documentada (N5)

- Python `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "56.00", "status": "ESTORNADA", "forma_pagamento": "PIX", "desconto": "5.00"}`
- Java `200`: `{"id_venda": "<v1>", "CLIENTE_PESSOA_id_pessoa": 3, "CAIXA_PESSOA_id_pessoa": "<v1>", "data_hora": "2026-12-14T09:00:00", "valor_total": "51.00", "status": "ESTORNADA", "forma_pagamento": "PIX", "desconto": "5.00"}`

### Passo 133: `GET /clientes/3/pontos` (func) — divergência documentada (D3)

Estorno: a API Java lança um USA compensatório com os pontos que a venda gerou; a Python não mexe nos pontos.

- Python `200`: `{"CLIENTE_PESSOA_id_pessoa": 3, "saldo": 10}`
- Java `200`: `{"CLIENTE_PESSOA_id_pessoa": 3, "saldo": 4}`

### Passo 134: `POST /clientes/3/pontos/resgates` (func) — divergência documentada (D3)

Rota aditiva, só na API Java: o saldo (4) não cobre o custo da regra (20).

- Python `404`: `{"detail": "Not Found"}`
- Java `422`: `{"detail": "Saldo de pontos insuficiente"}`

### Passo 135: `POST /vendas/{v1}/produtos` (func) — divergência documentada (N6)

- Python `201`: `{"VENDA_id_venda": "<v1>", "PRODUTO_id_produto": 2, "quantidade": 1, "preco_unitario": "25.00"}`
- Java `409`: `{"detail": "Venda nao esta aberta"}`

### Passo 136: `DELETE /vendas/{v1}` (func) — divergência documentada (N3)

- Python `500`: `"<erro 500>"`
- Java `409`: `{"detail": "Venda possui historico de pontos"}`

### Passo 137: `DELETE /fidelidades/{f1}` (func) — divergência documentada (N3)

- Python `500`: `"<erro 500>"`
- Java `409`: `{"detail": "Fidelidade possui historico de pontos"}`

### Passo 142: `POST /atendimentos` (cli) — divergência documentada (D4)

- Python `201`: `{"id_atendimento": "<s1>", "CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": "<a1>", "data_hora_inicio": "2026-12-14T17:45:00", "data_hora_fim": null, "status": "AGENDADO", "valor_total": "0.00", "observacoes": null}`
- Java `422`: `{"detail": "Horario fora da disponibilidade do barbeiro"}`

### Passo 143: `POST /atendimentos` (cli) — divergência documentada (P2)

- Python `201`: `{"id_atendimento": "<f1>", "CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": "<a1>", "data_hora_inicio": "2026-12-14T12:00:00", "data_hora_fim": null, "status": "CONCLUIDO", "valor_total": "0.00", "observacoes": null}`
- Java `422`: `{"422": [["literal_error", "[\"body\", \"status\"]"]]}`

### Passo 148: `POST /atendimentos` (cli) — divergência documentada (P3)

- Python `201`: `{"id_atendimento": 9, "CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": "<a1>", "data_hora_inicio": "2026-12-14T10:30:00", "data_hora_fim": null, "status": "AGENDADO", "valor_total": "0.00", "observacoes": null}`
- Java `409`: `{"detail": "Horario indisponivel para este barbeiro"}`

### Passo 149: `GET /barbeiros/6/horarios-ocupados?inicio=2026-12-14T00:00:00&fim=2026-12-14T23:59:59` (anônimo) — divergência documentada (P3)

- Python `200`: `[{"data_hora_inicio": "2026-12-14T10:00:00"}, {"data_hora_inicio": "2026-12-14T10:30:00"}, {"data_hora_inicio": "2026-12-14T12:00:00"}, {"data_hora_inicio": "2026-12-14T17:45:00"}]`
- Java `200`: `[{"data_hora_inicio": "2026-12-14T10:00:00"}, {"data_hora_inicio": "2026-12-14T10:30:00"}]`

### Passo 151: `PATCH /atendimentos/{a1}/status` (func) — divergência documentada (P2)

- Python `200`: `{"id_atendimento": "<a1>", "CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": "<a1>", "data_hora_inicio": "2026-12-14T10:00:00", "data_hora_fim": null, "status": "CONCLUIDO", "valor_total": "55.00", "observacoes": "Paridade"}`
- Java `409`: `{"detail": "Transicao de status invalida"}`

### Passo 154: `GET /clientes/1/pontos` (func) — divergência documentada (P2)

- Python `200`: `{"CLIENTE_PESSOA_id_pessoa": 1, "saldo": 45}`
- Java `200`: `{"CLIENTE_PESSOA_id_pessoa": 1, "saldo": 25}`

### Passo 155: `PATCH /atendimentos/{a1}/status` (func) — divergência documentada (P2)

- Python `200`: `{"id_atendimento": "<a1>", "CLIENTE_PESSOA_id_pessoa": 1, "BARBEIRO_PESSOA_id_pessoa": "<a1>", "data_hora_inicio": "2026-12-14T10:00:00", "data_hora_fim": null, "status": "CONCLUIDO", "valor_total": "55.00", "observacoes": "Paridade"}`
- Java `409`: `{"detail": "Transicao de status invalida"}`

### Passo 156: `DELETE /atendimentos/{a1}/servicos/4` (func) — divergência documentada (P7a)

- Python `204`: `null`
- Java `409`: `{"detail": "Atendimento nao esta aberto"}`

### Passo 157: `DELETE /atendimentos/{a1}` (func) — divergência documentada (D1)

- Python `204`: `null`
- Java `409`: `{"detail": "Atendimento possui historico de pontos"}`

