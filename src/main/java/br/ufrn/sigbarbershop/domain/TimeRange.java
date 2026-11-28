package br.ufrn.sigbarbershop.domain;

import java.time.LocalTime;

/** Half-open time-of-day interval {@code [start, end)}; a range ending at 10:00 does not overlap one starting at 10:00. */
public final class TimeRange {

    private final /*@ spec_public @*/ LocalTime start;
    private final /*@ spec_public @*/ LocalTime end;

    //@ public invariant start.isBefore(end);

    //@ public normal_behavior
    //@   requires start != null && end != null;
    //@   requires start.isBefore(end);
    //@   ensures this.start == start && this.end == end;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && end != null;
    //@   requires !start.isBefore(end);
    //@   signals_only BusinessRuleException;
    public TimeRange(LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) {
            throw new BusinessRuleException(DomainMessages.END_BEFORE_START);
        }
        this.start = start;
        this.end = end;
    }

    //@ ensures \result == start;
    //@ pure
    public LocalTime start() {
        return start;
    }

    //@ ensures \result == end;
    //@ pure
    public LocalTime end() {
        return end;
    }

    //@ requires other != null;
    //@ ensures \result == (start.isBefore(other.end) && other.start.isBefore(end));
    //@ ensures \result == other.overlaps(this);
    //@ pure
    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    //@ requires t != null;
    //@ ensures \result == (!t.isBefore(start) && t.isBefore(end));
    //@ pure
    public boolean contains(LocalTime t) {
        return !t.isBefore(start) && t.isBefore(end);
    }

    /** True when {@code other} lies entirely inside this range. */
    //@ requires other != null;
    //@ ensures \result == (!other.start.isBefore(start) && !other.end.isAfter(end));
    //@ pure
    public boolean contains(TimeRange other) {
        return !other.start.isBefore(start) && !other.end.isAfter(end);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TimeRange && start.equals(((TimeRange) o).start) && end.equals(((TimeRange) o).end);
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
