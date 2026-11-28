package br.ufrn.sigbarbershop.domain;

import java.time.LocalDate;

/**
 * One row of a price history ({@code HISTORICO_SERVICO} / {@code HISTORICO_PRODUTO}): validity
 * period plus the values of the concrete subclass. An entry is <em>current</em> while it has no
 * end date and is active. Only {@link PriceHistory} closes entries, so the "at most one current"
 * invariant cannot be broken from outside the package.
 *
 * <p>Besides the {@code LocalDate}s, the period is kept as epoch days ({@code long}). Contracts
 * compare those numbers instead of calling {@code LocalDate.isBefore}: the prover cannot carry the
 * result of a library call across a field update, but it can reason about {@code long}s
 * (docs/jml-notes.md, R7).
 */
public abstract class PriceEntry {

    private final /*@ spec_public @*/ LocalDate startDate;
    private final /*@ spec_public @*/ long startDay;
    private /*@ spec_public nullable @*/ LocalDate endDate;
    private /*@ spec_public @*/ boolean hasEnd;
    private /*@ spec_public @*/ long endDay;
    private /*@ spec_public @*/ boolean active;

    //@ public invariant hasEnd == (endDate != null);
    //@ public invariant !hasEnd || endDay >= startDay;

    //@ protected normal_behavior
    //@   requires startDate != null;
    //@   requires endDate == null || endDate.toEpochDay() >= startDate.toEpochDay();
    //@   ensures this.startDate == startDate && this.endDate == endDate && this.active == active;
    //@   ensures this.startDay == \old(startDate.toEpochDay());
    //@ also
    //@ protected exceptional_behavior
    //@   requires startDate != null;
    //@   requires endDate != null && endDate.toEpochDay() < startDate.toEpochDay();
    //@   signals_only IllegalArgumentException;
    //@ pure
    protected PriceEntry(LocalDate startDate, /*@ nullable @*/ LocalDate endDate, boolean active) {
        long start = startDate.toEpochDay();
        long end = endDate == null ? start : endDate.toEpochDay();
        if (end < start) {
            throw new IllegalArgumentException("endDate before startDate");
        }
        this.startDate = startDate;
        this.startDay = start;
        this.endDate = endDate;
        this.hasEnd = endDate != null;
        this.endDay = end;
        this.active = active;
    }

    //@ public normal_behavior
    //@   ensures \result == startDate;
    //@ spec_pure helper
    public LocalDate startDate() {
        return startDate;
    }

    /** Start of the validity as epoch days ({@code startDate().toEpochDay()}). */
    //@ public normal_behavior
    //@   ensures \result == startDay;
    //@ pure helper
    public long startDay() {
        return startDay;
    }

    //@ public normal_behavior
    //@   ensures \result == endDate;
    //@ spec_pure helper
    public /*@ nullable @*/ LocalDate endDate() {
        return endDate;
    }

    /** End of the validity as epoch days; meaningful only when {@code endDate() != null}. */
    //@ public normal_behavior
    //@   ensures \result == endDay;
    //@ pure helper
    public long endDay() {
        return endDay;
    }

    //@ public normal_behavior
    //@   ensures \result == active;
    //@ pure helper
    public boolean active() {
        return active;
    }

    /** Current (vigente) = no end date and active. */
    //@ public normal_behavior
    //@   ensures \result == (!hasEnd && active);
    //@ pure helper
    public boolean isCurrent() {
        return !hasEnd && active;
    }

    /**
     * Ends the validity on {@code date} ({@code data_fim = date}, {@code ativo = 0}); {@code day} is
     * {@code date.toEpochDay()}, passed in so that callers need no {@code java.time} call (R7).
     */
    //@ normal_behavior
    //@   requires date != null;
    //@   requires !hasEnd && active;
    //@   requires day >= startDay;
    //@   assignable this.endDate, this.hasEnd, this.endDay, this.active;
    //@   ensures this.endDate == date && this.hasEnd && this.endDay == day && !this.active;
    final void close(LocalDate date, long day) {
        this.endDate = date;
        this.hasEnd = true;
        this.endDay = day;
        this.active = false;
    }
}
