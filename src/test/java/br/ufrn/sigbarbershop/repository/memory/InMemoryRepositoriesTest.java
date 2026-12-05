package br.ufrn.sigbarbershop.repository.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** #19 acceptance: the in-memory repositories take part in the runner's rollback. */
class InMemoryRepositoriesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 10, 9, 0);

    private InMemoryPersonRepository people;
    private InMemorySaleRepository sales;
    private InMemoryServiceOfferingRepository services;
    private InMemoryTransactionRunner tx;

    @BeforeEach
    void setUp() {
        people = new InMemoryPersonRepository();
        sales = new InMemorySaleRepository();
        services = new InMemoryServiceOfferingRepository();
        tx = new InMemoryTransactionRunner(List.of(people, sales, services));
    }

    private static Person person(String name) {
        return new Person(name, null, null, null, false);
    }

    private static Sale sale() {
        return new Sale(1, 5, NOW, PaymentMethod.PIX, Money.zero());
    }

    @Test
    void rollbackRestoresEveryRepositoryAndTheIdCounters() {
        tx.inTransaction(() -> {
            people.save(person("Ana"));
            return null;
        });

        assertThrows(ConflictException.class, () -> tx.inTransaction(() -> {
            people.save(person("Bruno"));
            people.setPasswordHash(1, "hash");
            Sale s = sale();
            s.addItem(1, 1, Money.ofCents(100));
            sales.save(s);
            ServiceOffering corte = new ServiceOffering("Corte", true);
            services.save(corte);
            PriceHistory<ServicePriceEntry> h = services.priceHistory(corte.id());
            h.changePrice(ServicePriceEntry.opening(LocalDate.of(2026, 1, 1), Money.ofCents(3500), 30, 0));
            services.savePriceHistory(corte.id(), h);
            throw new ConflictException(DomainMessages.CPF_TAKEN);
        }));

        assertEquals(1, people.findAll().size());
        assertNull(people.passwordHash(1));
        assertTrue(sales.findAll().isEmpty());
        assertTrue(services.findAll().isEmpty());

        Person carla = person("Carla");
        people.save(carla);
        assertEquals(2, carla.id(), "the id used by the rolled-back insert is given again");
        Sale s = sale();
        sales.save(s);
        assertEquals(1, s.id());
    }

    @Test
    void committedPriceHistoryGetsIdsAndSurvives() {
        ServiceOffering corte = new ServiceOffering("Corte", true);
        tx.inTransaction(() -> {
            services.save(corte);
            PriceHistory<ServicePriceEntry> h = services.priceHistory(corte.id());
            h.changePrice(ServicePriceEntry.opening(LocalDate.of(2026, 1, 1), Money.ofCents(3500), 30, 10));
            services.savePriceHistory(corte.id(), h);
            return null;
        });
        PriceHistory<ServicePriceEntry> loaded = services.priceHistory(corte.id());
        assertEquals(1, loaded.size());
        assertEquals(1, loaded.current().id());
        assertEquals(Money.ofCents(3500), loaded.current().price());
    }

    @Test
    void loadedSalesAreCopiesLikeJdbc() {
        Sale s = sale();
        s.addItem(1, 2, Money.ofCents(100));
        sales.save(s);

        Sale loaded = sales.findById(s.id());
        assertNotSame(s, loaded);
        loaded.changeStatus(SaleStatus.PAGA);
        assertEquals(SaleStatus.ABERTA, sales.findById(s.id()).status(), "not persisted until update");

        sales.update(loaded);
        Sale reloaded = sales.findById(s.id());
        assertEquals(SaleStatus.PAGA, reloaded.status());
        assertEquals(Money.ofCents(200), reloaded.total());
        assertEquals(s.id(), reloaded.id());
        assertTrue(sales.existsByProduct(1));
        assertFalse(sales.existsByProduct(2));
    }

    @Test
    void peopleAreOrderedLikeMysqlCollation() {
        people.save(person("bruno"));
        people.save(person("Álvaro"));
        people.save(person("Ana"));
        people.save(person("Carla"));
        List<String> names = people.findAll().stream().map(Person::name).toList();
        assertEquals(List.of("Álvaro", "Ana", "bruno", "Carla"), names, "case- and accent-insensitive");
    }

    @Test
    void restoreRejectsDataTheAggregateNeverProduces() {
        Sale s = sale();
        s.addItem(1, 1, Money.ofCents(100));
        List<SaleItem> duplicated = List.of(s.items().get(0), s.items().get(0));
        assertThrows(IllegalArgumentException.class, () -> Sale.restore(1, 1, 5, NOW, PaymentMethod.PIX,
                Money.zero(), SaleStatus.PAGA, duplicated));
    }
}
