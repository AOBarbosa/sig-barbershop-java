package br.ufrn.sigbarbershop.http.json;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * JSON serializer reproducing the FastAPI/Pydantic v2 formats (MIGRATION_PLAN §6).
 * Maps are written in iteration order, so pass a {@code LinkedHashMap} to control key order.
 *
 * <ul>
 *   <li>{@link BigDecimal}: string with exactly 2 decimals ({@code "35.00"}).</li>
 *   <li>{@link Double}/{@link Float}: Python-style number ({@code 40.0}, {@code 12.5}).</li>
 *   <li>{@link Integer}/{@link Long}: integer number.</li>
 *   <li>{@link LocalDate}, {@link LocalTime} (always with seconds), {@link LocalDateTime}: ISO strings.</li>
 *   <li>{@link Enum}: {@code name()}. {@code null}: explicit {@code null}.</li>
 * </ul>
 */
public final class JsonWriter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private JsonWriter() {
    }

    public static String write(/*@ nullable @*/ Object value) {
        StringBuilder sb = new StringBuilder();
        append(sb, value);
        return sb.toString();
    }

    private static void append(StringBuilder sb, /*@ nullable @*/ Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            quote(sb, (String) v);
        } else if (v instanceof Boolean) {
            sb.append(((Boolean) v).booleanValue() ? "true" : "false");
        } else if (v instanceof BigDecimal) {
            quote(sb, ((BigDecimal) v).setScale(2, RoundingMode.HALF_UP).toPlainString());
        } else if (v instanceof Double || v instanceof Float) {
            sb.append(pythonFloat(((Number) v).doubleValue()));
        } else if (v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte) {
            sb.append(((Number) v).longValue());
        } else if (v instanceof LocalDate) {
            quote(sb, v.toString());
        } else if (v instanceof LocalTime) {
            quote(sb, ((LocalTime) v).format(TIME));
        } else if (v instanceof LocalDateTime) {
            LocalDateTime dt = (LocalDateTime) v;
            quote(sb, dt.toLocalDate() + "T" + dt.toLocalTime().format(TIME));
        } else if (v instanceof Enum) {
            quote(sb, ((Enum<?>) v).name());
        } else if (v instanceof Map) {
            appendMap(sb, (Map<?, ?>) v);
        } else if (v instanceof List) {
            appendList(sb, (List<?>) v);
        } else {
            throw new IllegalArgumentException("Unsupported JSON type: " + v.getClass().getName());
        }
    }

    private static void appendMap(StringBuilder sb, Map<?, ?> map) {
        sb.append('{');
        Iterator<? extends Map.Entry<?, ?>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<?, ?> e = it.next();
            if (!(e.getKey() instanceof String)) {
                throw new IllegalArgumentException("JSON object keys must be strings");
            }
            quote(sb, (String) e.getKey());
            sb.append(':');
            append(sb, e.getValue());
            if (it.hasNext()) {
                sb.append(',');
            }
        }
        sb.append('}');
    }

    private static void appendList(StringBuilder sb, List<?> list) {
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            append(sb, list.get(i));
        }
        sb.append(']');
    }

    /** Python {@code repr(float)}-like: shortest round-trip digits, at least one decimal. */
    private static String pythonFloat(double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            throw new IllegalArgumentException("NaN/Infinity are not valid JSON");
        }
        BigDecimal bd = new BigDecimal(Double.toString(d));
        String s = bd.stripTrailingZeros().toPlainString();
        return s.indexOf('.') < 0 ? s + ".0" : s;
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}
