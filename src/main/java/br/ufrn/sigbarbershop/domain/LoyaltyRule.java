package br.ufrn.sigbarbershop.domain;

/**
 * Loyalty rule ({@code FIDELIDADE}): applies to <b>exactly one</b> service or product (XOR, 422
 * "Fidelidade deve referenciar exatamente um de SERVICO ou PRODUTO"). {@code pointsEarned} is
 * credited per service of a concluded appointment or per unit of a paid sale; {@code pointsToRedeem}
 * is the cost of a redemption (decision D3 = A). Immutable.
 *
 * <p>Absent references are {@code 0} (ids are always {@code > 0}), so the XOR invariant is over
 * {@code int}s.
 */
public final class LoyaltyRule {

    /** Upper bound on the points of one rule (keeps the calculations provably overflow-free). */
    public static final int MAX_POINTS = 1_000_000;

    private final /*@ spec_public @*/ int serviceId;
    private final /*@ spec_public @*/ int productId;
    private final /*@ spec_public @*/ int pointsEarned;
    private final /*@ spec_public @*/ int pointsToRedeem;
    private final /*@ spec_public @*/ boolean active;

    //@ public invariant serviceId >= 0 && productId >= 0;
    //@ public invariant (serviceId > 0) != (productId > 0);
    //@ public invariant 0 <= pointsEarned && pointsEarned <= MAX_POINTS;
    //@ public invariant 0 <= pointsToRedeem && pointsToRedeem <= MAX_POINTS;

    /** {@code serviceId} / {@code productId}: the referenced item, or {@code 0} when absent. */
    //@ public normal_behavior
    //@   requires serviceId >= 0 && productId >= 0;
    //@   requires (serviceId > 0) != (productId > 0);
    //@   requires 0 <= pointsEarned && pointsEarned <= MAX_POINTS;
    //@   requires 0 <= pointsToRedeem && pointsToRedeem <= MAX_POINTS;
    //@   ensures this.serviceId == serviceId && this.productId == productId;
    //@   ensures this.pointsEarned == pointsEarned && this.pointsToRedeem == pointsToRedeem;
    //@   ensures this.active == active;
    //@ also
    //@ public exceptional_behavior
    //@   requires serviceId >= 0 && productId >= 0;
    //@   requires (serviceId > 0) == (productId > 0);
    //@   signals_only BusinessRuleException;
    //@ also
    //@ public exceptional_behavior
    //@   requires serviceId < 0 || productId < 0
    //@            || ((serviceId > 0) != (productId > 0)
    //@                && (pointsEarned < 0 || pointsEarned > MAX_POINTS
    //@                    || pointsToRedeem < 0 || pointsToRedeem > MAX_POINTS));
    //@   signals_only IllegalArgumentException;
    //@ pure
    public LoyaltyRule(int serviceId, int productId, int pointsEarned, int pointsToRedeem, boolean active) {
        if (serviceId < 0 || productId < 0) {
            throw new IllegalArgumentException("ids must be >= 0");
        }
        if ((serviceId > 0) == (productId > 0)) {
            throw new BusinessRuleException(DomainMessages.LOYALTY_XOR);
        }
        if (pointsEarned < 0 || pointsEarned > MAX_POINTS || pointsToRedeem < 0 || pointsToRedeem > MAX_POINTS) {
            throw new IllegalArgumentException("points out of range");
        }
        this.serviceId = serviceId;
        this.productId = productId;
        this.pointsEarned = pointsEarned;
        this.pointsToRedeem = pointsToRedeem;
        this.active = active;
    }

    //@ public normal_behavior
    //@   requires serviceId > 0;
    //@   requires 0 <= pointsEarned && pointsEarned <= MAX_POINTS;
    //@   requires 0 <= pointsToRedeem && pointsToRedeem <= MAX_POINTS;
    //@   ensures \result.serviceId == serviceId && \result.productId == 0;
    //@   ensures \result.pointsEarned == pointsEarned && \result.pointsToRedeem == pointsToRedeem;
    //@   ensures \result.active == active;
    //@ pure
    public static LoyaltyRule forService(int serviceId, int pointsEarned, int pointsToRedeem, boolean active) {
        return new LoyaltyRule(serviceId, 0, pointsEarned, pointsToRedeem, active);
    }

    //@ public normal_behavior
    //@   requires productId > 0;
    //@   requires 0 <= pointsEarned && pointsEarned <= MAX_POINTS;
    //@   requires 0 <= pointsToRedeem && pointsToRedeem <= MAX_POINTS;
    //@   ensures \result.productId == productId && \result.serviceId == 0;
    //@   ensures \result.pointsEarned == pointsEarned && \result.pointsToRedeem == pointsToRedeem;
    //@   ensures \result.active == active;
    //@ pure
    public static LoyaltyRule forProduct(int productId, int pointsEarned, int pointsToRedeem, boolean active) {
        return new LoyaltyRule(0, productId, pointsEarned, pointsToRedeem, active);
    }

    /** Referenced service, or {@code 0} for a product rule. */
    //@ public normal_behavior
    //@   ensures \result == serviceId;
    //@ pure helper
    public int serviceId() {
        return serviceId;
    }

    /** Referenced product, or {@code 0} for a service rule. */
    //@ public normal_behavior
    //@   ensures \result == productId;
    //@ pure helper
    public int productId() {
        return productId;
    }

    //@ public normal_behavior
    //@   ensures \result == (serviceId > 0);
    //@ pure helper
    public boolean isForService() {
        return serviceId > 0;
    }

    //@ public normal_behavior
    //@   ensures \result == pointsEarned;
    //@ pure helper
    public int pointsEarned() {
        return pointsEarned;
    }

    //@ public normal_behavior
    //@   ensures \result == pointsToRedeem;
    //@ pure helper
    public int pointsToRedeem() {
        return pointsToRedeem;
    }

    //@ public normal_behavior
    //@   ensures \result == active;
    //@ pure helper
    public boolean active() {
        return active;
    }

    /** A redemption needs an active rule with a positive cost. */
    //@ public normal_behavior
    //@   ensures \result == (active && pointsToRedeem > 0);
    //@ pure helper
    public boolean isRedeemable() {
        return active && pointsToRedeem > 0;
    }
}
