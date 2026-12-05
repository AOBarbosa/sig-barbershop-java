package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Percentage;

/**
 * Partial update of a barber ({@code BarbeiroUpdate}): {@code null} = not sent; {@code clear*} =
 * sent as {@code null}.
 */
public record BarberUpdate(/*@ nullable @*/ String nickname, boolean clearNickname,
                           /*@ nullable @*/ Percentage commission, boolean clearCommission) {

    /** Nothing sent. */
    public static BarberUpdate none() {
        return new BarberUpdate(null, false, null, false);
    }

    /** True when at least one field was sent. */
    public boolean changesAnything() {
        return nickname != null || clearNickname || commission != null || clearCommission;
    }
}
