package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contracts of {@link ServiceOfferingRepository} and {@link ProductRepository}, including the price
 * history. Subclasses provide empty repositories.
 */
public abstract class AbstractCatalogRepositoriesContractTest {

    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate JUN_10 = LocalDate.of(2026, 6, 10);

    protected abstract ServiceOfferingRepository newServices();

    protected abstract ProductRepository newProducts();

    @Test
    void servicesCrudAndOrder() {
        ServiceOfferingRepository repo = newServices();
        ServiceOffering barba = new ServiceOffering("Barba", true);
        ServiceOffering corte = new ServiceOffering("Corte", true);
        ServiceOffering acabamento = new ServiceOffering("acabamento", false);
        repo.save(corte);
        repo.save(barba);
        repo.save(acabamento);
        assertTrue(corte.id() > 0);
        assertNotEquals(corte.id(), barba.id());
        assertEquals(List.of("acabamento", "Barba", "Corte"),
                repo.findAll().stream().map(ServiceOffering::name).toList(), "ordered by name");
        assertNull(repo.findById(999));

        ServiceOffering renamed = new ServiceOffering("Corte social", false);
        renamed.assignId(corte.id());
        repo.update(renamed);
        assertEquals("Corte social", repo.findById(corte.id()).name());

        repo.delete(barba.id());
        assertFalse(repo.exists(barba.id()));
        assertEquals(2, repo.findAll().size());
    }

    @Test
    void servicePriceHistoryIsPersistedWithIds() {
        ServiceOfferingRepository repo = newServices();
        ServiceOffering corte = new ServiceOffering("Corte", true);
        repo.save(corte);
        assertEquals(0, repo.priceHistory(corte.id()).size(), "no price yet");

        PriceHistory<ServicePriceEntry> h = repo.priceHistory(corte.id());
        h.changePrice(ServicePriceEntry.opening(JAN_1, Money.ofCents(3500), 30, 10));
        repo.savePriceHistory(corte.id(), h);
        assertTrue(h.current().id() > 0, "new entry got an id");

        PriceHistory<ServicePriceEntry> h2 = repo.priceHistory(corte.id());
        h2.changePrice(ServicePriceEntry.opening(JUN_10, Money.ofCents(4000), 40, 10));
        repo.savePriceHistory(corte.id(), h2);

        PriceHistory<ServicePriceEntry> loaded = repo.priceHistory(corte.id());
        assertEquals(2, loaded.size());
        assertEquals(Money.ofCents(4000), loaded.current().price());
        ServicePriceEntry first = loaded.entries().get(0);
        assertEquals(JUN_10, first.endDate(), "the old entry was closed and persisted");
        assertFalse(first.active());
        assertNotEquals(first.id(), loaded.current().id());
    }

    @Test
    void loadedHistoryIsACopy() {
        ServiceOfferingRepository repo = newServices();
        ServiceOffering corte = new ServiceOffering("Corte", true);
        repo.save(corte);
        PriceHistory<ServicePriceEntry> h = repo.priceHistory(corte.id());
        h.changePrice(ServicePriceEntry.opening(JAN_1, Money.ofCents(3500), 30, 0));
        repo.savePriceHistory(corte.id(), h);

        PriceHistory<ServicePriceEntry> loaded = repo.priceHistory(corte.id());
        loaded.changePrice(ServicePriceEntry.opening(JUN_10, Money.ofCents(9900), 30, 0));
        assertEquals(1, repo.priceHistory(corte.id()).size(), "not persisted until savePriceHistory");
        assertEquals(Money.ofCents(3500), repo.priceHistory(corte.id()).current().price());
    }

    @Test
    void deletingAServiceRemovesItsHistory() {
        ServiceOfferingRepository repo = newServices();
        ServiceOffering corte = new ServiceOffering("Corte", true);
        repo.save(corte);
        PriceHistory<ServicePriceEntry> h = repo.priceHistory(corte.id());
        h.changePrice(ServicePriceEntry.opening(JAN_1, Money.ofCents(3500), 30, 0));
        repo.savePriceHistory(corte.id(), h);
        repo.delete(corte.id());
        assertFalse(repo.exists(corte.id()));
    }

    @Test
    void productsCrudOrderAndHistory() {
        ProductRepository repo = newProducts();
        Product pomada = new Product("Pomada", "Finalizadores", true);
        Product cera = new Product("Cera", null, true);
        repo.save(pomada);
        repo.save(cera);
        assertEquals(List.of("Cera", "Pomada"), repo.findAll().stream().map(Product::name).toList());
        assertEquals("Finalizadores", repo.findById(pomada.id()).category());

        PriceHistory<ProductPriceEntry> h = repo.priceHistory(pomada.id());
        h.changePrice(ProductPriceEntry.opening(JAN_1, Money.ofCents(4500), Money.ofCents(2000), 5));
        repo.savePriceHistory(pomada.id(), h);
        ProductPriceEntry current = repo.priceHistory(pomada.id()).current();
        assertEquals(Money.ofCents(4500), current.salePrice());
        assertEquals(Money.ofCents(2000), current.costPrice());
        assertTrue(current.id() > 0);

        Product renamed = new Product("Pomada matte", "Finalizadores", false);
        renamed.assignId(pomada.id());
        repo.update(renamed);
        assertFalse(repo.findById(pomada.id()).active());
        repo.delete(cera.id());
        assertFalse(repo.exists(cera.id()));
    }
}
