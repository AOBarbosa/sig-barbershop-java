package br.ufrn.sigbarbershop.http;

import br.ufrn.sigbarbershop.http.json.JsonParseException;
import br.ufrn.sigbarbershop.http.json.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Parsed HTTP request handed to handlers. */
public final class Request {

    private final String method;
    private final String path;
    private final Map<String, String> pathParams;
    private final Map<String, String> query;
    private final Map<String, String> cookies;
    private final Map<String, List<String>> headers;
    private final byte[] body;

    public Request(String method, String path, Map<String, String> pathParams, Map<String, String> query,
            Map<String, String> cookies, Map<String, List<String>> headers, byte[] body) {
        this.method = method;
        this.path = path;
        this.pathParams = pathParams;
        this.query = query;
        this.cookies = cookies;
        this.headers = headers;
        this.body = body;
    }

    public String method() {
        return method;
    }

    public String path() {
        return path;
    }

    /** Path parameter parsed as int; invalid -> 422 like FastAPI. */
    public int intParam(String name) {
        String raw = pathParams.get(name);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new ValidationException("int_parsing", List.of("path", name),
                    "Input should be a valid integer, unable to parse string as an integer", raw);
        }
    }

    public /*@ nullable @*/ String query(String name) {
        return query.get(name);
    }

    /** Required query parameter; missing -> 422 like FastAPI. */
    public String requiredQuery(String name) {
        String v = query.get(name);
        if (v == null) {
            throw new ValidationException("missing", List.of("query", name), "Field required", null);
        }
        return v;
    }

    public /*@ nullable @*/ String cookie(String name) {
        return cookies.get(name);
    }

    /** First value of the header (case-insensitive), or null. */
    public /*@ nullable @*/ String header(String name) {
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name) && !e.getValue().isEmpty()) {
                return e.getValue().get(0);
            }
        }
        return null;
    }

    public byte[] rawBody() {
        return body.clone();
    }

    /** Body parsed as JSON; malformed -> 422 {@code json_invalid}. */
    public /*@ nullable @*/ Object jsonBody() {
        try {
            return JsonParser.parse(new String(body, StandardCharsets.UTF_8));
        } catch (JsonParseException e) {
            throw new ValidationException("json_invalid", List.of("body", e.position()),
                    "JSON decode error", null);
        }
    }
}
