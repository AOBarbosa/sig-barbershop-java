package br.ufrn.sigbarbershop.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigTest {

    private static Environment env(String... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(kv[i], kv[i + 1]);
        }
        return m::get;
    }

    @Test
    void defaultsWhenOnlySecretIsPresent() {
        Config c = Config.load(env("JWT_SECRET", "s3cret"));
        assertEquals(Config.RepositoryType.MEMORY, c.repository());
        assertEquals(8000, c.apiPort());
        assertEquals("localhost", c.dbHost());
        assertEquals(3306, c.dbPort());
        assertEquals("sig_barbershop", c.dbName());
        assertEquals("s3cret", c.jwtSecret());
        assertEquals(60, c.jwtExpireMinutes());
        assertEquals("http://localhost:3000", c.frontendUrl());
        assertEquals(ZoneId.systemDefault(), c.timezone());
        assertEquals(600_000, c.pbkdf2Iterations());
    }

    @Test
    void customValues() {
        Config c = Config.load(env(
                "REPOSITORY", "MySQL", "API_PORT", "9090", "DB_HOST", "db", "DB_PORT", "3307",
                "DB_NAME", "x", "DB_USER", "u", "DB_PASSWORD", "p", "JWT_SECRET", "abc",
                "JWT_EXPIRE_MINUTES", "15", "FRONTEND_URL", "http://front", "APP_TIMEZONE", "UTC",
                "PBKDF2_ITERATIONS", "1000"));
        assertEquals(Config.RepositoryType.MYSQL, c.repository());
        assertEquals(9090, c.apiPort());
        assertEquals("db", c.dbHost());
        assertEquals(3307, c.dbPort());
        assertEquals("x", c.dbName());
        assertEquals("u", c.dbUser());
        assertEquals("p", c.dbPassword());
        assertEquals(15, c.jwtExpireMinutes());
        assertEquals("http://front", c.frontendUrl());
        assertEquals(ZoneId.of("UTC"), c.timezone());
        assertEquals(1000, c.pbkdf2Iterations());
    }

    @Test
    void missingSecretFailsWithClearMessage() {
        ConfigException e = assertThrows(ConfigException.class, () -> Config.load(env()));
        assertTrue(e.getMessage().contains("JWT_SECRET"));
    }

    @Test
    void blankSecretFails() {
        assertThrows(ConfigException.class, () -> Config.load(env("JWT_SECRET", "   ")));
    }

    @Test
    void invalidValuesFail() {
        assertThrows(ConfigException.class, () -> Config.load(env("JWT_SECRET", "a", "API_PORT", "abc")));
        assertThrows(ConfigException.class, () -> Config.load(env("JWT_SECRET", "a", "API_PORT", "70000")));
        assertThrows(ConfigException.class, () -> Config.load(env("JWT_SECRET", "a", "REPOSITORY", "mongo")));
        assertThrows(ConfigException.class, () -> Config.load(env("JWT_SECRET", "a", "APP_TIMEZONE", "Marte/Olimpo")));
    }

    @Test
    void toStringDoesNotLeakSecrets() {
        Config c = Config.load(env("JWT_SECRET", "topsecret", "DB_PASSWORD", "dbpass"));
        assertFalse(c.toString().contains("topsecret"));
        assertFalse(c.toString().contains("dbpass"));
    }
}
