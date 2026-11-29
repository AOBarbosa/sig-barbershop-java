package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class LoyaltyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 10, 9, 0);

    // ---- LoyaltyRule: XOR ----

    @Test
    void ruleReferencesExactlyOneItem() {
        LoyaltyRule service = LoyaltyRule.forService(2, 10, 100, true);
        assertTrue(service.isForService());
        assertEquals(2, service.serviceId());
        assertEquals(0, service.productId());

        LoyaltyRule product = LoyaltyRule.forProduct(3, 5, 50, false);
        assertFalse(product.isForService());
        assertEquals(3, product.productId());
        assertEquals(0, product.serviceId());
        assertEquals(5, product.pointsEarned());
        assertEquals(50, product.pointsToRedeem());
        assertFalse(product.active());
    }

    @Test
    void ruleXorViolationIs422() {
        BusinessRuleException both = assertThrows(BusinessRuleException.class, () -> new LoyaltyRule(1, 1, 10, 0, true));
        assertEquals(DomainMessages.LOYALTY_XOR, both.detail());
        assertEquals(422, both.status());
        assertThrows(BusinessRuleException.class, () -> new LoyaltyRule(0, 0, 10, 0, true), "neither");
    }

    @Test
    void ruleRejectsNegativeOrHugeValues() {
        assertThrows(IllegalArgumentException.class, () -> new LoyaltyRule(-1, 1, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> LoyaltyRule.forService(1, -1, 0, true));
        assertThrows(IllegalArgumentException.class, () -> LoyaltyRule.forService(1, 0, -1, true));
        assertThrows(IllegalArgumentException.class,
                () -> LoyaltyRule.forProduct(1, LoyaltyRule.MAX_POINTS + 1, 0, true));
    }

    @Test
    void redeemableNeedsActiveRuleWithCost() {
        assertTrue(LoyaltyRule.forProduct(1, 5, 50, true).isRedeemable());
        assertFalse(LoyaltyRule.forProduct(1, 5, 50, false).isRedeemable());
        assertFalse(LoyaltyRule.forProduct(1, 5, 0, true).isRedeemable());
    }

    // ---- PointsMovement: one origin (D1 = A) ----

    @Test
    void movementHasExactlyOneOrigin() {
        PointsMovement fromSale = PointsMovement.forSale(1, 7, 3, 20, MovementType.ACUMULA, NOW);
        assertEquals(7, fromSale.saleId());
        assertEquals(0, fromSale.appointmentId());
        PointsMovement fromAppointment = PointsMovement.forAppointment(1, 4, 2, 10, MovementType.ACUMULA, NOW);
        assertEquals(4, fromAppointment.appointmentId());
        assertEquals(0, fromAppointment.saleId());
        assertEquals(1, fromAppointment.clientId());
        assertEquals(2, fromAppointment.ruleId());
        assertEquals(10, fromAppointment.points());
        assertEquals(MovementType.ACUMULA, fromAppointment.type());
        assertEquals(NOW, fromAppointment.dateTime());

        assertThrows(IllegalArgumentException.class,
                () -> new PointsMovement(1, 7, 4, 3, 10, MovementType.ACUMULA, NOW), "both origins");
        assertThrows(IllegalArgumentException.class,
                () -> new PointsMovement(1, 0, 0, 3, 10, MovementType.ACUMULA, NOW), "no origin");
        assertThrows(IllegalArgumentException.class,
                () -> PointsMovement.forSale(1, 7, 3, 0, MovementType.ACUMULA, NOW), "points must be > 0");
    }

    // ---- LoyaltyCalculator ----

    private static final LoyaltyRule[] RULES = {
        LoyaltyRule.forService(1, 10, 100, true),
        LoyaltyRule.forService(2, 15, 150, true),
        LoyaltyRule.forService(3, 99, 0, false),   // inactive: ignored
        LoyaltyRule.forProduct(1, 5, 50, true),
        LoyaltyRule.forProduct(2, 3, 30, true),
    };

    @Test
    void findsTheActiveRuleOfAnItem() {
        assertEquals(1, LoyaltyCalculator.activeRuleForService(RULES, 2));
        assertEquals(-1, LoyaltyCalculator.activeRuleForService(RULES, 3), "only an inactive rule");
        assertEquals(-1, LoyaltyCalculator.activeRuleForService(RULES, 9));
        assertEquals(3, LoyaltyCalculator.activeRuleForProduct(RULES, 1));
        assertEquals(-1, LoyaltyCalculator.activeRuleForProduct(RULES, 9));
        assertEquals(-1, LoyaltyCalculator.activeRuleForService(new LoyaltyRule[0], 1));
    }

    @Test
    void appointmentEarnsOncePerServiceWithActiveRule() {
        assertEquals(25L, LoyaltyCalculator.appointmentPoints(RULES, new int[] {1, 2}));
        assertEquals(10L, LoyaltyCalculator.appointmentPoints(RULES, new int[] {1, 3, 9}));
        assertEquals(0L, LoyaltyCalculator.appointmentPoints(RULES, new int[0]));
    }

    @Test
    void saleEarnsPointsTimesQuantity() {
        assertEquals(5L * 2 + 3L * 4, LoyaltyCalculator.salePoints(RULES, new int[] {1, 2}, new int[] {2, 4}));
        assertEquals(0L, LoyaltyCalculator.salePoints(RULES, new int[] {9}, new int[] {3}));
    }

    @Test
    void firstActiveRuleWinsWhenThereAreSeveral() {
        // Finding N7 (duplicate active rules) is prevented by the rule service; the domain is deterministic.
        LoyaltyRule[] dup = {LoyaltyRule.forProduct(1, 5, 0, true), LoyaltyRule.forProduct(1, 50, 0, true)};
        assertEquals(10L, LoyaltyCalculator.salePoints(dup, new int[] {1}, new int[] {2}));
    }

    // ---- PointsLedger (D3 = A) ----

    @Test
    void balanceIsAccrualsMinusRedemptions() {
        PointsMovement[] history = {
            PointsMovement.forSale(1, 1, 7, 30, MovementType.ACUMULA, NOW),
            PointsMovement.forAppointment(1, 2, 1, 10, MovementType.ACUMULA, NOW),
            PointsMovement.forSale(1, 3, 7, 25, MovementType.USA, NOW),
        };
        assertEquals(15L, PointsLedger.of(history).balance());
        assertEquals(0L, PointsLedger.of(new PointsMovement[0]).balance());
        assertEquals(0L, new PointsLedger().balance());
    }

    @Test
    void negativeHistoryIsRejected() {
        PointsMovement[] broken = {PointsMovement.forSale(1, 1, 7, 5, MovementType.USA, NOW)};
        assertThrows(IllegalArgumentException.class, () -> PointsLedger.of(broken));
    }

    @Test
    void accrueAndRedeem() {
        PointsLedger ledger = new PointsLedger();
        ledger.accrue(100);
        assertTrue(ledger.canRedeem(100));
        assertFalse(ledger.canRedeem(101));
        ledger.redeem(40);
        assertEquals(60L, ledger.balance());
        ledger.redeem(60);
        assertEquals(0L, ledger.balance(), "redeeming exactly the balance is allowed");
    }

    @Test
    void redeemBeyondBalanceIs422AndKeepsTheBalance() {
        PointsLedger ledger = new PointsLedger();
        ledger.accrue(30);
        BusinessRuleException e = assertThrows(BusinessRuleException.class, () -> ledger.redeem(31));
        assertEquals(DomainMessages.INSUFFICIENT_POINTS, e.detail());
        assertEquals(422, e.status());
        assertEquals(30L, ledger.balance());
    }

    @Test
    void invalidAmountsAndOverflow() {
        PointsLedger ledger = new PointsLedger();
        assertThrows(IllegalArgumentException.class, () -> ledger.accrue(0));
        assertThrows(IllegalArgumentException.class, () -> ledger.redeem(0));
        ledger.accrue(PointsLedger.MAX_BALANCE);
        assertThrows(ArithmeticException.class, () -> ledger.accrue(1));
        assertEquals(PointsLedger.MAX_BALANCE, ledger.balance());
    }
}
