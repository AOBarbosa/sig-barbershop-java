package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contracts of {@link LoyaltyRuleRepository} and {@link PointsMovementRepository}. Subclasses
 * provide empty repositories.
 */
public abstract class AbstractLoyaltyRepositoriesContractTest {

    protected abstract LoyaltyRuleRepository newRules();

    protected abstract PointsMovementRepository newMovements();

    @Test
    void rulesCrudOrderAndActive() {
        LoyaltyRuleRepository repo = newRules();
        LoyaltyRule a = LoyaltyRule.forService(1, 10, 100, true);
        LoyaltyRule b = LoyaltyRule.forProduct(2, 5, 50, false);
        LoyaltyRule c = LoyaltyRule.forProduct(3, 3, 30, true);
        repo.save(a);
        repo.save(b);
        repo.save(c);
        assertTrue(a.id() > 0);
        assertNotEquals(a.id(), b.id());
        assertEquals(List.of(a.id(), b.id(), c.id()), repo.findAll().stream().map(LoyaltyRule::id).toList());
        assertEquals(List.of(a.id(), c.id()), Arrays.stream(repo.activeRules()).map(LoyaltyRule::id).toList());
        assertNull(repo.findById(999));

        LoyaltyRule changed = LoyaltyRule.forProduct(2, 7, 70, true);
        changed.assignId(b.id());
        repo.update(changed);
        assertEquals(7, repo.findById(b.id()).pointsEarned());
        assertEquals(3, repo.activeRules().length);

        assertTrue(repo.existsByService(1));
        assertTrue(repo.existsByProduct(2), "inactive rules count too");
        assertFalse(repo.existsByService(2));
        assertFalse(repo.existsByProduct(1));

        repo.delete(a.id());
        assertFalse(repo.exists(a.id()));
        assertFalse(repo.existsByService(1));
    }

    @Test
    void movementsAreNewestFirstPerClient() {
        PointsMovementRepository repo = newMovements();
        PointsMovement older = PointsMovement.forSale(1, 10, 3, 20, MovementType.ACUMULA,
                LocalDateTime.of(2026, 6, 9, 9, 0));
        PointsMovement newer = PointsMovement.forAppointment(1, 4, 2, 10, MovementType.ACUMULA,
                LocalDateTime.of(2026, 6, 11, 9, 0));
        PointsMovement sameTime = PointsMovement.forSale(1, 11, 3, 5, MovementType.USA,
                LocalDateTime.of(2026, 6, 11, 9, 0));
        PointsMovement other = PointsMovement.forSale(2, 12, 3, 5, MovementType.ACUMULA,
                LocalDateTime.of(2026, 6, 12, 9, 0));
        repo.save(older);
        repo.save(newer);
        repo.save(sameTime);
        repo.save(other);
        assertTrue(older.id() > 0);
        assertNotEquals(older.id(), newer.id());
        assertEquals(List.of(sameTime.id(), newer.id(), older.id()),
                repo.findByClient(1).stream().map(PointsMovement::id).toList());
        assertTrue(repo.findByClient(9).isEmpty());
    }

    @Test
    void movementLinkChecks() {
        PointsMovementRepository repo = newMovements();
        repo.save(PointsMovement.forSale(1, 10, 3, 20, MovementType.ACUMULA, LocalDateTime.of(2026, 6, 9, 9, 0)));
        assertTrue(repo.existsByClient(1));
        assertTrue(repo.existsBySale(10));
        assertTrue(repo.existsByRule(3));
        assertFalse(repo.existsByClient(2));
        assertFalse(repo.existsBySale(11));
        assertFalse(repo.existsByRule(4));
    }
}
