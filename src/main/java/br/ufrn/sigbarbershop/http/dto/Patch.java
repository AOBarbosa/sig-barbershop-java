package br.ufrn.sigbarbershop.http.dto;

import java.util.Objects;

/**
 * Tri-state field of a partial update (MIGRATION_PLAN §5.1): the field was <b>absent</b> from the
 * JSON, sent as <b>null</b>, or sent with a <b>value</b>. Pydantic's {@code exclude_unset=True}
 * only applies sent fields, and {@code "email": null} really writes NULL, so "absent" and "null"
 * must not be confused.
 *
 * @param <T> type of the value
 */
public final class Patch<T> {

    private static final Patch<?> ABSENT = new Patch<>(false, null);
    private static final Patch<?> NULL = new Patch<>(true, null);

    private final boolean sent;
    private final /*@ nullable @*/ T value;

    private Patch(boolean sent, /*@ nullable @*/ T value) {
        this.sent = sent;
        this.value = value;
    }

    /** Field not present in the JSON. */
    @SuppressWarnings("unchecked")
    public static <T> Patch<T> absent() {
        return (Patch<T>) ABSENT;
    }

    /** Field present with JSON {@code null}. */
    @SuppressWarnings("unchecked")
    public static <T> Patch<T> ofNull() {
        return (Patch<T>) NULL;
    }

    /** Field present with a value. */
    public static <T> Patch<T> of(T value) {
        return new Patch<>(true, Objects.requireNonNull(value));
    }

    /** True when the field was in the JSON (as null or as a value). */
    public boolean isSent() {
        return sent;
    }

    /** True when the field was sent as {@code null}. */
    public boolean isNull() {
        return sent && value == null;
    }

    /** True when the field was sent with a value. */
    public boolean hasValue() {
        return value != null;
    }

    /** The sent value, or {@code null} when absent or sent as null. */
    public /*@ nullable @*/ T value() {
        return value;
    }

    /** The new value to store: the sent one (possibly {@code null}) or {@code current} when absent. */
    public /*@ nullable @*/ T applyTo(/*@ nullable @*/ T current) {
        return sent ? value : current;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Patch<?> p && sent == p.sent && Objects.equals(value, p.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sent, value);
    }

    @Override
    public String toString() {
        return !sent ? "absent" : value == null ? "null" : "value(" + value + ")";
    }
}
