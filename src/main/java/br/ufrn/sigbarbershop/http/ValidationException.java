package br.ufrn.sigbarbershop.http;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Request validation failure, answered with 422 in the FastAPI/Pydantic error format. */
public final class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<Map<String, Object>> errors = new ArrayList<>();

    public ValidationException(String type, List<Object> loc, String msg, /*@ nullable @*/ Object input) {
        super(msg);
        add(type, loc, msg, input);
    }

    private void add(String type, List<Object> loc, String msg, /*@ nullable @*/ Object input) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("type", type);
        e.put("loc", loc);
        e.put("msg", msg);
        e.put("input", input);
        errors.add(e);
    }

    /** The {@code detail} array of the response body. */
    public List<Map<String, Object>> errors() {
        return errors;
    }
}
