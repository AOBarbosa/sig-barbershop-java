package br.ufrn.sigbarbershop.service;

/**
 * Partial update of a loyalty rule ({@code PUT /fidelidades/{id}}). For the two references the
 * HTTP layer distinguishes "not sent" from "sent as null" (tri-state, MIGRATION_PLAN §5.1):
 * {@code setService == false} keeps the stored service; {@code setService == true} replaces it
 * with {@code serviceId} ({@code null} = no service). Same for the product. The other fields use
 * {@code null} = not sent.
 */
public record LoyaltyRuleUpdate(boolean setService, /*@ nullable @*/ Integer serviceId,
                                boolean setProduct, /*@ nullable @*/ Integer productId,
                                /*@ nullable @*/ Integer pointsEarned, /*@ nullable @*/ Integer pointsToRedeem,
                                /*@ nullable @*/ Boolean active) {
}
