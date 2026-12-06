package br.ufrn.sigbarbershop.http;

import br.ufrn.sigbarbershop.domain.DomainException;
import br.ufrn.sigbarbershop.http.json.JsonWriter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * HTTP server on {@code com.sun.net.httpserver} with a fixed thread pool. Handles routing,
 * CORS with credentials, error mapping (FastAPI-compatible bodies) and empty 204 responses.
 */
public final class ApiServer {

    private static final Logger LOG = Logger.getLogger(ApiServer.class.getName());
    private static final String ALLOW_METHODS = "DELETE, GET, HEAD, OPTIONS, PATCH, POST, PUT";
    private static final int MAX_BODY_BYTES = 10 * 1024 * 1024;

    private final HttpServer server;
    private final ExecutorService executor;
    private final Router router;
    private final String allowedOrigin;

    public ApiServer(int port, String frontendUrl, Router router, int threads) throws IOException {
        this.router = router;
        this.allowedOrigin = frontendUrl;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.executor = Executors.newFixedThreadPool(threads);
        server.setExecutor(executor);
        server.createContext("/", this::dispatch);
    }

    public void start() {
        server.start();
    }

    /** Actual bound port (useful when started with port 0). */
    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    private void dispatch(HttpExchange ex) throws IOException {
        try {
            String origin = ex.getRequestHeaders().getFirst("Origin");
            String method = ex.getRequestMethod();
            if ("OPTIONS".equals(method) && origin != null
                    && ex.getRequestHeaders().getFirst("Access-Control-Request-Method") != null) {
                preflight(ex, origin);
                return;
            }
            Response response = route(ex, method);
            if (origin != null && origin.equals(allowedOrigin)) {
                response.header("Access-Control-Allow-Origin", origin);
                response.header("Access-Control-Allow-Credentials", "true");
                response.header("Vary", "Origin");
            }
            write(ex, response, method);
        } catch (RuntimeException | IOException e) {
            LOG.log(Level.SEVERE, "Unhandled error", e);
            try {
                write(ex, Response.json(500, detail("Internal Server Error")), ex.getRequestMethod());
            } catch (IOException | RuntimeException ignored) {
                ex.close();
            }
        } finally {
            ex.close();
        }
    }

    private Response route(HttpExchange ex, String method) {
        try {
            String path = ex.getRequestURI().getRawPath();
            Router.Match m = router.match(method, path);
            if (m.handler() == null) {
                if (m.allowedMethods().isEmpty()) {
                    return Response.json(404, detail("Not Found"));
                }
                return Response.json(405, detail("Method Not Allowed"))
                        .header("Allow", String.join(", ", m.allowedMethods()));
            }
            Request req = new Request(method, path, m.params(), query(ex), cookies(ex),
                    ex.getRequestHeaders(), readBody(ex));
            return m.handler().handle(req);
        } catch (ValidationException e) {
            return Response.json(422, detailList(e));
        } catch (DomainException e) {
            return Response.json(e.status(), detail(e.detail()));
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Handler failed", e);
            return Response.json(500, detail("Internal Server Error"));
        }
    }

    private void preflight(HttpExchange ex, String origin) throws IOException {
        if (!origin.equals(allowedOrigin)) {
            byte[] msg = "Disallowed CORS origin".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(400, msg.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(msg);
            }
            return;
        }
        var h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", origin);
        h.set("Access-Control-Allow-Credentials", "true");
        h.set("Access-Control-Allow-Methods", ALLOW_METHODS);
        h.set("Access-Control-Max-Age", "600");
        String requested = ex.getRequestHeaders().getFirst("Access-Control-Request-Headers");
        if (requested != null) {
            h.set("Access-Control-Allow-Headers", requested);
        }
        h.set("Vary", "Origin");
        h.set("Content-Type", "text/plain; charset=utf-8");
        byte[] ok = "OK".getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(200, ok.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(ok);
        }
    }

    private static void write(HttpExchange ex, Response r, String method) throws IOException {
        for (Map.Entry<String, List<String>> e : r.headers().entrySet()) {
            for (String v : e.getValue()) {
                ex.getResponseHeaders().add(e.getKey(), v);
            }
        }
        if (r.status() == 204 || r.body() == null) {
            ex.sendResponseHeaders(r.status(), -1);
            return;
        }
        byte[] bytes = JsonWriter.write(r.body()).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        if ("HEAD".equals(method)) {
            ex.getResponseHeaders().set("Content-Length", Integer.toString(bytes.length));
            ex.sendResponseHeaders(r.status(), -1);
            return;
        }
        ex.sendResponseHeaders(r.status(), bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, Object> detail(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("detail", message);
        return m;
    }

    private static Map<String, Object> detailList(ValidationException e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("detail", e.errors());
        return m;
    }

    private static byte[] readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] data = in.readNBytes(MAX_BODY_BYTES + 1);
            if (data.length > MAX_BODY_BYTES) {
                throw new ValidationException("too_large", List.of("body"), "Request body too large", null);
            }
            return data;
        }
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> q = new LinkedHashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return q;
        }
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            String k = i < 0 ? pair : pair.substring(0, i);
            String v = i < 0 ? "" : pair.substring(i + 1);
            q.putIfAbsent(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return q;
    }

    /**
     * Cookie value up to the first whitespace. A value never contains whitespace (RFC 6265,
     * {@code cookie-octet}); the JDK server glues a following header written without a space after
     * the colon (e.g. {@code Content-Type:application/json}) onto the Cookie line, and the token
     * would then fail to verify.
     */
    static String cookieValue(String raw) {
        String value = raw.trim();
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return value.substring(0, i);
            }
        }
        return value;
    }

    private static Map<String, String> cookies(HttpExchange ex) {
        Map<String, String> c = new LinkedHashMap<>();
        List<String> headers = ex.getRequestHeaders().get("Cookie");
        if (headers == null) {
            return c;
        }
        for (String header : headers) {
            for (String part : header.split(";")) {
                int i = part.indexOf('=');
                if (i > 0) {
                    c.putIfAbsent(part.substring(0, i).trim(), cookieValue(part.substring(i + 1)));
                }
            }
        }
        return c;
    }
}
