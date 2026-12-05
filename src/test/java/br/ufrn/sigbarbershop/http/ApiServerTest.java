package br.ufrn.sigbarbershop.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ApiServerTest {

    private static final String FRONT = "http://localhost:3000";
    private static ApiServer server;
    private static String base;
    private static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws Exception {
        Router router = new Router()
                .add("GET", "/ping", r -> Response.ok(Map.of("ok", true)))
                .add("GET", "/items/{id}", r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.intParam("id"));
                    m.put("nada", null);
                    return Response.ok(m);
                })
                .add("DELETE", "/items/{id}", r -> Response.noContent())
                .add("GET", "/missing", r -> {
                    throw new NotFoundException("Cliente nao encontrado");
                })
                .add("POST", "/conflict", r -> {
                    throw new ConflictException("CPF ja cadastrado");
                })
                .add("GET", "/boom", r -> {
                    throw new IllegalStateException("secret internals");
                })
                .add("GET", "/q", r -> Response.ok(Map.of("inicio", r.requiredQuery("inicio"))))
                .add("POST", "/echo", r -> Response.created(r.jsonBody()))
                .add("GET", "/cookie", r -> Response.ok(Map.of("c", String.valueOf(r.cookie("access_token")))));
        server = new ApiServer(0, FRONT, router, 4);
        server.start();
        base = "http://localhost:" + server.port();
    }

    @AfterAll
    static void stop() {
        server.stop();
    }

    private static HttpResponse<String> send(String method, String path, String body, String... headers)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        for (int i = 0; i < headers.length; i += 2) {
            b.header(headers[i], headers[i + 1]);
        }
        return client.send(b.build(), BodyHandlers.ofString());
    }

    @Test
    void routesAndSerializes() throws Exception {
        HttpResponse<String> r = send("GET", "/items/42", null);
        assertEquals(200, r.statusCode());
        assertEquals("{\"id\":42,\"nada\":null}", r.body());
        assertEquals("application/json", r.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    void trailingSlashIsAccepted() throws Exception {
        assertEquals(200, send("GET", "/items/7/", null).statusCode());
        assertEquals(200, send("GET", "/ping/", null).statusCode());
    }

    @Test
    void invalidIntegerParamIs422InPydanticFormat() throws Exception {
        HttpResponse<String> r = send("GET", "/items/abc", null);
        assertEquals(422, r.statusCode());
        assertEquals("{\"detail\":[{\"type\":\"int_parsing\",\"loc\":[\"path\",\"id\"],"
                + "\"msg\":\"Input should be a valid integer, unable to parse string as an integer\","
                + "\"input\":\"abc\"}]}", r.body());
    }

    @Test
    void unknownRouteIs404AndWrongMethodIs405() throws Exception {
        HttpResponse<String> nf = send("GET", "/nope", null);
        assertEquals(404, nf.statusCode());
        assertEquals("{\"detail\":\"Not Found\"}", nf.body());
        HttpResponse<String> na = send("PUT", "/items/1", "{}");
        assertEquals(405, na.statusCode());
        assertEquals("{\"detail\":\"Method Not Allowed\"}", na.body());
        String allow = na.headers().firstValue("Allow").orElse("");
        assertTrue(allow.contains("GET") && allow.contains("DELETE"));
    }

    @Test
    void domainExceptionsMapToStatusAndDetail() throws Exception {
        HttpResponse<String> a = send("GET", "/missing", null);
        assertEquals(404, a.statusCode());
        assertEquals("{\"detail\":\"Cliente nao encontrado\"}", a.body());
        HttpResponse<String> b = send("POST", "/conflict", "{}");
        assertEquals(409, b.statusCode());
        assertEquals("{\"detail\":\"CPF ja cadastrado\"}", b.body());
    }

    @Test
    void unexpectedErrorIsGeneric500() throws Exception {
        HttpResponse<String> r = send("GET", "/boom", null);
        assertEquals(500, r.statusCode());
        assertEquals("{\"detail\":\"Internal Server Error\"}", r.body());
        assertFalse(r.body().contains("secret"));
    }

    @Test
    void noContentHasEmptyBody() throws Exception {
        HttpResponse<String> r = send("DELETE", "/items/1", null);
        assertEquals(204, r.statusCode());
        assertEquals("", r.body());
    }

    @Test
    void requiredQueryMissingIs422() throws Exception {
        HttpResponse<String> r = send("GET", "/q", null);
        assertEquals(422, r.statusCode());
        assertTrue(r.body().contains("\"type\":\"missing\""));
        assertTrue(r.body().contains("\"loc\":[\"query\",\"inicio\"]"));
        assertEquals("{\"inicio\":\"2026-06-10T09:00:00\"}",
                send("GET", "/q?inicio=2026-06-10T09:00:00", null).body());
    }

    @Test
    void jsonBodyAndInvalidJson() throws Exception {
        HttpResponse<String> ok = send("POST", "/echo", "{\"a\":[1,2],\"b\":null}");
        assertEquals(201, ok.statusCode());
        assertEquals("{\"a\":[1,2],\"b\":null}", ok.body());
        HttpResponse<String> bad = send("POST", "/echo", "{oops");
        assertEquals(422, bad.statusCode());
        assertTrue(bad.body().contains("json_invalid"));
    }

    @Test
    void cookiesAreParsed() throws Exception {
        assertEquals("{\"c\":\"tok123\"}", send("GET", "/cookie", null, "Cookie", "x=1; access_token=tok123").body());
        assertEquals("{\"c\":\"null\"}", send("GET", "/cookie", null).body());
    }

    @Test
    void corsHeadersForAllowedOriginOnly() throws Exception {
        HttpResponse<String> r = send("GET", "/ping", null, "Origin", FRONT);
        assertEquals(FRONT, r.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
        assertEquals("true", r.headers().firstValue("Access-Control-Allow-Credentials").orElse(null));
        assertEquals("Origin", r.headers().firstValue("Vary").orElse(null));
        HttpResponse<String> other = send("GET", "/ping", null, "Origin", "http://evil.example");
        assertTrue(other.headers().firstValue("Access-Control-Allow-Origin").isEmpty());
        // CORS headers also on error responses.
        HttpResponse<String> err = send("GET", "/missing", null, "Origin", FRONT);
        assertEquals(FRONT, err.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    }

    @Test
    void preflight() throws Exception {
        HttpResponse<String> r = send("OPTIONS", "/items/1", null, "Origin", FRONT,
                "Access-Control-Request-Method", "PUT", "Access-Control-Request-Headers", "content-type");
        assertEquals(200, r.statusCode());
        assertEquals("OK", r.body());
        assertEquals(FRONT, r.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
        assertEquals("true", r.headers().firstValue("Access-Control-Allow-Credentials").orElse(null));
        assertEquals("DELETE, GET, HEAD, OPTIONS, PATCH, POST, PUT",
                r.headers().firstValue("Access-Control-Allow-Methods").orElse(null));
        assertEquals("content-type", r.headers().firstValue("Access-Control-Allow-Headers").orElse(null));
        assertEquals("600", r.headers().firstValue("Access-Control-Max-Age").orElse(null));

        HttpResponse<String> bad = send("OPTIONS", "/items/1", null, "Origin", "http://evil.example",
                "Access-Control-Request-Method", "PUT");
        assertEquals(400, bad.statusCode());
        assertEquals("Disallowed CORS origin", bad.body());
    }

    @Test
    void cookieValueStopsAtWhitespace() {
        // The JDK server glues "Content-Type:application/json" (no space) onto the Cookie line.
        assertEquals("abc.def", ApiServer.cookieValue(" abc.def Content-Type:application/json"));
        assertEquals("abc.def", ApiServer.cookieValue("abc.def"));
        assertEquals("\"\"", ApiServer.cookieValue("\"\""));
    }
}
