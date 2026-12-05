package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.repository.memory.InMemoryCashierRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryCustomerRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryLoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPointsMovementRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryProductRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemorySaleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryTransactionRunner;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** #27: sale services (routes #61–#68), accrual on PAGA and refund on ESTORNADA. */
class SaleServiceTest {

    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 6, 10, 9, 0);
    private static final int CLIENT = 1;
    private static final int CASHIER = 5;

    private InMemorySaleRepository salesRepo;
    private InMemoryProductRepository productsRepo;
    private InMemoryPointsMovementRepository movements;
    private InMemoryLoyaltyRuleRepository rules;
    private ProductService products;
    private SaleService service;
    private int pomada;
    private int cera;

    @BeforeEach
    void setUp() {
        salesRepo = new InMemorySaleRepository();
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        InMemoryCashierRepository cashiers = new InMemoryCashierRepository();
        productsRepo = new InMemoryProductRepository();
        rules = new InMemoryLoyaltyRuleRepository();
        movements = new InMemoryPointsMovementRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(
                List.of(salesRepo, customers, cashiers, productsRepo, rules, movements));
        Clock clock = Clock.fixed(Instant.parse("2026-06-10T12:00:00Z"), ZoneOffset.UTC);
        products = new ProductService(tx, productsRepo, salesRepo, rules, clock);
        service = new SaleService(tx, salesRepo, customers, cashiers, productsRepo, rules, movements, clock);

        customers.save(new Customer(CLIENT, null, null));
        cashiers.save(new Cashier(CASHIER));
        pomada = products.create("Pomada", null, true, Money.ofCents(4500), Money.ofCents(2000), 0).product().id();
        cera = products.create("Cera", null, true, Money.ofCents(3000), Money.ofCents(1000), 0).product().id();
    }

    private Sale open(long discountCents) {
        return service.create(CLIENT, CASHIER, WHEN, PaymentMethod.PIX, Money.ofCents(discountCents));
    }

    private long balance() {
        return PointsLedger.of(movements.findByClient(CLIENT).toArray(new PointsMovement[0])).balance();
    }

    // ---- create, get, list (#61–#63) ----

    @Test
    void createIsOpenAndEmpty() {
        Sale s = open(0);
        assertTrue(s.id() > 0);
        assertEquals(SaleStatus.ABERTA, s.status());
        assertEquals(Money.zero(), service.get(s.id()).total());
        assertEquals(1, service.list().size());
    }

    @Test
    void createNeedsExistingClientAndCashier() {
        assertEquals(DomainMessages.CLIENT_NOT_FOUND, assertThrows(NotFoundException.class,
                () -> service.create(9, CASHIER, WHEN, PaymentMethod.PIX, Money.zero())).detail());
        assertEquals(DomainMessages.CASHIER_NOT_FOUND, assertThrows(NotFoundException.class,
                () -> service.create(CLIENT, 9, WHEN, PaymentMethod.PIX, Money.zero())).detail());
        assertTrue(service.list().isEmpty());
    }

    @Test
    void missingSaleIs404Everywhere() {
        assertEquals(DomainMessages.SALE_NOT_FOUND, assertThrows(NotFoundException.class, () -> service.get(99)).detail());
        assertThrows(NotFoundException.class, () -> service.items(99));
        assertThrows(NotFoundException.class, () -> service.addItem(99, pomada, 1));
        assertThrows(NotFoundException.class, () -> service.removeItem(99, pomada));
        assertThrows(NotFoundException.class, () -> service.changeStatus(99, SaleStatus.PAGA));
        assertThrows(NotFoundException.class, () -> service.delete(99));
    }

    // ---- lines (#66–#68) ----

    @Test
    void addItemCopiesTheCurrentSalePrice() {
        Sale s = open(500);
        service.addItem(s.id(), pomada, 2);
        service.addItem(s.id(), cera, 1);
        Sale loaded = service.get(s.id());
        assertEquals(Money.ofCents(4500 * 2 + 3000 - 500), loaded.total(), "Σ items − discount (D5/N5)");
        List<SaleItem> items = service.items(s.id());
        assertEquals(List.of(pomada, cera).stream().sorted().toList(), items.stream().map(SaleItem::productId).toList(),
                "ordered by product id");
        assertEquals(Money.ofCents(4500), items.stream().filter(i -> i.productId() == pomada).findFirst()
                .orElseThrow().unitPrice());
    }

    @Test
    void addItemErrors() {
        Sale s = open(0);
        assertEquals(DomainMessages.PRODUCT_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> service.addItem(s.id(), 99, 1)).detail());
        service.addItem(s.id(), pomada, 1);
        assertEquals(DomainMessages.PRODUCT_ALREADY_LINKED,
                assertThrows(ConflictException.class, () -> service.addItem(s.id(), pomada, 1)).detail());

        // A product whose history has no current entry: 422.
        int semPreco = products.create("Oleo", null, true, Money.ofCents(1), Money.ofCents(1), 0).product().id();
        closeCurrentPrice(semPreco);
        assertEquals(DomainMessages.PRODUCT_WITHOUT_PRICE,
                assertThrows(BusinessRuleException.class, () -> service.addItem(s.id(), semPreco, 1)).detail());
        assertEquals(1, service.items(s.id()).size());
    }

    @Test
    void closedSaleRejectsLineChanges() {
        Sale s = open(0);
        service.addItem(s.id(), pomada, 1);
        service.changeStatus(s.id(), SaleStatus.PAGA);
        assertEquals(DomainMessages.SALE_NOT_OPEN,
                assertThrows(ConflictException.class, () -> service.addItem(s.id(), cera, 1)).detail());
        assertEquals(DomainMessages.SALE_NOT_OPEN,
                assertThrows(ConflictException.class, () -> service.removeItem(s.id(), pomada)).detail());
    }

    @Test
    void removeItem() {
        Sale s = open(0);
        service.addItem(s.id(), pomada, 1);
        service.removeItem(s.id(), pomada);
        assertTrue(service.items(s.id()).isEmpty());
        assertEquals(DomainMessages.PRODUCT_NOT_LINKED,
                assertThrows(NotFoundException.class, () -> service.removeItem(s.id(), pomada)).detail());
        assertEquals(DomainMessages.PRODUCT_NOT_FOUND,
                assertThrows(NotFoundException.class, () -> service.removeItem(s.id(), 99)).detail());
    }

    // ---- status (#64, P2) ----

    @Test
    void paidCannotGoBackToOpen() {
        // Acceptance criterion: PAGA -> ABERTA -> PAGA is impossible (no second accrual).
        rules.save(LoyaltyRule.forProduct(pomada, 5, 0, true));
        Sale s = open(0);
        service.addItem(s.id(), pomada, 2);
        service.changeStatus(s.id(), SaleStatus.PAGA);
        assertEquals(DomainMessages.INVALID_STATUS_TRANSITION,
                assertThrows(ConflictException.class, () -> service.changeStatus(s.id(), SaleStatus.ABERTA)).detail());
        assertThrows(ConflictException.class, () -> service.changeStatus(s.id(), SaleStatus.PAGA));
        assertEquals(SaleStatus.PAGA, service.get(s.id()).status());
        assertEquals(10, balance(), "points accrued exactly once");
    }

    @Test
    void paymentAccruesPointsTimesQuantityPerLine() {
        LoyaltyRule pomadaRule = LoyaltyRule.forProduct(pomada, 5, 0, true);
        rules.save(pomadaRule);
        rules.save(LoyaltyRule.forProduct(cera, 50, 0, false)); // inactive: ignored
        Sale s = open(0);
        service.addItem(s.id(), pomada, 3);
        service.addItem(s.id(), cera, 1);
        service.changeStatus(s.id(), SaleStatus.PAGA);

        List<PointsMovement> history = movements.findByClient(CLIENT);
        assertEquals(1, history.size());
        PointsMovement m = history.get(0);
        assertEquals(15, m.points());
        assertEquals(MovementType.ACUMULA, m.type());
        assertEquals(s.id(), m.saleId());
        assertEquals(0, m.appointmentId(), "origin is the sale (D1 = A)");
        assertEquals(pomadaRule.id(), m.ruleId());
    }

    @Test
    void cancellingAnOpenSaleAccruesNothing() {
        rules.save(LoyaltyRule.forProduct(pomada, 5, 0, true));
        Sale s = open(0);
        service.addItem(s.id(), pomada, 1);
        service.changeStatus(s.id(), SaleStatus.CANCELADA);
        assertEquals(0, movements.findByClient(CLIENT).size());
    }

    // ---- refund (ESTORNADA) ----

    @Test
    void refundAddsCompensatingRedemption() {
        rules.save(LoyaltyRule.forProduct(pomada, 5, 0, true));
        Sale s = open(0);
        service.addItem(s.id(), pomada, 2);
        service.changeStatus(s.id(), SaleStatus.PAGA);
        assertEquals(10, balance());

        service.changeStatus(s.id(), SaleStatus.ESTORNADA);
        assertEquals(SaleStatus.ESTORNADA, service.get(s.id()).status());
        assertEquals(0, balance());
        List<PointsMovement> history = movements.findByClient(CLIENT);
        assertEquals(2, history.size(), "nothing deleted: ACUMULA + USA");
        assertTrue(history.stream().anyMatch(m -> m.type() == MovementType.USA && m.points() == 10));
    }

    @Test
    void refundWhenPointsWereAlreadySpentIsRefusedAndRolledBack() {
        LoyaltyRule rule = LoyaltyRule.forProduct(pomada, 5, 0, true);
        rules.save(rule);
        Sale s = open(0);
        service.addItem(s.id(), pomada, 2);
        service.changeStatus(s.id(), SaleStatus.PAGA);
        // The client spends 8 of the 10 points elsewhere.
        movements.save(PointsMovement.forSale(CLIENT, s.id(), rule.id(), 8, MovementType.USA, WHEN));

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.changeStatus(s.id(), SaleStatus.ESTORNADA));
        assertEquals(DomainMessages.INSUFFICIENT_POINTS, e.detail());
        assertEquals(SaleStatus.PAGA, service.get(s.id()).status(), "status change rolled back");
        assertEquals(2, balance());
        assertEquals(2, movements.findByClient(CLIENT).size(), "no compensating movement recorded");
    }

    @Test
    void refundOfASaleWithoutPointsOnlyChangesTheStatus() {
        Sale s = open(0);
        service.addItem(s.id(), cera, 1);
        service.changeStatus(s.id(), SaleStatus.PAGA);
        service.changeStatus(s.id(), SaleStatus.ESTORNADA);
        assertEquals(SaleStatus.ESTORNADA, service.get(s.id()).status());
        assertTrue(movements.findByClient(CLIENT).isEmpty());
    }

    // ---- delete (#65) ----

    @Test
    void deleteRules() {
        Sale plain = open(0);
        service.delete(plain.id());
        assertFalse(salesRepo.exists(plain.id()));

        rules.save(LoyaltyRule.forProduct(pomada, 5, 0, true));
        Sale withPoints = open(0);
        service.addItem(withPoints.id(), pomada, 1);
        service.changeStatus(withPoints.id(), SaleStatus.PAGA);
        assertEquals(DomainMessages.SALE_HAS_POINTS,
                assertThrows(ConflictException.class, () -> service.delete(withPoints.id())).detail());
        assertTrue(salesRepo.exists(withPoints.id()));
    }

    /** Closes the current price of a product directly in the repository (no service does this). */
    private void closeCurrentPrice(int productId) {
        ProductPriceEntry current = productsRepo.priceHistory(productId).current();
        ProductPriceEntry closed = new ProductPriceEntry(current.startDate(), current.startDate(), false,
                current.salePrice(), current.costPrice(), current.points());
        closed.assignId(current.id());
        productsRepo.savePriceHistory(productId, PriceHistory.of(List.of(closed)));
    }
}
