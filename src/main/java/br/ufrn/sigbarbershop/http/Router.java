package br.ufrn.sigbarbershop.http;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Method + path router with {@code {name}} parameters. A trailing slash is accepted and ignored. */
public final class Router {

    private static final class Route {
        final String method;
        final String[] segments;
        final Handler handler;

        Route(String method, String[] segments, Handler handler) {
            this.method = method;
            this.segments = segments;
            this.handler = handler;
        }
    }

    /** Result of a lookup: a handler, or the allowed methods when only the method is wrong. */
    public static final class Match {
        private final /*@ nullable @*/ Handler handler;
        private final Map<String, String> params;
        private final Set<String> allowedMethods;

        Match(/*@ nullable @*/ Handler handler, Map<String, String> params, Set<String> allowedMethods) {
            this.handler = handler;
            this.params = params;
            this.allowedMethods = allowedMethods;
        }

        public /*@ nullable @*/ Handler handler() {
            return handler;
        }

        public Map<String, String> params() {
            return params;
        }

        /** Methods registered for the path (non-empty with null handler => 405; empty => 404). */
        public Set<String> allowedMethods() {
            return allowedMethods;
        }
    }

    private final List<Route> routes = new ArrayList<>();

    public Router add(String method, String pattern, Handler handler) {
        routes.add(new Route(method, split(pattern), handler));
        return this;
    }

    public Match match(String method, String path) {
        String[] parts = split(path);
        Set<String> allowed = new LinkedHashSet<>();
        for (Route r : routes) {
            Map<String, String> params = bind(r.segments, parts);
            if (params == null) {
                continue;
            }
            if (r.method.equals(method)) {
                return new Match(r.handler, params, Set.of(method));
            }
            allowed.add(r.method);
        }
        return new Match(null, Map.of(), allowed);
    }

    private static /*@ nullable @*/ Map<String, String> bind(String[] pattern, String[] parts) {
        if (pattern.length != parts.length) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            String p = pattern[i];
            if (p.length() > 2 && p.charAt(0) == '{' && p.charAt(p.length() - 1) == '}') {
                params.put(p.substring(1, p.length() - 1), parts[i]);
            } else if (!p.equals(parts[i])) {
                return null;
            }
        }
        return params;
    }

    private static String[] split(String path) {
        String trimmed = path;
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/", -1);
    }
}
