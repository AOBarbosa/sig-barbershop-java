package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAppointmentRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryLoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryProductRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemorySaleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryServiceOfferingRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryTransactionRunner;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** #24: catalog services (routes #40–#51) over the in-memory repositories. */
class CatalogServicesTest {

    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate JUN_10 = LocalDate.of(2026, 6, 10);

    /** Clock whose date can be moved between operations. */
    private static final class MovableClock extends Clock {
        private Instant now;

        MovableClock(LocalDate day) {
            set(day);
        }

        void set(LocalDate day) {
            now = day.atStartOfDay().toInstant(ZoneOffset.UTC);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private InMemoryServiceOfferingRepository servicesRepo;
    private InMemoryProductRepository productsRepo;
    private InMemoryAppointmentRepository appointments;
    private InMemorySaleRepository sales;
    private InMemoryLoyaltyRuleRepository rules;
    private MovableClock clock;
    private ServiceOfferingService services;
    private ProductService products;

    @BeforeEach
    void setUp() {
        servicesRepo = new InMemoryServiceOfferingRepository();
        productsRepo = new InMemoryProductRepository();
        appointments = new InMemoryAppointmentRepository();
        sales = new InMemorySaleRepository();
        rules = new InMemoryLoyaltyRuleRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(
                List.of(servicesRepo, productsRepo, appointments, sales, rules));
        clock = new MovableClock(JAN_1);
        services = new ServiceOfferingService(tx, servicesRepo, appointments, rules, clock);
        products = new ProductService(tx, productsRepo, sales, rules, clock);
    }

    // ---- services: list, get, create (#40, #41, #43) ----

    @Test
    void createOpensTheFirstPriceToday() {
        ServiceOfferingView v = services.create("Corte", true, Money.ofCents(3500), 30, 10);
        assertTrue(v.service().id() > 0);
        assertEquals(Money.ofCents(3500), v.current().price());
        assertEquals(30, v.current().durationMinutes());
        assertEquals(10, v.current().points());
        assertEquals(JAN_1, v.current().startDate());
    }

    @Test
    void listIsOrderedByNameWithCurrentPrice() {
        services.create("Corte", true, Money.ofCents(3500), 30, 0);
        services.create("Barba", true, Money.ofCents(2500), 20, 0);
        List<ServiceOfferingView> all = services.list();
        assertEquals(List.of("Barba", "Corte"), all.stream().map(v -> v.service().name()).toList());
        assertEquals(Money.ofCents(2500), all.get(0).current().price());
    }

    @Test
    void getMissingIs404() {
        NotFoundException e = assertThrows(NotFoundException.class, () -> services.get(99));
        assertEquals(DomainMessages.SERVICE_NOT_FOUND, e.detail());
        assertThrows(NotFoundException.class, () -> services.history(99));
        assertThrows(NotFoundException.class, () -> services.update(99, new ServiceOfferingUpdate("x", null, null, null, null)));
        assertThrows(NotFoundException.class, () -> services.delete(99));
    }

    // ---- services: partial update (#44) ----

    @Test
    void itemFieldsDoNotTouchTheHistory() {
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 0).service().id();
        ServiceOfferingView v = services.update(id, new ServiceOfferingUpdate("Corte social", false, null, null, null));
        assertEquals("Corte social", v.service().name());
        assertFalse(v.service().active());
        assertEquals(1, services.history(id).size());
    }

    @Test
    void priceChangeClosesCurrentAndKeepsMissingValues() {
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 10).service().id();
        clock.set(JUN_10);
        ServiceOfferingView v = services.update(id, new ServiceOfferingUpdate(null, null, Money.ofCents(4000), null, null));
        assertEquals(Money.ofCents(4000), v.current().price());
        assertEquals(30, v.current().durationMinutes(), "kept from the current entry");
        assertEquals(10, v.current().points());
        assertEquals(JUN_10, v.current().startDate());

        List<ServicePriceEntry> history = services.history(id);
        assertEquals(2, history.size());
        assertEquals(Money.ofCents(4000), history.get(0).price(), "newest first");
        assertEquals(JUN_10, history.get(1).endDate(), "old entry closed today");
        assertFalse(history.get(1).active());
    }

    @Test
    void sameValuesOnTheSameDayStillAddARow() {
        // Finding N10, kept for parity.
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 0).service().id();
        services.update(id, new ServiceOfferingUpdate(null, null, Money.ofCents(3500), 30, 0));
        List<ServicePriceEntry> history = services.history(id);
        assertEquals(2, history.size());
        assertEquals(1, history.stream().filter(ServicePriceEntry::isCurrent).count());
        assertTrue(history.get(0).id() > history.get(1).id(), "same start date: tie broken by id desc");
    }

    // ---- services: delete (#45, D5/N3) ----

    @Test
    void deleteRemovesTheServiceAndItsHistory() {
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 0).service().id();
        services.delete(id);
        assertThrows(NotFoundException.class, () -> services.get(id));
        assertFalse(servicesRepo.exists(id));
    }

    @Test
    void deleteWithAppointmentsIs409AndKeepsEverything() {
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 0).service().id();
        Appointment a = new Appointment(1, 6, LocalDateTime.of(2026, 6, 10, 9, 0));
        a.addItem(id, Money.ofCents(3500), 30);
        appointments.save(a);
        ConflictException e = assertThrows(ConflictException.class, () -> services.delete(id));
        assertEquals(DomainMessages.SERVICE_HAS_APPOINTMENTS, e.detail());
        assertEquals(1, services.history(id).size());
    }

    @Test
    void deleteWithLoyaltyRuleIs409() {
        int id = services.create("Corte", true, Money.ofCents(3500), 30, 0).service().id();
        rules.save(LoyaltyRule.forService(id, 10, 0, false));
        ConflictException e = assertThrows(ConflictException.class, () -> services.delete(id));
        assertEquals(DomainMessages.SERVICE_HAS_LOYALTY_RULE, e.detail());
        assertTrue(servicesRepo.exists(id));
    }

    // ---- products (#46–#51) ----

    @Test
    void productCreateListGetAndHistory() {
        ProductView pomada = products.create("Pomada", "Finalizadores", true,
                Money.ofCents(4500), Money.ofCents(2000), 5);
        products.create("Cera", null, true, Money.ofCents(3000), Money.ofCents(1000), 0);
        assertEquals(List.of("Cera", "Pomada"), products.list().stream().map(v -> v.product().name()).toList());
        ProductView got = products.get(pomada.product().id());
        assertEquals(Money.ofCents(2000), got.current().costPrice());
        assertEquals("Finalizadores", got.product().category());
        assertEquals(1, products.history(pomada.product().id()).size());
        NotFoundException e = assertThrows(NotFoundException.class, () -> products.get(99));
        assertEquals(DomainMessages.PRODUCT_NOT_FOUND, e.detail());
    }

    @Test
    void productPartialUpdate() {
        int id = products.create("Pomada", "Finalizadores", true, Money.ofCents(4500), Money.ofCents(2000), 5)
                .product().id();
        clock.set(JUN_10);
        ProductView v = products.update(id, new ProductUpdate(null, null, true, null, null, Money.ofCents(2500), null));
        assertNull(v.product().category(), "explicit null clears the category");
        assertEquals("Pomada", v.product().name());
        assertEquals(Money.ofCents(4500), v.current().salePrice(), "kept");
        assertEquals(Money.ofCents(2500), v.current().costPrice());
        List<ProductPriceEntry> history = products.history(id);
        assertEquals(2, history.size());
        assertEquals(JUN_10, history.get(1).endDate());
    }

    @Test
    void productDeleteRules() {
        int sold = products.create("Pomada", null, true, Money.ofCents(4500), Money.ofCents(2000), 0).product().id();
        int withRule = products.create("Cera", null, true, Money.ofCents(3000), Money.ofCents(1000), 0).product().id();
        int free = products.create("Oleo", null, true, Money.ofCents(3000), Money.ofCents(1000), 0).product().id();

        Sale s = new Sale(1, 5, LocalDateTime.of(2026, 6, 10, 9, 0), PaymentMethod.PIX, Money.zero());
        s.addItem(sold, 1, Money.ofCents(4500));
        sales.save(s);
        rules.save(LoyaltyRule.forProduct(withRule, 5, 0, true));

        assertEquals(DomainMessages.PRODUCT_HAS_MOVEMENTS,
                assertThrows(ConflictException.class, () -> products.delete(sold)).detail());
        assertEquals(DomainMessages.PRODUCT_HAS_LOYALTY_RULE,
                assertThrows(ConflictException.class, () -> products.delete(withRule)).detail());
        products.delete(free);
        assertFalse(productsRepo.exists(free));
        assertThrows(NotFoundException.class, () -> products.delete(free));
    }
}
