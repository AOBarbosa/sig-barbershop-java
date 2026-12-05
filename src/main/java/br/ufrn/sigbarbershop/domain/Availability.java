package br.ufrn.sigbarbershop.domain;

import java.time.LocalTime;

/**
 * Weekly availability of a barber ({@code DISPONIBILIDADE}): a day of the week and a half-open
 * time-of-day range {@code [hora_inicio, hora_fim)}. Immutable; the id belongs to the repository.
 *
 * <p>The times are kept as seconds of the day ({@code int}) so the invariants and the policy
 * predicates are over primitives (docs/jml-notes.md, R7/R14); {@link #of} and the
 * {@link LocalTime} accessors are the boundary with {@code java.time}.
 */
public final class Availability {

    /** Seconds in a day; {@code LocalTime} goes up to {@code SECONDS_PER_DAY - 1}. */
    public static final int SECONDS_PER_DAY = 86_400;

    /** Database id; {@code 0} while the object has not been saved. Set once by the repository. */
    private /*@ spec_public @*/ int id;

    private final /*@ spec_public @*/ int barberId;
    private final /*@ spec_public @*/ DayOfWeekPt day;
    private final /*@ spec_public @*/ int startSecond;
    private final /*@ spec_public @*/ int endSecond;
    private final /*@ spec_public @*/ boolean active;

    //@ public invariant id >= 0;
    //@ public constraint \old(id) != 0 ==> id == \old(id);
    //@ public invariant barberId > 0;
    //@ public invariant 0 <= startSecond && startSecond < endSecond && endSecond < SECONDS_PER_DAY;

    /** Times as seconds of the day; {@code hora_fim <= hora_inicio}: 422 "hora_fim deve ser posterior a hora_inicio". */
    //@ public normal_behavior
    //@   requires day != null && barberId > 0;
    //@   requires 0 <= startSecond && startSecond < SECONDS_PER_DAY;
    //@   requires 0 <= endSecond && endSecond < SECONDS_PER_DAY;
    //@   requires startSecond < endSecond;
    //@   ensures this.barberId == barberId && this.day == day && this.active == active;
    //@   ensures this.startSecond == startSecond && this.endSecond == endSecond;
    //@ also
    //@ public exceptional_behavior
    //@   requires day != null && barberId > 0;
    //@   requires 0 <= startSecond && startSecond < SECONDS_PER_DAY;
    //@   requires 0 <= endSecond && endSecond < SECONDS_PER_DAY;
    //@   requires startSecond >= endSecond;
    //@   signals_only BusinessRuleException;
    //@ also
    //@ public exceptional_behavior
    //@   requires day != null;
    //@   requires barberId <= 0 || startSecond < 0 || startSecond >= SECONDS_PER_DAY
    //@            || endSecond < 0 || endSecond >= SECONDS_PER_DAY;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Availability(int barberId, DayOfWeekPt day, int startSecond, int endSecond, boolean active) {
        if (barberId <= 0) {
            throw new IllegalArgumentException("barberId must be > 0");
        }
        if (startSecond < 0 || startSecond >= SECONDS_PER_DAY || endSecond < 0 || endSecond >= SECONDS_PER_DAY) {
            throw new IllegalArgumentException("time out of range");
        }
        if (startSecond >= endSecond) {
            throw new BusinessRuleException(DomainMessages.END_BEFORE_START);
        }
        this.barberId = barberId;
        this.day = day;
        this.startSecond = startSecond;
        this.endSecond = endSecond;
        this.active = active;
    }

    /** Builds from {@link LocalTime}s (sub-second precision is dropped, like the {@code TIME} column). */
    // skipesc: java.time boundary (docs/jml-notes.md, R14); covered by tests.
    //@ public behavior
    //@   requires day != null && start != null && end != null;
    //@   signals_only BusinessRuleException, IllegalArgumentException;
    //@ skipesc
    public static Availability of(int barberId, DayOfWeekPt day, LocalTime start, LocalTime end, boolean active) {
        return new Availability(barberId, day, start.toSecondOfDay(), end.toSecondOfDay(), active);
    }

    //@ public normal_behavior
    //@   ensures \result == barberId;
    //@ pure
    public int barberId() {
        return barberId;
    }

    //@ public normal_behavior
    //@   ensures \result == day;
    //@ spec_pure
    public DayOfWeekPt day() {
        return day;
    }

    //@ public normal_behavior
    //@   ensures \result == startSecond;
    //@ pure
    public int startSecond() {
        return startSecond;
    }

    //@ public normal_behavior
    //@   ensures \result == endSecond;
    //@ pure
    public int endSecond() {
        return endSecond;
    }

    //@ public normal_behavior
    //@   ensures \result == active;
    //@ pure
    public boolean active() {
        return active;
    }

    // skipesc: java.time boundary (R14).
    //@ public normal_behavior
    //@ spec_pure skipesc
    public LocalTime start() {
        return LocalTime.ofSecondOfDay(startSecond);
    }

    // skipesc: java.time boundary (R14).
    //@ public normal_behavior
    //@ spec_pure skipesc
    public LocalTime end() {
        return LocalTime.ofSecondOfDay(endSecond);
    }

    /** {@code hora_inicio <= t < hora_fim}, with {@code t} in seconds of the day. */
    //@ public normal_behavior
    //@   ensures \result == (startSecond <= secondOfDay && secondOfDay < endSecond);
    //@ pure
    public boolean containsSecond(int secondOfDay) {
        return startSecond <= secondOfDay && secondOfDay < endSecond;
    }

    /** Active, on {@code day}, and containing {@code secondOfDay}: an appointment may start there. */
    //@ public normal_behavior
    //@   requires day != null;
    //@   ensures \result == (active && this.day == day
    //@                       && startSecond <= secondOfDay && secondOfDay < endSecond);
    //@ pure
    public boolean coversAt(DayOfWeekPt day, int secondOfDay) {
        return active && this.day == day && containsSecond(secondOfDay);
    }

    /**
     * Same barber, same day and overlapping ranges ({@code [a, b)}: touching borders do not
     * overlap). The {@code active} flag is ignored, as in the original (N11).
     */
    //@ public normal_behavior
    //@   requires other != null;
    //@   ensures \result == (barberId == other.barberId && day == other.day
    //@                       && startSecond < other.endSecond && other.startSecond < endSecond);
    //@   ensures \result == other.overlaps(this);
    //@ pure
    public boolean overlaps(Availability other) {
        return barberId == other.barberId && day == other.day
                && startSecond < other.endSecond && other.startSecond < endSecond;
    }

    /** Database id ({@code 0} while not saved). */
    //@ public normal_behavior
    //@   ensures \result == id;
    //@ pure helper
    public int id() {
        return id;
    }

    /**
     * Sets the id generated by the repository (first save) or read from storage (load). Only once:
     * an id never changes.
     */
    //@ public normal_behavior
    //@   requires this.id == 0 && id > 0;
    //@   assignable this.id;
    //@   ensures this.id == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires this.id != 0 || id <= 0;
    //@   assignable \nothing;
    //@   signals_only IllegalStateException;
    public void assignId(int id) {
        if (this.id != 0 || id <= 0) {
            throw new IllegalStateException("id already assigned or not positive");
        }
        this.id = id;
    }
}
