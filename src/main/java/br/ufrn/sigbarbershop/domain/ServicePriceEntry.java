package br.ufrn.sigbarbershop.domain;

import java.time.LocalDate;

/** Row of {@code HISTORICO_SERVICO}: price, duration and points of a service in a period. */
public final class ServicePriceEntry extends PriceEntry {

    private final /*@ spec_public @*/ Money price;
    private final /*@ spec_public @*/ int durationMinutes;
    private final /*@ spec_public @*/ int points;

    //@ public invariant durationMinutes > 0;
    //@ public invariant points >= 0;

    //@ public normal_behavior
    //@   requires startDate != null && price != null;
    //@   requires endDate == null || endDate.toEpochDay() >= startDate.toEpochDay();
    //@   requires durationMinutes > 0 && points >= 0;
    //@   ensures this.startDate == startDate && this.endDate == endDate && this.active == active;
    //@   ensures this.price == price && this.durationMinutes == durationMinutes && this.points == points;
    //@ also
    //@ public exceptional_behavior
    //@   requires startDate != null && price != null;
    //@   requires (endDate != null && endDate.toEpochDay() < startDate.toEpochDay()) || durationMinutes <= 0 || points < 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public ServicePriceEntry(LocalDate startDate, /*@ nullable @*/ LocalDate endDate, boolean active,
                             Money price, int durationMinutes, int points) {
        super(startDate, endDate, active);
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be > 0");
        }
        if (points < 0) {
            throw new IllegalArgumentException("points must be >= 0");
        }
        this.price = price;
        this.durationMinutes = durationMinutes;
        this.points = points;
    }

    /** New current entry starting on {@code day} (what a create or a price change inserts). */
    //@ public normal_behavior
    //@   requires day != null && price != null;
    //@   requires durationMinutes > 0 && points >= 0;
    //@   ensures \result.startDate == day && \result.isCurrent();
    //@   ensures \result.price == price && \result.durationMinutes == durationMinutes && \result.points == points;
    //@ also
    //@ public exceptional_behavior
    //@   requires day != null && price != null;
    //@   requires durationMinutes <= 0 || points < 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public static ServicePriceEntry opening(LocalDate day, Money price, int durationMinutes, int points) {
        return new ServicePriceEntry(day, null, true, price, durationMinutes, points);
    }

    //@ ensures \result == price;
    //@ pure
    public Money price() {
        return price;
    }

    //@ ensures \result == durationMinutes;
    //@ pure
    public int durationMinutes() {
        return durationMinutes;
    }

    //@ ensures \result == points;
    //@ pure
    public int points() {
        return points;
    }
}
