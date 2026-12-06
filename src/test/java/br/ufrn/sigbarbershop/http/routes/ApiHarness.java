package br.ufrn.sigbarbershop.http.routes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.ufrn.sigbarbershop.app.AppFactory;
import br.ufrn.sigbarbershop.app.Config;
import br.ufrn.sigbarbershop.http.json.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The real application ({@link AppFactory}, in-memory seed of {@code db/seed.sql}) on an ephemeral
 * port, with one logged-in session per role. Each test class starts its own instance, so the data
 * written by one class never leaks into another. The clock is fixed at 2026-06-20 12:00 UTC.
 *
 * <p>Seed logins: admin {@code roberto@email.com} (person 5, also the cashier), staff
 * {@code marcos@email.com} (barber 7), client {@code carlos@email.com} (client 1).
 */
public final class ApiHarness implements AutoCloseable {

    /** Who sends the request. */
    public enum As { ANONYMOUS, CLIENT, STAFF, ADMIN }

    public static final String FRONT = "http://localhost:3000";
    public static final int ADMIN_ID = 5;
    public static final int STAFF_ID = 7;
    public static final int CLIENT_ID = 1;

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    /**
     * Session cookies of the seed users, shared by every instance: the JWT secret and the clock are
     * the same, so a token issued by one instance is valid in all of them. This avoids checking the
     * seed passwords (PBKDF2 with 600,000 iterations) again for each test class.
     */
    private static final Map<As, String> SHARED_COOKIES = new EnumMap<>(As.class);

    private final AppFactory.App app;
    private final String base;
    private final Map<As, String> cookies = new EnumMap<>(As.class);

    /** One HTTP answer: status, raw body and the parsed JSON ({@code null} for an empty body). */
    public record Reply(int status, String body, Object json) {

        @SuppressWarnings("unchecked")
        public Map<String, Object> map() {
            return (Map<String, Object>) json;
        }

        @SuppressWarnings("unchecked")
        public List<Object> list() {
            return (List<Object>) json;
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> item(int index) {
            return (Map<String, Object>) list().get(index);
        }

        /** {@code detail} of an error answer (a string, or the Pydantic list for 422). */
        public Object detail() {
            return map().get("detail");
        }

        /** {@code type} of the first Pydantic error of a 422. */
        @SuppressWarnings("unchecked")
        public String errorType() {
            return (String) ((Map<String, Object>) ((List<Object>) detail()).get(0)).get("type");
        }

        public Reply expect(int expected) {
            assertEquals(expected, status, body);
            return this;
        }

        /** Asserts the status and the string {@code detail}. */
        public Reply expect(int expected, String detail) {
            assertEquals(expected, status, body);
            assertEquals(detail, detail(), body);
            return this;
        }
    }

    public ApiHarness() {
        try {
            Map<String, String> env = Map.of("JWT_SECRET", "test-secret-test-secret-test-secret",
                    "PBKDF2_ITERATIONS", "1000", "FRONTEND_URL", FRONT);
            app = AppFactory.create(Config.load(env::get),
                    Clock.fixed(Instant.parse("2026-06-20T12:00:00Z"), ZoneOffset.UTC), 0);
            app.server().start();
            base = "http://localhost:" + app.server().port();
            synchronized (SHARED_COOKIES) {
                if (SHARED_COOKIES.isEmpty()) {
                    SHARED_COOKIES.put(As.ADMIN, login("roberto@email.com", "admin123"));
                    SHARED_COOKIES.put(As.STAFF, login("marcos@email.com", "func123"));
                    SHARED_COOKIES.put(As.CLIENT, login("carlos@email.com", "cliente123"));
                }
                cookies.putAll(SHARED_COOKIES);
            }
        } catch (Exception e) {
            throw new IllegalStateException("could not start the application", e);
        }
    }

    public AppFactory.App app() {
        return app;
    }

    @Override
    public void close() {
        app.server().stop();
    }

    /** Logs in and returns the {@code access_token=...} cookie pair. */
    public String login(String email, String password) throws Exception {
        HttpResponse<String> r = raw("POST", "/auth/login", null,
                "{\"email\":\"" + email + "\",\"senha\":\"" + password + "\"}");
        assertEquals(200, r.statusCode(), r.body());
        String setCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    public Reply get(As who, String path) {
        return send(who, "GET", path, null);
    }

    public Reply post(As who, String path, String json) {
        return send(who, "POST", path, json);
    }

    public Reply put(As who, String path, String json) {
        return send(who, "PUT", path, json);
    }

    public Reply patch(As who, String path, String json) {
        return send(who, "PATCH", path, json);
    }

    public Reply delete(As who, String path) {
        return send(who, "DELETE", path, null);
    }

    public Reply send(As who, String method, String path, String json) {
        try {
            HttpResponse<String> r = raw(method, path, who == As.ANONYMOUS ? null : cookies.get(who), json);
            String body = r.body();
            return new Reply(r.statusCode(), body, body.isEmpty() ? null : JsonParser.parse(body));
        } catch (Exception e) {
            throw new IllegalStateException(method + " " + path, e);
        }
    }

    public HttpResponse<String> raw(String method, String path, String cookie, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, json == null ? BodyPublishers.noBody() : BodyPublishers.ofString(json))
                .header("Origin", FRONT);
        if (json != null) {
            b.header("Content-Type", "application/json");
        }
        if (cookie != null) {
            b.header("Cookie", cookie);
        }
        return CLIENT.send(b.build(), BodyHandlers.ofString());
    }

    /** Id field of a created object. */
    public static int id(Reply r, String field) {
        return ((Number) r.map().get(field)).intValue();
    }
}
