package br.ufrn.sigbarbershop.domain;

import java.time.LocalDate;

/** Row of {@code HISTORICO_PRODUTO}: sale price, cost price and points of a product in a period. */
public final class ProductPriceEntry extends PriceEntry {

    private final /*@ spec_public @*/ Money salePrice;
    private final /*@ spec_public @*/ Money costPrice;
    private final /*@ spec_public @*/ int points;

    //@ public invariant points >= 0;

    //@ public normal_behavior
    //@   requires startDate != null && salePrice != null && costPrice != null;
    //@   requires endDate == null || endDate.toEpochDay() >= startDate.toEpochDay();
    //@   requires points >= 0;
    //@   ensures this.startDate == startDate && this.endDate == endDate && this.active == active;
    //@   ensures this.salePrice == salePrice && this.costPrice == costPrice && this.points == points;
    //@ also
    //@ public exceptional_behavior
    //@   requires startDate != null && salePrice != null && costPrice != null;
    //@   requires (endDate != null && endDate.toEpochDay() < startDate.toEpochDay()) || points < 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public ProductPriceEntry(LocalDate startDate, /*@ nullable @*/ LocalDate endDate, boolean active,
                             Money salePrice, Money costPrice, int points) {
        super(startDate, endDate, active);
        if (points < 0) {
            throw new IllegalArgumentException("points must be >= 0");
        }
        this.salePrice = salePrice;
        this.costPrice = costPrice;
        this.points = points;
    }

    /** New current entry starting on {@code day} (what a create or a price change inserts). */
    //@ public normal_behavior
    //@   requires day != null && salePrice != null && costPrice != null;
    //@   requires points >= 0;
    //@   ensures \result.startDate == day && \result.isCurrent();
    //@   ensures \result.salePrice == salePrice && \result.costPrice == costPrice && \result.points == points;
    //@ also
    //@ public exceptional_behavior
    //@   requires day != null && salePrice != null && costPrice != null;
    //@   requires points < 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public static ProductPriceEntry opening(LocalDate day, Money salePrice, Money costPrice, int points) {
        return new ProductPriceEntry(day, null, true, salePrice, costPrice, points);
    }

    //@ ensures \result == salePrice;
    //@ pure
    public Money salePrice() {
        return salePrice;
    }

    //@ ensures \result == costPrice;
    //@ pure
    public Money costPrice() {
        return costPrice;
    }

    //@ ensures \result == points;
    //@ pure
    public int points() {
        return points;
    }
}
