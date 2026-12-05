package br.ufrn.sigbarbershop.app;

import java.util.Map;
import java.util.TreeMap;

/**
 * Generates PBKDF2 hashes for {@code senha_hash} (MIGRATION_PLAN §7.2; also used in stage 8 to
 * rewrite {@code db/seed.sql}). Iterations from {@code PBKDF2_ITERATIONS} (default 600 000).
 *
 * <ul>
 *   <li>No arguments: {@code UPDATE} statements for the three test users of the seed.</li>
 *   <li>With arguments: one hash per password given.</li>
 * </ul>
 *
 * <pre>mvn -q compile &amp;&amp; java -cp target/classes br.ufrn.sigbarbershop.app.SeedPasswordTool [senha ...]</pre>
 */
public final class SeedPasswordTool {

    private SeedPasswordTool() {
    }

    public static void main(String[] args) {
        String configured = System.getenv("PBKDF2_ITERATIONS");
        int iterations = configured == null || configured.isBlank() ? 600_000 : Integer.parseInt(configured.trim());
        Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(iterations);
        if (args.length > 0) {
            for (String password : args) {
                System.out.println(hasher.hash(password));
            }
            return;
        }
        for (Map.Entry<Integer, String> e : new TreeMap<>(SeedLoader.PASSWORDS).entrySet()) {
            System.out.println("UPDATE PESSOA SET senha_hash = '" + hasher.hash(e.getValue())
                    + "' WHERE id_pessoa = " + e.getKey() + ";");
        }
    }
}
