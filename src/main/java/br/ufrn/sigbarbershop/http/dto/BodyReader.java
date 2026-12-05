package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.http.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a JSON object body field by field the way Pydantic v2 (lax mode) validates a model, and
 * collects <b>every</b> error before failing, in the FastAPI 422 format
 * {@code {"detail":[{type, loc, msg, input}]}} (MIGRATION_PLAN §5.1 and §6).
 *
 * <p>Usage: one reader per request; call the field methods; call {@link #finish()} at the end. A
 * field method that finds an error records it and returns a placeholder ({@code null}, 0,
 * {@code false}), which is never used because {@code finish()} then throws.
 *
 * <p>Lax coercions reproduced: integers from {@code "5"} and {@code 5.0}; booleans from
 * {@code true/false}, {@code 0/1} and the strings {@code "true"}, {@code "1"}, {@code "yes"},
 * {@code "on"}, ...; decimals from numbers or strings; dates {@code YYYY-MM-DD}; times
 * {@code HH:MM[:SS[.f]]}; date-times {@code YYYY-MM-DD[T| ]HH:MM[:SS[.f]][Z|±HH:MM]} or a date
 * alone. A time-zone suffix is accepted and dropped (the API is naive, like the original).
 */
public final class BodyReader {

    /** Upper bound for {@code int} constraints. */
    public enum Bound { NONE, GT0, GE0 }

    private static final Pattern DATE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern TIME = Pattern.compile("(\\d{2}):(\\d{2})(?::(\\d{2})(?:\\.(\\d{1,6}))?)?");
    private static final Pattern DATE_TIME = Pattern.compile(
            "(\\d{4}-\\d{2}-\\d{2})(?:[Tt ](\\d{2}:\\d{2}(?::\\d{2}(?:\\.\\d{1,6})?)?)(Z|z|[+-]\\d{2}:?\\d{2})?)?");
    private static final Set<String> TRUE_WORDS = Set.of("1", "on", "t", "true", "y", "yes");
    private static final Set<String> FALSE_WORDS = Set.of("0", "off", "f", "false", "n", "no");

    private final /*@ nullable @*/ Map<String, Object> body;
    private final /*@ nullable @*/ Object rawBody;
    private final List<Map<String, Object>> errors = new ArrayList<>();

    /** {@code jsonBody}: the parsed JSON (a {@code Map} for a valid object body). */
    @SuppressWarnings("unchecked")
    public BodyReader(/*@ nullable @*/ Object jsonBody) {
        this.rawBody = jsonBody;
        if (jsonBody == null) {
            this.body = null;
            error("missing", List.of("body"), "Field required", null);
        } else if (jsonBody instanceof Map<?, ?> map) {
            this.body = (Map<String, Object>) map;
        } else {
            this.body = null;
            error("model_attributes_type", List.of("body"),
                    "Input should be a valid dictionary or object to extract fields from", jsonBody);
        }
    }

    /** True when the body is an object (field methods are then meaningful). */
    public boolean isObject() {
        return body != null;
    }

    /** Throws the collected errors as a 422, if any. */
    public void finish() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    /** {@code extra="forbid"}: one {@code extra_forbidden} error per unknown key. */
    public void forbidExtra(Set<String> allowed) {
        if (body == null) {
            return;
        }
        for (Map.Entry<String, Object> e : body.entrySet()) {
            if (!allowed.contains(e.getKey())) {
                error("extra_forbidden", loc(e.getKey()), "Extra inputs are not permitted", e.getValue());
            }
        }
    }

    /** Model-level error (Pydantic {@code model_validator}), located at {@code ["body"]}. */
    public void modelError(String message) {
        error("value_error", List.of("body"), "Value error, " + message, rawBody);
    }

    // ---------------------------------------------------------------- strings

    public String requiredString(String key, int min, int max) {
        if (!present(key)) {
            missing(key);
            return "";
        }
        String s = string(key, min, max);
        return s == null ? "" : s;
    }

    /** {@code str | None = None}: absent or null give {@code null}. */
    public /*@ nullable @*/ String optionalString(String key, int min, int max) {
        return present(key) && raw(key) != null ? string(key, min, max) : null;
    }

    public Patch<String> patchString(String key, int min, int max) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        String s = string(key, min, max);
        return s == null ? Patch.absent() : Patch.of(s);
    }

    private /*@ nullable @*/ String string(String key, int min, int max) {
        Object v = raw(key);
        if (!(v instanceof String s)) {
            error("string_type", loc(key), "Input should be a valid string", v);
            return null;
        }
        int length = s.codePointCount(0, s.length());
        if (length < min) {
            error("string_too_short", loc(key),
                    "String should have at least " + min + (min == 1 ? " character" : " characters"), v);
            return null;
        }
        if (length > max) {
            error("string_too_long", loc(key),
                    "String should have at most " + max + (max == 1 ? " character" : " characters"), v);
            return null;
        }
        return s;
    }

    // ---------------------------------------------------------------- integers

    public int requiredInt(String key, Bound bound) {
        if (!present(key)) {
            missing(key);
            return 0;
        }
        Integer i = integer(key, bound);
        return i == null ? 0 : i;
    }

    /** {@code int = default}: absent gives the default; {@code null} is an error ({@code int_type}). */
    public int intOrDefault(String key, Bound bound, int defaultValue) {
        if (!present(key)) {
            return defaultValue;
        }
        Integer i = integer(key, bound);
        return i == null ? defaultValue : i;
    }

    /** {@code int | None = None}: absent or null give {@code null}. */
    public /*@ nullable @*/ Integer optionalInt(String key, Bound bound) {
        return present(key) && raw(key) != null ? integer(key, bound) : null;
    }

    public Patch<Integer> patchInt(String key, Bound bound) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        Integer i = integer(key, bound);
        return i == null ? Patch.absent() : Patch.of(i);
    }

    private /*@ nullable @*/ Integer integer(String key, Bound bound) {
        Object v = raw(key);
        Long n = null;
        if (v instanceof Long l) {
            n = l;
        } else if (v instanceof BigDecimal d) {
            if (d.stripTrailingZeros().scale() > 0) {
                error("int_from_float", loc(key), "Input should be a valid integer, got a number with a fractional part", v);
                return null;
            }
            try {
                n = d.longValueExact();
            } catch (ArithmeticException e) {
                n = null;
            }
        } else if (v instanceof String s) {
            try {
                n = Long.parseLong(s.strip());
            } catch (NumberFormatException e) {
                error("int_parsing", loc(key), "Input should be a valid integer, unable to parse string as an integer", v);
                return null;
            }
        } else {
            error("int_type", loc(key), "Input should be a valid integer", v);
            return null;
        }
        if (n == null || n < Integer.MIN_VALUE || n > Integer.MAX_VALUE) {
            error("int_parsing", loc(key), "Input should be a valid integer, unable to parse string as an integer", v);
            return null;
        }
        if (bound == Bound.GT0 && n <= 0) {
            error("greater_than", loc(key), "Input should be greater than 0", v);
            return null;
        }
        if (bound == Bound.GE0 && n < 0) {
            error("greater_than_equal", loc(key), "Input should be greater than or equal to 0", v);
            return null;
        }
        return n.intValue();
    }

    // ---------------------------------------------------------------- booleans

    /** {@code bool = default}. */
    public boolean boolOrDefault(String key, boolean defaultValue) {
        if (!present(key)) {
            return defaultValue;
        }
        Boolean b = bool(key);
        return b == null ? defaultValue : b;
    }

    public Patch<Boolean> patchBool(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        Boolean b = bool(key);
        return b == null ? Patch.absent() : Patch.of(b);
    }

    private /*@ nullable @*/ Boolean bool(String key) {
        Object v = raw(key);
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Long l && (l == 0 || l == 1)) {
            return l == 1;
        }
        if (v instanceof String s) {
            String w = s.strip().toLowerCase(Locale.ROOT);
            if (TRUE_WORDS.contains(w)) {
                return true;
            }
            if (FALSE_WORDS.contains(w)) {
                return false;
            }
            error("bool_parsing", loc(key), "Input should be a valid boolean, unable to interpret input", v);
            return null;
        }
        if (v instanceof Long || v instanceof BigDecimal) {
            error("bool_parsing", loc(key), "Input should be a valid boolean, unable to interpret input", v);
            return null;
        }
        error("bool_type", loc(key), "Input should be a valid boolean", v);
        return null;
    }

    // ---------------------------------------------------------------- money / decimals

    /**
     * {@code Decimal = Field(ge=0)} stored in {@code DECIMAL(10,2)}: more than two decimals are
     * rounded half-up, as MySQL does on insert.
     */
    public Money requiredMoney(String key) {
        if (!present(key)) {
            missing(key);
            return Money.zero();
        }
        Money m = money(key, false);
        return m == null ? Money.zero() : m;
    }

    public Patch<Money> patchMoney(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        Money m = money(key, false);
        return m == null ? Patch.absent() : Patch.of(m);
    }

    /** {@code Decimal = Field(default=0, ge=0, max_digits=10, decimal_places=2)} (the sale discount). */
    public Money strictMoneyOrZero(String key) {
        if (!present(key)) {
            return Money.zero();
        }
        Money m = money(key, true);
        return m == null ? Money.zero() : m;
    }

    private /*@ nullable @*/ Money money(String key, boolean strictPlaces) {
        BigDecimal d = decimal(key);
        if (d == null) {
            return null;
        }
        Object v = raw(key);
        if (d.signum() < 0) {
            error("greater_than_equal", loc(key), "Input should be greater than or equal to 0", v);
            return null;
        }
        BigDecimal normalized = d.stripTrailingZeros();
        if (strictPlaces && normalized.scale() > 2) {
            error("decimal_max_places", loc(key), "Decimal input should have no more than 2 decimal places", v);
            return null;
        }
        BigDecimal cents = d.setScale(2, RoundingMode.HALF_UP).movePointRight(2);
        if (cents.compareTo(BigDecimal.valueOf(Money.MAX_CENTS)) > 0) {
            error("decimal_max_digits", loc(key), "Decimal input should have no more than 10 digits in total", v);
            return null;
        }
        return Money.ofCents(cents.longValueExact());
    }

    private /*@ nullable @*/ BigDecimal decimal(String key) {
        Object v = raw(key);
        if (v instanceof Long l) {
            return BigDecimal.valueOf(l);
        }
        if (v instanceof BigDecimal d) {
            return d;
        }
        if (v instanceof String s) {
            try {
                return new BigDecimal(s.strip());
            } catch (NumberFormatException e) {
                error("decimal_parsing", loc(key), "Input should be a valid decimal", v);
                return null;
            }
        }
        error("decimal_type", loc(key), "Decimal input should be an integer, float, string or Decimal object", v);
        return null;
    }

    // ---------------------------------------------------------------- commission (float)

    /**
     * {@code comissao_percentual: float | None}, stored in {@code DECIMAL(5,2)}: rounded half-up to
     * two places; must be within 0..999.99 (the original accepted negatives; documented divergence).
     */
    public /*@ nullable @*/ Percentage optionalPercentage(String key) {
        return present(key) && raw(key) != null ? percentage(key) : null;
    }

    public Patch<Percentage> patchPercentage(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        Percentage p = percentage(key);
        return p == null ? Patch.absent() : Patch.of(p);
    }

    private /*@ nullable @*/ Percentage percentage(String key) {
        Object v = raw(key);
        BigDecimal d;
        if (v instanceof Long l) {
            d = BigDecimal.valueOf(l);
        } else if (v instanceof BigDecimal b) {
            d = b;
        } else if (v instanceof String s) {
            try {
                d = new BigDecimal(s.strip());
            } catch (NumberFormatException e) {
                error("float_parsing", loc(key), "Input should be a valid number, unable to parse string as a number", v);
                return null;
            }
        } else {
            error("float_type", loc(key), "Input should be a valid number", v);
            return null;
        }
        if (d.signum() < 0) {
            error("greater_than_equal", loc(key), "Input should be greater than or equal to 0", v);
            return null;
        }
        BigDecimal hundredths = d.setScale(2, RoundingMode.HALF_UP).movePointRight(2);
        if (hundredths.compareTo(BigDecimal.valueOf(Percentage.MAX_HUNDREDTHS)) > 0) {
            error("less_than_equal", loc(key), "Input should be less than or equal to 999.99", v);
            return null;
        }
        return Percentage.ofHundredths(hundredths.longValueExact());
    }

    // ---------------------------------------------------------------- dates and times

    public /*@ nullable @*/ LocalDate optionalDate(String key) {
        return present(key) && raw(key) != null ? date(key) : null;
    }

    public Patch<LocalDate> patchDate(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        LocalDate d = date(key);
        return d == null ? Patch.absent() : Patch.of(d);
    }

    private /*@ nullable @*/ LocalDate date(String key) {
        Object v = raw(key);
        if (!(v instanceof String s)) {
            error("date_type", loc(key), "Input should be a valid date", v);
            return null;
        }
        if (DATE.matcher(s).matches()) {
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                // falls through to the error
            }
        }
        error("date_from_datetime_parsing", loc(key), "Input should be a valid date in the format YYYY-MM-DD", v);
        return null;
    }

    public LocalTime requiredTime(String key) {
        if (!present(key)) {
            missing(key);
            return LocalTime.MIDNIGHT;
        }
        LocalTime t = time(key);
        return t == null ? LocalTime.MIDNIGHT : t;
    }

    public Patch<LocalTime> patchTime(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        LocalTime t = time(key);
        return t == null ? Patch.absent() : Patch.of(t);
    }

    private /*@ nullable @*/ LocalTime time(String key) {
        Object v = raw(key);
        if (!(v instanceof String s)) {
            error("time_type", loc(key), "Input should be a valid time", v);
            return null;
        }
        LocalTime t = parseTime(s);
        if (t == null) {
            error("time_parsing", loc(key), "Input should be in a valid time format", v);
        }
        return t;
    }

    public LocalDateTime requiredDateTime(String key) {
        if (!present(key)) {
            missing(key);
            return LocalDateTime.MIN;
        }
        LocalDateTime t = dateTime(key);
        return t == null ? LocalDateTime.MIN : t;
    }

    public /*@ nullable @*/ LocalDateTime optionalDateTime(String key) {
        return present(key) && raw(key) != null ? dateTime(key) : null;
    }

    public Patch<LocalDateTime> patchDateTime(String key) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        LocalDateTime t = dateTime(key);
        return t == null ? Patch.absent() : Patch.of(t);
    }

    private /*@ nullable @*/ LocalDateTime dateTime(String key) {
        Object v = raw(key);
        if (!(v instanceof String s)) {
            error("datetime_type", loc(key), "Input should be a valid datetime", v);
            return null;
        }
        Matcher m = DATE_TIME.matcher(s.strip());
        if (m.matches()) {
            try {
                LocalDate d = LocalDate.parse(m.group(1));
                LocalTime t = m.group(2) == null ? LocalTime.MIDNIGHT : parseTime(m.group(2));
                if (t != null) {
                    return LocalDateTime.of(d, t);
                }
            } catch (DateTimeParseException e) {
                // falls through to the error
            }
        }
        error("datetime_from_date_parsing", loc(key), "Input should be a valid datetime or date", v);
        return null;
    }

    private static /*@ nullable @*/ LocalTime parseTime(String s) {
        Matcher m = TIME.matcher(s.strip());
        if (!m.matches()) {
            return null;
        }
        int h = Integer.parseInt(m.group(1));
        int min = Integer.parseInt(m.group(2));
        int sec = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
        int nanos = m.group(4) == null ? 0 : Integer.parseInt((m.group(4) + "000000").substring(0, 6)) * 1000;
        if (h > 23 || min > 59 || sec > 59) {
            return null;
        }
        return LocalTime.of(h, min, sec, nanos);
    }

    // ---------------------------------------------------------------- enums

    /** {@code Literal[...]} / {@code Enum}: the value must be one of the constant names. */
    public <E extends Enum<E>> /*@ nullable @*/ E requiredEnum(String key, Class<E> type) {
        if (!present(key)) {
            missing(key);
            return null;
        }
        return enumValue(key, type);
    }

    public <E extends Enum<E>> E enumOrDefault(String key, Class<E> type, E defaultValue) {
        if (!present(key)) {
            return defaultValue;
        }
        E e = enumValue(key, type);
        return e == null ? defaultValue : e;
    }

    public <E extends Enum<E>> Patch<E> patchEnum(String key, Class<E> type) {
        if (!present(key)) {
            return Patch.absent();
        }
        if (raw(key) == null) {
            return Patch.ofNull();
        }
        E e = enumValue(key, type);
        return e == null ? Patch.absent() : Patch.of(e);
    }

    private <E extends Enum<E>> /*@ nullable @*/ E enumValue(String key, Class<E> type) {
        Object v = raw(key);
        if (v instanceof String s) {
            for (E c : type.getEnumConstants()) {
                if (c.name().equals(s)) {
                    return c;
                }
            }
        }
        error("literal_error", loc(key), "Input should be " + expected(type), v);
        return null;
    }

    /** {@code 'A', 'B' or 'C'}, as Pydantic lists the allowed values. */
    static <E extends Enum<E>> String expected(Class<E> type) {
        E[] all = type.getEnumConstants();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < all.length; i++) {
            if (i > 0) {
                sb.append(i == all.length - 1 ? " or " : ", ");
            }
            sb.append('\'').append(all[i].name()).append('\'');
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- helpers

    private boolean present(String key) {
        return body != null && body.containsKey(key);
    }

    private /*@ nullable @*/ Object raw(String key) {
        return body == null ? null : body.get(key);
    }

    private void missing(String key) {
        if (body != null) {
            error("missing", loc(key), "Field required", body);
        }
    }

    private static List<Object> loc(String key) {
        return List.of("body", key);
    }

    private void error(String type, List<Object> loc, String msg, /*@ nullable @*/ Object input) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("type", type);
        e.put("loc", loc);
        e.put("msg", msg);
        e.put("input", input);
        errors.add(e);
    }
}
