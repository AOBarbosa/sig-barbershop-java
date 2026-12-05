package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Money;

/**
 * Partial update of a product ({@code PUT /produtos/{id}}): {@code null} = field not sent. Name,
 * category and {@code active} change the product row; sale price, cost price and points change
 * the price history (finding N10, as for services). {@code category} cannot be cleared through
 * this command (the HTTP layer maps an explicit {@code null} to {@link #clearCategory}).
 */
public record ProductUpdate(/*@ nullable @*/ String name, /*@ nullable @*/ String category, boolean clearCategory,
                            /*@ nullable @*/ Boolean active, /*@ nullable @*/ Money salePrice,
                            /*@ nullable @*/ Money costPrice, /*@ nullable @*/ Integer points) {

    /** True when a history field was sent. */
    public boolean changesPrice() {
        return salePrice != null || costPrice != null || points != null;
    }
}
