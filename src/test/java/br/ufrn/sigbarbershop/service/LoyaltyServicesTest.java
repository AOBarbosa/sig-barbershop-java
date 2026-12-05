package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAppointmentRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryCustomerRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryLoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPointsMovementRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryProductRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemorySaleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryServiceOfferingRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryTransactionRunner;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** #28: loyalty rules (routes #69–#73) and points (routes #21, #22 + redemption, D3 = A). */
class LoyaltyServicesTest {

    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 6, 10, 9, 0);
    private static final int CLIENT = 1;
    private static final int OTHER_CLIENT = 2;

    private InMemoryLoyaltyRuleRepository rulesRepo;
    private InMemoryPointsMovementRepository movements;
    private InMemorySaleRepository sales;
    private InMemoryAppointmentRepository appointments;
    private LoyaltyRuleService rules;
    private PointsService points;
    private int corte;
    private int pomada;

    @BeforeEach
    void setUp() {
        rulesRepo = new InMemoryLoyaltyRuleRepository();
        movements = new InMemoryPointsMovementRepository();
        sales = new InMemorySaleRepository();
        appointments = new InMemoryAppointmentRepository();
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        InMemoryServiceOfferingRepository services = new InMemoryServiceOfferingRepository();
        InMemoryProductRepository products = new InMemoryProductRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(
                List.of(rulesRepo, movements, sales, appointments, customers, services, products));
        Clock clock = Clock.fixed(Instant.parse("2026-06-10T12:00:00Z"), ZoneOffset.UTC);
        rules = new LoyaltyRuleService(tx, rulesRepo, services, products, movements);
        points = new PointsService(tx, customers, movements, rulesRepo, sales, appointments, clock);

        customers.save(new Customer(CLIENT, null, null));
        customers.save(new Customer(OTHER_CLIENT, null, null));
        ServiceOffering s = new ServiceOffering("Corte", true);
        services.save(s);
        corte = s.id();
        Product p = new Product("Pomada", null, true);
        products.save(p);
        pomada = p.id();
    }

    private Sale saleOf(int client) {
        Sale s = new Sale(client, 5, WHEN, PaymentMethod.PIX, Money.zero());
        sales.save(s);
        return s;
    }

    private void accrue(int client, int saleId, int ruleId, int pts) {
        movements.save(PointsMovement.forSale(client, saleId, ruleId, pts, MovementType.ACUMULA, WHEN));
    }

    // ---- rules: create / XOR / N9 / N7 (#69–#71) ----

    @Test
    void createListGet() {
        LoyaltyRule a = rules.create(corte, null, 10, 100, true);
        LoyaltyRule b = rules.create(null, pomada, 5, 50, true);
        assertTrue(a.id() > 0);
        assertEquals(List.of(a.id(), b.id()), rules.list().stream().map(LoyaltyRule::id).toList(), "ordered by id");
        assertEquals(pomada, rules.get(b.id()).productId());
        assertEquals(DomainMessages.LOYALTY_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> rules.get(99)).detail());
    }

    @Test
    void xorIs422() {
        assertEquals(DomainMessages.LOYALTY_XOR,
                assertThrows(BusinessRuleException.class, () -> rules.create(corte, pomada, 1, 0, true)).detail());
        assertThrows(BusinessRuleException.class, () -> rules.create(null, null, 1, 0, true));
        assertTrue(rules.list().isEmpty());
    }

    @Test
    void referencedItemMustExist() {
        // Finding N9: the original answered 500.
        assertEquals(DomainMessages.SERVICE_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> rules.create(99, null, 1, 0, true)).detail());
        assertEquals(DomainMessages.PRODUCT_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> rules.create(null, 99, 1, 0, true)).detail());
    }

    @Test
    void atMostOneActiveRulePerItem() {
        // Finding N7: the original picked an arbitrary one.
        rules.create(corte, null, 10, 0, true);
        assertEquals(DomainMessages.LOYALTY_ACTIVE_RULE_EXISTS,
                assertThrows(ConflictException.class, () -> rules.create(corte, null, 20, 0, true)).detail());
        LoyaltyRule inactive = rules.create(corte, null, 20, 0, false);
        assertFalse(inactive.active(), "inactive rules may coexist");
        rules.create(null, pomada, 5, 0, true);
        assertEquals(3, rules.list().size());
    }

    // ---- rules: update / delete (#72, #73) ----

    @Test
    void partialUpdate() {
        LoyaltyRule r = rules.create(corte, null, 10, 100, true);
        LoyaltyRule updated = rules.update(r.id(), new LoyaltyRuleUpdate(false, null, false, null, 15, null, null));
        assertEquals(15, updated.pointsEarned());
        assertEquals(100, updated.pointsToRedeem(), "kept");
        assertEquals(corte, updated.serviceId());

        LoyaltyRule moved = rules.update(r.id(), new LoyaltyRuleUpdate(true, null, true, pomada, null, null, null));
        assertEquals(pomada, moved.productId());
        assertEquals(0, moved.serviceId());
        assertEquals(pomada, rules.get(r.id()).productId());
    }

    @Test
    void updateKeepsTheRules() {
        LoyaltyRule r = rules.create(corte, null, 10, 0, true);
        LoyaltyRule other = rules.create(null, pomada, 5, 0, true);
        assertThrows(BusinessRuleException.class,
                () -> rules.update(r.id(), new LoyaltyRuleUpdate(false, null, true, pomada, null, null, null)), "XOR");
        assertThrows(ConflictException.class,
                () -> rules.update(r.id(), new LoyaltyRuleUpdate(true, null, true, pomada, null, null, null)),
                "would be a second active rule for the product");
        assertThrows(NotFoundException.class,
                () -> rules.update(r.id(), new LoyaltyRuleUpdate(true, 99, false, null, null, null, null)));
        rules.update(r.id(), new LoyaltyRuleUpdate(false, null, false, null, 11, null, true));
        assertEquals(11, rules.get(r.id()).pointsEarned(), "updating itself is not a duplicate");
        assertEquals(5, rules.get(other.id()).pointsEarned());
        assertThrows(NotFoundException.class,
                () -> rules.update(99, new LoyaltyRuleUpdate(false, null, false, null, 1, null, null)));
    }

    @Test
    void deleteRules() {
        LoyaltyRule unused = rules.create(corte, null, 10, 0, true);
        rules.delete(unused.id());
        assertFalse(rulesRepo.exists(unused.id()));
        assertThrows(NotFoundException.class, () -> rules.delete(unused.id()));

        LoyaltyRule used = rules.create(null, pomada, 5, 0, true);
        accrue(CLIENT, saleOf(CLIENT).id(), used.id(), 5);
        assertEquals(DomainMessages.LOYALTY_HAS_POINTS,
                assertThrows(ConflictException.class, () -> rules.delete(used.id())).detail());
    }

    // ---- points: balance and statement (#21, #22, N2 = c) ----

    @Test
    void balanceAndStatement() {
        LoyaltyRule r = rules.create(null, pomada, 5, 0, true);
        Sale s = saleOf(CLIENT);
        accrue(CLIENT, s.id(), r.id(), 30);
        movements.save(PointsMovement.forSale(CLIENT, s.id(), r.id(), 10, MovementType.USA, WHEN.plusHours(1)));
        accrue(OTHER_CLIENT, saleOf(OTHER_CLIENT).id(), r.id(), 99);

        assertEquals(20, points.balance(CLIENT));
        List<PointsStatementEntry> st = points.statement(CLIENT);
        assertEquals(2, st.size());
        assertEquals("resgate", st.get(0).kind(), "newest first, lower case for the frontend");
        assertEquals("acumulo", st.get(1).kind());
        assertEquals("Venda #" + s.id(), st.get(0).description());
        assertTrue(st.get(0).movement().id() > 0);

        assertEquals(DomainMessages.CLIENT_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> points.balance(99)).detail());
        assertThrows(NotFoundException.class, () -> points.statement(99));
    }

    @Test
    void appointmentOriginInTheStatement() {
        LoyaltyRule r = rules.create(corte, null, 10, 0, true);
        Appointment a = new Appointment(CLIENT, 6, WHEN);
        appointments.save(a);
        movements.save(PointsMovement.forAppointment(CLIENT, a.id(), r.id(), 10, MovementType.ACUMULA, WHEN));
        assertEquals("Atendimento #" + a.id(), points.statement(CLIENT).get(0).description());
    }

    // ---- redemption (D3 = A) ----

    @Test
    void redeemSpendsTheRuleCost() {
        LoyaltyRule r = rules.create(null, pomada, 5, 40, true);
        Sale s = saleOf(CLIENT);
        accrue(CLIENT, s.id(), r.id(), 50);

        PointsMovement usa = points.redeem(CLIENT, r.id(), s.id(), null);
        assertEquals(MovementType.USA, usa.type());
        assertEquals(40, usa.points());
        assertEquals(s.id(), usa.saleId());
        assertEquals(10, points.balance(CLIENT));
    }

    @Test
    void redeemBeyondBalanceIs422AndRecordsNothing() {
        LoyaltyRule r = rules.create(null, pomada, 5, 40, true);
        Sale s = saleOf(CLIENT);
        accrue(CLIENT, s.id(), r.id(), 39);
        assertEquals(DomainMessages.INSUFFICIENT_POINTS,
                assertThrows(BusinessRuleException.class, () -> points.redeem(CLIENT, r.id(), s.id(), null)).detail());
        assertEquals(39, points.balance(CLIENT));
        assertEquals(1, movements.findByClient(CLIENT).size());
    }

    @Test
    void redeemNeedsARedeemableRule() {
        LoyaltyRule noCost = rules.create(null, pomada, 5, 0, true);
        LoyaltyRule inactive = rules.create(corte, null, 5, 10, false);
        Sale s = saleOf(CLIENT);
        accrue(CLIENT, s.id(), noCost.id(), 100);
        assertEquals(DomainMessages.LOYALTY_NOT_REDEEMABLE,
                assertThrows(BusinessRuleException.class, () -> points.redeem(CLIENT, noCost.id(), s.id(), null)).detail());
        assertThrows(BusinessRuleException.class, () -> points.redeem(CLIENT, inactive.id(), s.id(), null));
        assertThrows(NotFoundException.class, () -> points.redeem(CLIENT, 99, s.id(), null));
        assertThrows(NotFoundException.class, () -> points.redeem(99, noCost.id(), s.id(), null));
    }

    @Test
    void redeemOriginMustBeOneSaleOrAppointmentOfTheClient() {
        LoyaltyRule r = rules.create(null, pomada, 5, 10, true);
        Sale mine = saleOf(CLIENT);
        Sale theirs = saleOf(OTHER_CLIENT);
        accrue(CLIENT, mine.id(), r.id(), 100);
        Appointment a = new Appointment(CLIENT, 6, WHEN);
        appointments.save(a);

        assertEquals(DomainMessages.REDEEM_ORIGIN_MISMATCH, assertThrows(BusinessRuleException.class,
                () -> points.redeem(CLIENT, r.id(), theirs.id(), null)).detail());
        assertThrows(BusinessRuleException.class, () -> points.redeem(CLIENT, r.id(), mine.id(), a.id()), "both");
        assertThrows(BusinessRuleException.class, () -> points.redeem(CLIENT, r.id(), null, null), "none");
        assertThrows(NotFoundException.class, () -> points.redeem(CLIENT, r.id(), 999, null));
        assertThrows(NotFoundException.class, () -> points.redeem(CLIENT, r.id(), null, 999));

        PointsMovement fromAppointment = points.redeem(CLIENT, r.id(), null, a.id());
        assertEquals(a.id(), fromAppointment.appointmentId());
        assertEquals(0, fromAppointment.saleId());
        assertEquals(90, points.balance(CLIENT));
    }
}
