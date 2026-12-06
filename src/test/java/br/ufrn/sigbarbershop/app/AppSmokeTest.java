package br.ufrn.sigbarbershop.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * #34: the real application ({@link AppFactory}, in-memory seed) over HTTP on an ephemeral port.
 * A smoke test of the modules of this issue: login in the three roles, P1 masking, commission only
 * for admins, booking rules and the cookie. The route-by-route suite is #50.
 */
class AppSmokeTest {

    private static final String FRONT = "http://localhost:3000";
    private static AppFactory.App app;
    private static String base;
    private static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws Exception {
        Map<String, String> env = Map.of("JWT_SECRET", "test-secret-test-secret-test-secret",
                "PBKDF2_ITERATIONS", "1000", "FRONTEND_URL", FRONT);
        Config config = Config.load(env::get);
        app = AppFactory.create(config, Clock.fixed(Instant.parse("2026-06-20T12:00:00Z"), ZoneOffset.UTC), 0);
        app.server().start();
        base = "http://localhost:" + app.server().port();
    }

    @AfterAll
    static void stop() {
        app.server().stop();
    }

    private static HttpResponse<String> send(String method, String path, String cookie, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
                .header("Origin", FRONT);
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        if (cookie != null) {
            b.header("Cookie", cookie);
        }
        return client.send(b.build(), BodyHandlers.ofString());
    }

    /** Logs in and returns the {@code access_token=...} pair to send back. */
    private static String login(String email, String password) throws Exception {
        HttpResponse<String> r = send("POST", "/auth/login", null,
                "{\"email\":\"" + email + "\",\"senha\":\"" + password + "\"}");
        assertEquals(200, r.statusCode(), r.body());
        String setCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(setCookie.endsWith("; HttpOnly; Path=/; SameSite=lax"), setCookie);
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private static Object json(HttpResponse<String> r) {
        return JsonParser.parse(r.body());
    }

    @Test
    void healthAndCors() throws Exception {
        HttpResponse<String> r = send("GET", "/health", null, null);
        assertEquals("{\"status\":\"ok\"}", r.body());
        assertEquals(FRONT, r.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
    }

    @Test
    void loginInTheThreeRolesAndMe() throws Exception {
        String[][] users = {{"roberto@email.com", "admin123", "admin"}, {"marcos@email.com", "func123", "funcionario"},
            {"carlos@email.com", "cliente123", "cliente"}};
        for (String[] u : users) {
            String cookie = login(u[0], u[1]);
            Map<?, ?> me = (Map<?, ?>) json(send("GET", "/auth/me", cookie, null));
            assertEquals(u[2], me.get("role"));
            assertEquals(List.of("id_pessoa", "nome", "email", "role"), List.copyOf(me.keySet()), "UsuarioAtual order");
        }
        assertEquals(401, send("GET", "/auth/me", null, null).statusCode());
        assertEquals("{\"detail\":\"Email ou senha invalidos\"}",
                send("POST", "/auth/login", null, "{\"email\":\"roberto@email.com\",\"senha\":\"x\"}").body());
    }

    @Test
    void peopleAreMaskedForAnonymousCallers() throws Exception {
        List<?> anonymous = (List<?>) json(send("GET", "/pessoas", null, null));
        assertEquals(3, anonymous.size(), "only the barbers (P1)");
        Map<?, ?> first = (Map<?, ?>) anonymous.get(0);
        assertEquals(List.of("nome", "cpf", "email", "data_nascimento", "admin", "id_pessoa"), List.copyOf(first.keySet()));
        assertEquals(null, first.get("cpf"));
        List<?> staff = (List<?>) json(send("GET", "/pessoas", login("marcos@email.com", "func123"), null));
        assertEquals(8, staff.size());
        assertEquals(401, send("POST", "/pessoas", null, "{\"nome\":\"X\"}").statusCode(), "writing needs login (P1)");
    }

    @Test
    void commissionOnlyForAdmins() throws Exception {
        Map<?, ?> anonymous = (Map<?, ?>) json(send("GET", "/barbeiros/7", null, null));
        assertEquals(null, anonymous.get("comissao_percentual"));
        Map<?, ?> admin = (Map<?, ?>) json(send("GET", "/barbeiros/7", login("roberto@email.com", "admin123"), null));
        assertEquals("45.0", String.valueOf(admin.get("comissao_percentual")));
    }

    @Test
    void clientBooksOnlyForThemselvesAndSeesOnlyTheirAppointments() throws Exception {
        String carlos = login("carlos@email.com", "cliente123");
        // 2026-06-22 is a Monday: barber 7 works 09-17.
        HttpResponse<String> created = send("POST", "/atendimentos", carlos,
                "{\"CLIENTE_PESSOA_id_pessoa\":1,\"BARBEIRO_PESSOA_id_pessoa\":7,\"data_hora_inicio\":\"2026-06-22T14:00:00\"}");
        assertEquals(201, created.statusCode(), created.body());
        Map<?, ?> a = (Map<?, ?>) json(created);
        assertEquals("AGENDADO", a.get("status"));
        assertEquals("0.00", a.get("valor_total"));

        assertEquals(403, send("POST", "/atendimentos", carlos,
                "{\"CLIENTE_PESSOA_id_pessoa\":2,\"BARBEIRO_PESSOA_id_pessoa\":7,\"data_hora_inicio\":\"2026-06-22T15:00:00\"}")
                .statusCode());
        assertEquals(422, send("POST", "/atendimentos", carlos,
                "{\"CLIENTE_PESSOA_id_pessoa\":1,\"BARBEIRO_PESSOA_id_pessoa\":7,\"data_hora_inicio\":\"2026-06-22T15:00:00\","
                        + "\"status\":\"CONCLUIDO\"}").statusCode(), "P2: only AGENDADO");
        assertEquals(409, send("POST", "/atendimentos", carlos,
                "{\"CLIENTE_PESSOA_id_pessoa\":1,\"BARBEIRO_PESSOA_id_pessoa\":7,\"data_hora_inicio\":\"2026-06-22T14:00:00\"}")
                .statusCode());

        List<?> mine = (List<?>) json(send("GET", "/atendimentos", carlos, null));
        assertTrue(mine.stream().allMatch(x -> ((Map<?, ?>) x).get("CLIENTE_PESSOA_id_pessoa").equals(1L)));
        assertEquals(403, send("GET", "/atendimentos/2", carlos, null).statusCode(), "appointment of client 2");
        assertEquals(403, send("PATCH", "/atendimentos/5/status", carlos, "{\"status\":\"CANCELADO\"}").statusCode());
    }

    @Test
    void busySlotsArePublic() throws Exception {
        HttpResponse<String> r = send("GET",
                "/barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00:00&fim=2026-06-10T23:59:59", null, null);
        assertEquals("[{\"data_hora_inicio\":\"2026-06-10T09:00:00\"},{\"data_hora_inicio\":\"2026-06-10T09:30:00\"}]",
                r.body(), "seed appointment 1: 45 min from 09:00");
        assertEquals(422, send("GET", "/barbeiros/6/horarios-ocupados?inicio=x&fim=y", null, null).statusCode());
    }

    @Test
    void staffReadsCashiersButOnlyAdminsWriteThem() throws Exception {
        String marcos = login("marcos@email.com", "func123");
        assertEquals("[{\"PESSOA_id_pessoa\":5}]", send("GET", "/caixas", marcos, null).body(), "N1");
        assertEquals(403, send("POST", "/caixas", marcos, "{\"PESSOA_id_pessoa\":2}").statusCode());
    }

    @Test
    void logoutClearsTheCookie() throws Exception {
        HttpResponse<String> r = send("POST", "/auth/logout", null, null);
        assertEquals(204, r.statusCode());
        assertTrue(r.headers().firstValue("Set-Cookie").orElseThrow().contains("Max-Age=0"));
        assertFalse(r.body().length() > 0);
    }

    @Test
    void mysqlModeIsWiredAndConnectsLazily() throws Exception {
        // #47: REPOSITORY=mysql builds the JDBC repositories; no connection is opened until a
        // request needs one, so a missing database only fails that request (500), not the startup.
        Config mysql = Config.load(Map.of("JWT_SECRET", "x", "REPOSITORY", "mysql", "DB_HOST", "127.0.0.1",
                "DB_PORT", "1")::get);
        AppFactory.App other = AppFactory.create(mysql, Clock.systemUTC(), 0);
        other.server().start();
        try {
            HttpResponse<String> r = client.send(HttpRequest.newBuilder(
                    URI.create("http://localhost:" + other.server().port() + "/servicos")).build(), BodyHandlers.ofString());
            assertEquals(500, r.statusCode(), r.body());
            assertEquals("200", String.valueOf(client.send(HttpRequest.newBuilder(
                    URI.create("http://localhost:" + other.server().port() + "/health")).build(),
                    BodyHandlers.ofString()).statusCode()), "health does not touch the database");
        } finally {
            other.server().stop();
        }
    }
}
