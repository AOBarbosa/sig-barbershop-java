package br.ufrn.sigbarbershop.repository.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

/**
 * The MySQL database of the JDBC contract tests (#47). Enabled only when {@code MYSQL_TEST_URL}
 * points to an empty schema created from {@code db/schema.sql} (for example
 * {@code jdbc:mysql://127.0.0.1:3306/sig_test?user=sig&password=sig}); otherwise the JDBC tests
 * are skipped and {@code mvn test} needs no database.
 *
 * <p>Like the in-memory repositories, the contract tests store rows that reference ids of other
 * tables (client 1, barber 6...) without creating them, so the test connections turn foreign-key
 * checks off. Before each test every table is truncated (which also resets AUTO_INCREMENT).
 */
final class MySqlTestDatabase {

    static final String URL_VARIABLE = "MYSQL_TEST_URL";

    private static final List<String> TABLES = List.of("HISTORICO_PONTOS", "FIDELIDADE", "VENDA_PRODUTO", "VENDA",
            "HISTORICO_PRODUTO", "PRODUTO", "ATENDIMENTO_SERVICO", "ATENDIMENTO", "HISTORICO_SERVICO", "SERVICO",
            "DISPONIBILIDADE", "BARBEIRO", "CAIXA", "CLIENTE", "TELEFONE", "PESSOA");

    private static JdbcTransactionRunner runner;

    private MySqlTestDatabase() {
    }

    /** The shared runner (one pool for the whole test run). */
    static synchronized JdbcTransactionRunner runner() {
        if (runner == null) {
            String url = System.getenv(URL_VARIABLE);
            SimpleConnectionPool pool = new SimpleConnectionPool(() -> {
                Connection c = DriverManager.getConnection(url);
                try (Statement s = c.createStatement()) {
                    s.execute("SET FOREIGN_KEY_CHECKS = 0");
                }
                return c;
            }, 3);
            runner = new JdbcTransactionRunner(pool);
        }
        return runner;
    }

    /** Empties every table. */
    static void truncateAll() {
        runner().withConnection(c -> {
            try (Statement s = c.createStatement()) {
                for (String table : TABLES) {
                    s.execute("TRUNCATE TABLE " + table);
                }
            }
            return null;
        });
    }

}
