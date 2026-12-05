package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;

/**
 * Half-open date-time interval {@code [start, end)}.
 *
 * <p>The bounds are also kept as seconds since 1970-01-01T00:00 ({@link #epochSecond}) so the
 * invariant is over {@code long}s (docs/jml-notes.md R7).
 */
public final class DateTimeInterval {

    private final /*@ spec_public @*/ LocalDateTime start;
    private final /*@ spec_public @*/ LocalDateTime end;
    private final /*@ spec_public @*/ long startSecond;
    private final /*@ spec_public @*/ long endSecond;

    //@ public invariant startSecond < endSecond;

    //@ public normal_behavior
    //@   requires start != null && end != null;
    //@   requires epochSecond(start) < epochSecond(end);
    //@   ensures this.start == start && this.end == end;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && end != null;
    //@   requires epochSecond(start) >= epochSecond(end);
    //@   signals_only IllegalArgumentException;
    public DateTimeInterval(LocalDateTime start, LocalDateTime end) {
        long s = epochSecond(start);
        long e = epochSecond(end);
        if (s >= e) {
            throw new IllegalArgumentException("end must be after start");
        }
        this.start = start;
        this.end = end;
        this.startSecond = s;
        this.endSecond = e;
    }

    /** Seconds since 1970-01-01T00:00 of a naive date-time (no time zone involved). */
    //@ public normal_behavior
    //@   requires t != null;
    //@   ensures \result == t.toLocalDate().toEpochDay() * 86400L + t.toLocalTime().toSecondOfDay();
    //@ pure
    public static long epochSecond(LocalDateTime t) {
        return t.toLocalDate().toEpochDay() * 86400L + t.toLocalTime().toSecondOfDay();
    }

    /**
     * Builds {@code [start, start + minutes)}. Adding the minutes may leave the range supported by
     * {@code java.time} ({@code DateTimeException}); the ESC cannot relate {@code plusMinutes} to
     * the seconds, so this contract admits the exceptions (R21).
     */
    //@ public behavior
    //@   requires start != null && minutes > 0 && minutes <= 1_000_000;
    //@   ensures \result.start == start;
    //@   signals_only IllegalArgumentException, java.time.DateTimeException;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && minutes <= 0;
    //@   signals_only IllegalArgumentException;
    public static DateTimeInterval ofMinutes(LocalDateTime start, int minutes) {
        if (minutes <= 0) {
            throw new IllegalArgumentException("duration must be positive");
        }
        return new DateTimeInterval(start, start.plusMinutes(minutes));
    }

    //@ public normal_behavior
    //@   ensures \result == start;
    //@ spec_pure
    public LocalDateTime start() {
        return start;
    }

    //@ public normal_behavior
    //@   ensures \result == end;
    //@ spec_pure
    public LocalDateTime end() {
        return end;
    }

    //@ requires other != null;
    //@ ensures \result == (start.isBefore(other.end) && other.start.isBefore(end));
    //@ ensures \result == other.overlaps(this);
    //@ pure
    public boolean overlaps(DateTimeInterval other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    //@ requires t != null;
    //@ ensures \result == (!t.isBefore(start) && t.isBefore(end));
    //@ pure
    public boolean contains(LocalDateTime t) {
        return !t.isBefore(start) && t.isBefore(end);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DateTimeInterval && start.equals(((DateTimeInterval) o).start)
                && end.equals(((DateTimeInterval) o).end);
    }

    // skipesc: value semantics conflict with Object.jml (theHashCode / modelString), R3.
    //@ skipesc
    @Override
    public int hashCode() {
        return 31 * start.hashCode() + end.hashCode();
    }

    //@ skipesc
    @Override
    public String toString() {
        return "[" + start + ", " + end + ")";
    }
}
