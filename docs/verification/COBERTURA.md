# Cobertura de testes (JaCoCo)

Gerado por `scripts/coverage-report.py` a partir de `target/site/jacoco/jacoco.csv` (`mvn verify`). O relatório navegável fica em `target/site/jacoco/index.html`.

Rodado em 07/12/2026 com JDK 21 e `MYSQL_TEST_URL` apontando para um MySQL 9.6 vazio (`db/schema.sql`): **495 testes, 0 falhas, 0 pulados**, inclusive a suíte de contrato sobre os repositórios JDBC. Sem `MYSQL_TEST_URL`, os testes JDBC são pulados e a cobertura de `repository.jdbc` cai.

## Total

| Linhas | Ramos | Métodos | Instruções |
|---:|---:|---:|---:|
| 96.3% | 86.2% | 97.9% | 96.3% |

## Por pacote

| Pacote | Linhas | Ramos | Métodos | Instruções |
|---|---:|---:|---:|---:|
| `app` | 89.2% | 79.4% | 87.3% | 92.0% |
| `domain` | 96.9% | 90.2% | 97.3% | 96.3% |
| `http` | 93.2% | 83.6% | 94.2% | 92.7% |
| `http.dto` | 94.7% | 75.6% | 98.4% | 94.7% |
| `http.json` | 93.5% | 86.2% | 100.0% | 92.3% |
| `http.routes` | 98.9% | 75.0% | 100.0% | 98.8% |
| `repository.jdbc` | 95.5% | 88.9% | 98.9% | 96.7% |
| `repository.memory` | 98.7% | 97.0% | 98.2% | 98.1% |
| `service` | 99.3% | 89.7% | 100.0% | 98.5% |
