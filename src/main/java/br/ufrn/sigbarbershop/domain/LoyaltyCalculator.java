package br.ufrn.sigbarbershop.domain;

/**
 * Pure points calculation (no I/O). Original rules: an appointment earns the {@code pointsEarned}
 * of the active rule of each of its services, once per service; a sale earns
 * {@code pointsEarned × quantity} for each product with an active rule. The
 * {@code HISTORICO_*.pontos_gerados} columns are <b>not</b> used, as in the original.
 *
 * <p>When an item has more than one active rule (finding N7, to be prevented by the rule service),
 * the first one in {@code rules} is used. The ESC cannot use {@code \sum}: the sums are loops
 * whose contracts prove the bounds (no overflow); the values are covered by unit tests.
 */
public final class LoyaltyCalculator {

    /** Upper bound on the number of lines (services of an appointment or products of a sale). */
    public static final int MAX_LINES = Sale.MAX_ITEMS;

    private LoyaltyCalculator() {
    }

    /** Index in {@code rules} of the first active rule of service {@code serviceId}, or -1. */
    //@ public normal_behavior
    //@   requires rules != null && (\forall int i; 0 <= i && i < rules.length; rules[i] != null);
    //@   ensures -1 <= \result && \result < rules.length;
    //@   ensures \result >= 0 ==> rules[\result].serviceId == serviceId && rules[\result].active;
    //@   ensures \result < 0 ==> (\forall int k; 0 <= k && k < rules.length;
    //@                               !(rules[k].serviceId == serviceId && rules[k].active));
    //@ pure
    public static int activeRuleForService(LoyaltyRule[] rules, int serviceId) {
        //@ maintaining 0 <= i && i <= rules.length;
        //@ maintaining (\forall int k; 0 <= k && k < i; !(rules[k].serviceId == serviceId && rules[k].active));
        //@ decreases rules.length - i;
        for (int i = 0; i < rules.length; i++) {
            if (rules[i].serviceId() == serviceId && rules[i].active()) {
                return i;
            }
        }
        return -1;
    }

    /** Index in {@code rules} of the first active rule of product {@code productId}, or -1. */
    //@ public normal_behavior
    //@   requires rules != null && (\forall int i; 0 <= i && i < rules.length; rules[i] != null);
    //@   ensures -1 <= \result && \result < rules.length;
    //@   ensures \result >= 0 ==> rules[\result].productId == productId && rules[\result].active;
    //@   ensures \result < 0 ==> (\forall int k; 0 <= k && k < rules.length;
    //@                               !(rules[k].productId == productId && rules[k].active));
    //@ pure
    public static int activeRuleForProduct(LoyaltyRule[] rules, int productId) {
        //@ maintaining 0 <= i && i <= rules.length;
        //@ maintaining (\forall int k; 0 <= k && k < i; !(rules[k].productId == productId && rules[k].active));
        //@ decreases rules.length - i;
        for (int i = 0; i < rules.length; i++) {
            if (rules[i].productId() == productId && rules[i].active()) {
                return i;
            }
        }
        return -1;
    }

    /** Points of a concluded appointment: Σ over its services of the active rule's points. */
    //@ public normal_behavior
    //@   requires rules != null && (\forall int i; 0 <= i && i < rules.length; rules[i] != null);
    //@   requires serviceIds != null && serviceIds.length <= MAX_LINES;
    //@   ensures 0 <= \result && \result <= (long) serviceIds.length * LoyaltyRule.MAX_POINTS;
    //@ pure
    public static long appointmentPoints(LoyaltyRule[] rules, int[] serviceIds) {
        long sum = 0;
        //@ maintaining 0 <= i && i <= serviceIds.length;
        //@ maintaining 0 <= sum && sum <= (long) i * LoyaltyRule.MAX_POINTS;
        //@ decreases serviceIds.length - i;
        for (int i = 0; i < serviceIds.length; i++) {
            int rule = activeRuleForService(rules, serviceIds[i]);
            if (rule >= 0) {
                sum = sum + rules[rule].pointsEarned();
            }
        }
        return sum;
    }

    /** Points of a paid sale: Σ over its products of the active rule's points × quantity. */
    //@ public normal_behavior
    //@   requires rules != null && (\forall int i; 0 <= i && i < rules.length; rules[i] != null);
    //@   requires productIds != null && quantities != null;
    //@   requires productIds.length == quantities.length && productIds.length <= MAX_LINES;
    //@   requires (\forall int i; 0 <= i && i < quantities.length;
    //@                0 < quantities[i] && quantities[i] <= SaleItem.MAX_QUANTITY);
    //@   ensures 0 <= \result;
    //@   ensures \result <= (long) productIds.length * LoyaltyRule.MAX_POINTS * SaleItem.MAX_QUANTITY;
    //@ pure
    public static long salePoints(LoyaltyRule[] rules, int[] productIds, int[] quantities) {
        long sum = 0;
        //@ maintaining 0 <= i && i <= productIds.length;
        //@ maintaining 0 <= sum && sum <= (long) i * LoyaltyRule.MAX_POINTS * SaleItem.MAX_QUANTITY;
        //@ decreases productIds.length - i;
        for (int i = 0; i < productIds.length; i++) {
            int rule = activeRuleForProduct(rules, productIds[i]);
            if (rule >= 0) {
                sum = sum + (long) rules[rule].pointsEarned() * quantities[i];
            }
        }
        return sum;
    }
}
