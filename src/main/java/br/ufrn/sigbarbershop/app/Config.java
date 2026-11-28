package br.ufrn.sigbarbershop.app;

import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Immutable application configuration read from environment variables.
 * {@code JWT_SECRET} is mandatory and has no default in code (fix P7b).
 */
public final class Config {

    /** Repository implementation selected by {@code REPOSITORY}. */
    public enum RepositoryType { MEMORY, MYSQL }

    private final RepositoryType repository;
    private final int apiPort;
    private final String dbHost;
    private final int dbPort;
    private final String dbName;
    private final String dbUser;
    private final String dbPassword;
    private final String jwtSecret;
    private final int jwtExpireMinutes;
    private final String frontendUrl;
    private final ZoneId timezone;
    private final int pbkdf2Iterations;

    //@ requires env != null;
    //@ signals_only ConfigException;
    public static Config load(Environment env) {
        if (env == null) {
            throw new ConfigException("Environment must not be null");
        }
        String secret = text(env, "JWT_SECRET", null);
        if (secret == null) {
            throw new ConfigException(
                    "JWT_SECRET environment variable is required and has no default value");
        }
        return new Config(
                parseRepository(text(env, "REPOSITORY", "memory")),
                integer(env, "API_PORT", 8000, 1, 65535),
                text(env, "DB_HOST", "localhost"),
                integer(env, "DB_PORT", 3306, 1, 65535),
                text(env, "DB_NAME", "sig_barbershop"),
                text(env, "DB_USER", "root"),
                text(env, "DB_PASSWORD", ""),
                secret,
                integer(env, "JWT_EXPIRE_MINUTES", 60, 1, Integer.MAX_VALUE),
                text(env, "FRONTEND_URL", "http://localhost:3000"),
                parseZone(text(env, "APP_TIMEZONE", null)),
                integer(env, "PBKDF2_ITERATIONS", 600_000, 1, Integer.MAX_VALUE));
    }

    /** Loads the configuration from the real process environment. */
    public static Config fromSystemEnvironment() {
        return load(Environment.system());
    }

    private Config(RepositoryType repository, int apiPort, String dbHost, int dbPort, String dbName,
            String dbUser, String dbPassword, String jwtSecret, int jwtExpireMinutes,
            String frontendUrl, ZoneId timezone, int pbkdf2Iterations) {
        this.repository = repository;
        this.apiPort = apiPort;
        this.dbHost = dbHost;
        this.dbPort = dbPort;
        this.dbName = dbName;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.jwtSecret = jwtSecret;
        this.jwtExpireMinutes = jwtExpireMinutes;
        this.frontendUrl = frontendUrl;
        this.timezone = timezone;
        this.pbkdf2Iterations = pbkdf2Iterations;
    }

    private static /*@ nullable @*/ String text(Environment env, String name, /*@ nullable @*/ String def) {
        String value = env.get(name);
        if (value == null || value.isBlank()) {
            return def;
        }
        return value.trim();
    }

    private static int integer(Environment env, String name, int def, int min, int max) {
        String value = text(env, name, null);
        if (value == null) {
            return def;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ConfigException(name + " must be an integer, got: " + value);
        }
        if (parsed < min || parsed > max) {
            throw new ConfigException(name + " out of range [" + min + ", " + max + "]: " + parsed);
        }
        return parsed;
    }

    private static RepositoryType parseRepository(String value) {
        switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "memory":
                return RepositoryType.MEMORY;
            case "mysql":
                return RepositoryType.MYSQL;
            default:
                throw new ConfigException("REPOSITORY must be 'memory' or 'mysql', got: " + value);
        }
    }

    private static ZoneId parseZone(/*@ nullable @*/ String value) {
        if (value == null) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(value);
        } catch (DateTimeException e) {
            throw new ConfigException("APP_TIMEZONE is not a valid time zone: " + value);
        }
    }

    //@ pure
    public RepositoryType repository() { return repository; }
    //@ pure
    public int apiPort() { return apiPort; }
    //@ pure
    public String dbHost() { return dbHost; }
    //@ pure
    public int dbPort() { return dbPort; }
    //@ pure
    public String dbName() { return dbName; }
    //@ pure
    public String dbUser() { return dbUser; }
    //@ pure
    public String dbPassword() { return dbPassword; }
    //@ pure
    public String jwtSecret() { return jwtSecret; }
    //@ pure
    public int jwtExpireMinutes() { return jwtExpireMinutes; }
    //@ pure
    public String frontendUrl() { return frontendUrl; }
    //@ pure
    public ZoneId timezone() { return timezone; }
    //@ pure
    public int pbkdf2Iterations() { return pbkdf2Iterations; }

    /** Never prints secrets. */
    @Override
    public String toString() {
        return "Config[repository=" + repository + ", apiPort=" + apiPort + ", dbHost=" + dbHost
                + ", dbPort=" + dbPort + ", dbName=" + dbName + ", frontendUrl=" + frontendUrl
                + ", timezone=" + timezone + "]";
    }
}
