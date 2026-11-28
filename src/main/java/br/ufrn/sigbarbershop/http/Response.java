package br.ufrn.sigbarbershop.http;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Response built by handlers. {@code body} is serialized with {@code JsonWriter}; null body means empty. */
public final class Response {

    private final int status;
    private final /*@ nullable @*/ Object body;
    private final Map<String, List<String>> headers = new LinkedHashMap<>();

    private Response(int status, /*@ nullable @*/ Object body) {
        this.status = status;
        this.body = body;
    }

    public static Response json(int status, /*@ nullable @*/ Object body) {
        return new Response(status, body);
    }

    public static Response ok(/*@ nullable @*/ Object body) {
        return new Response(200, body);
    }

    public static Response created(/*@ nullable @*/ Object body) {
        return new Response(201, body);
    }

    /** 204 with empty body. */
    public static Response noContent() {
        return new Response(204, null);
    }

    /** Adds a header value (use for repeated headers such as Set-Cookie). */
    public Response header(String name, String value) {
        headers.computeIfAbsent(name, k -> new ArrayList<>()).add(value);
        return this;
    }

    public int status() {
        return status;
    }

    public /*@ nullable @*/ Object body() {
        return body;
    }

    public Map<String, List<String>> headers() {
        return headers;
    }
}
