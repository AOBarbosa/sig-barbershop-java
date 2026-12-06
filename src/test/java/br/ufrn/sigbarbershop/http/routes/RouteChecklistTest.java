package br.ufrn.sigbarbershop.http.routes;

import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ANONYMOUS;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.CLIENT;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.STAFF;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.http.routes.ApiHarness.Reply;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * #50: the route checklist. Reads the endpoint inventory of {@code docs/MIGRATION_PLAN.md} §3 (the
 * 73 routes of the original API) and checks that (1) every route is registered and (2) the access
 * level of each one holds over HTTP: anonymous gets 401 on protected routes, a client gets 403 on
 * staff routes, staff gets 403 on admin routes, and public routes never answer 401/403.
 *
 * <p>The few routes whose access was changed on purpose are listed in {@link #CHANGED} with the
 * finding that justifies the change.
 */
class RouteChecklistTest {

    /** One row of the inventory: number, method, path and access column. */
    record Route(int number, String method, String path, String access) {
        String key() {
            return method + " " + path;
        }

        /** The path with every {param} replaced by a value that exists in the seed. */
        String concrete() {
            return path.replace("{pessoa_id}", "1").replace("{telefone}", "84991110001")
                    .replaceAll("\\{[a-z_]+\\}", "1")
                    .replace("?inicio=&fim=", "?inicio=2026-06-10T00:00&fim=2026-06-11T00:00");
        }
    }

    /** Access changed on purpose (MIGRATION_PLAN §4.2). */
    static final Map<String, String> CHANGED = Map.of(
            "POST /pessoas", "func",                    // P1: writing people needs staff
            "PUT /pessoas/{id}", "func",                // P1
            "DELETE /pessoas/{id}", "func",             // P1
            "GET /pessoas/{id}/telefones", "func",      // P1: phones are personal data
            "GET /caixas", "func",                      // N1: the staff sale form lists cashiers
            "GET /caixas/{id}", "func");                // N1

    private static final Pattern ROW = Pattern.compile(
            "^\\| (\\d+) \\| (GET|POST|PUT|PATCH|DELETE) \\| `([^`]+)` \\| ([^|]+) \\|");

    private static ApiHarness api;
    private static List<Route> routes;

    @BeforeAll
    static void start() throws IOException {
        api = new ApiHarness();
        routes = inventory();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    static List<Route> inventory() throws IOException {
        List<Route> out = new ArrayList<>();
        String previous = "";
        for (String line : Files.readAllLines(Path.of("docs/MIGRATION_PLAN.md"), StandardCharsets.UTF_8)) {
            Matcher m = ROW.matcher(line);
            if (!m.find()) {
                continue;
            }
            String access = m.group(4).trim();
            access = access.startsWith("idem") ? previous : access.split(" ")[0];
            previous = access;
            Route r = new Route(Integer.parseInt(m.group(1)), m.group(2), m.group(3), access);
            out.add(new Route(r.number(), r.method(), r.path(), CHANGED.getOrDefault(r.key(), access)));
        }
        return out;
    }

    @Test
    void theInventoryHasTheSeventyThreeRoutes() {
        assertEquals(73, routes.size());
        for (int i = 0; i < routes.size(); i++) {
            assertEquals(i + 1, routes.get(i).number(), "numbered 1..73 in order");
        }
        for (String changed : CHANGED.keySet()) {
            assertTrue(routes.stream().anyMatch(r -> r.key().equals(changed)), changed);
        }
    }

    @Test
    void everyRouteIsRegistered() {
        for (Route r : routes) {
            String path = r.concrete().replaceAll("\\?.*", "");
            assertNotNull(api.app().router().match(r.method(), path).handler(), r.number() + " " + r.key());
        }
        assertNotNull(api.app().router().match("POST", "/clientes/1/pontos/resgates").handler(),
                "new redemption route (D3 = A)");
    }

    @Test
    void anonymousIsRejectedOnlyOnProtectedRoutes() {
        for (Route r : routes) {
            Reply reply = call(ANONYMOUS, r);
            if (r.access().equals("pub") || r.access().equals("opt")) {
                assertNotEquals(401, reply.status(), r.number() + " " + r.key() + " " + reply.body());
                assertNotEquals(403, reply.status(), r.number() + " " + r.key() + " " + reply.body());
            } else {
                assertEquals(401, reply.status(), r.number() + " " + r.key() + " " + reply.body());
                assertEquals("Nao autenticado", reply.detail(), r.number() + " " + r.key());
            }
        }
    }

    @Test
    void clientsAreRejectedOnStaffAndAdminRoutes() {
        for (Route r : routes) {
            if (r.access().equals("func") || r.access().equals("adm")) {
                Reply reply = call(CLIENT, r);
                assertEquals(403, reply.status(), r.number() + " " + r.key() + " " + reply.body());
                assertEquals(r.access().equals("adm") ? "Acesso restrito a administradores"
                        : "Acesso restrito a funcionarios", reply.detail(), r.number() + " " + r.key());
            }
        }
    }

    @Test
    void staffIsRejectedOnAdminRoutes() {
        for (Route r : routes) {
            if (r.access().equals("adm")) {
                Reply reply = call(STAFF, r);
                assertEquals(403, reply.status(), r.number() + " " + r.key() + " " + reply.body());
                assertEquals("Acesso restrito a administradores", reply.detail(), r.number() + " " + r.key());
            }
        }
    }

    /**
     * Calls a route with an empty JSON object as body. Protected routes check the access before the
     * body, so no data is written; the public writes ({@code /auth/*}) answer 422 or 204.
     */
    private static Reply call(ApiHarness.As who, Route r) {
        String body = r.method().equals("GET") || r.method().equals("DELETE") ? null : "{}";
        return api.send(who, r.method(), r.concrete(), body);
    }
}
