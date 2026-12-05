package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Money;

/**
 * Partial update of a service ({@code PUT /servicos/{id}}): {@code null} = field not sent. Name and
 * {@code active} change the service row; price, duration and points change the price history
 * (the current entry is closed and a new one opened, even when the values are the same: finding
 * N10, kept for parity). Missing history fields keep the current values.
 */
public record ServiceOfferingUpdate(/*@ nullable @*/ String name, /*@ nullable @*/ Boolean active,
                                    /*@ nullable @*/ Money price, /*@ nullable @*/ Integer durationMinutes,
                                    /*@ nullable @*/ Integer points) {

    /** True when a history field was sent. */
    public boolean changesPrice() {
        return price != null || durationMinutes != null || points != null;
    }
}
