package br.ufrn.sigbarbershop.domain;

import java.time.LocalTime;

/**
 * Half-open time-of-day interval {@code [start, end)}; a range ending at 10:00 does not overlap one
 * starting at 10:00.
 *
 * <p>The bounds are also kept as seconds of the day so the invariant is over {@code int}s (the
 * prover cannot carry {@code isBefore} across field writes, docs/jml-notes.md R7).
 */
public final class TimeRange {

    private final /*@ spec_public @*/ LocalTime start;
    private final /*@ spec_public @*/ LocalTime end;
    private final /*@ spec_public @*/ int startSecond;
    private final /*@ spec_public @*/ int endSecond;

    //@ public invariant 0 <= startSecond && startSecond < endSecond && endSecond < 86400;

    //@ public normal_behavior
    //@   requires start != null && end != null;
    //@   requires start.toSecondOfDay() < end.toSecondOfDay();
    //@   ensures this.start == start && this.end == end;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && end != null;
    //@   requires start.toSecondOfDay() >= end.toSecondOfDay();
    //@   signals_only BusinessRuleException;
    public TimeRange(LocalTime start, LocalTime end) {
        int s = start.toSecondOfDay();
        int e = end.toSecondOfDay();
        if (s >= e) {
            throw new BusinessRuleException(DomainMessages.END_BEFORE_START);
        }
        this.start = start;
        this.end = end;
        this.startSecond = s;
        this.endSecond = e;
    }

    //@ public normal_behavior
    //@   ensures \result == start;
    //@ spec_pure
    public LocalTime start() {
        return start;
    }

    //@ public normal_behavior
    //@   ensures \result == end;
    //@ spec_pure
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
