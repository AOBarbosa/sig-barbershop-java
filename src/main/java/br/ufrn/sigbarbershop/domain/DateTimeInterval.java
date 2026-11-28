package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;

/** Half-open date-time interval {@code [start, end)}. */
public final class DateTimeInterval {

    private final /*@ spec_public @*/ LocalDateTime start;
    private final /*@ spec_public @*/ LocalDateTime end;

    //@ public invariant start.isBefore(end);

    //@ public normal_behavior
    //@   requires start != null && end != null;
    //@   requires start.isBefore(end);
    //@   ensures this.start == start && this.end == end;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && end != null;
    //@   requires !start.isBefore(end);
    //@   signals_only IllegalArgumentException;
    public DateTimeInterval(LocalDateTime start, LocalDateTime end) {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("end must be after start");
        }
        this.start = start;
        this.end = end;
    }

    /** Builds {@code [start, start + minutes)}. */
    //@ public normal_behavior
    //@   requires start != null && minutes > 0 && minutes <= 1_000_000;
    //@   ensures \result.start == start;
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

    //@ ensures \result == start;
    //@ pure
    public LocalDateTime start() {
        return start;
    }

    //@ ensures \result == end;
    //@ pure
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

    @Override
    public int hashCode() {
        return 31 * start.hashCode() + end.hashCode();
    }

    @Override
    public String toString() {
        return "[" + start + ", " + end + ")";
    }
}
