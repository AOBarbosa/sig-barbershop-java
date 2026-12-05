package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contract of {@link SaleRepository}; subclasses provide an empty repository. */
public abstract class AbstractSaleRepositoryContractTest {

    protected abstract SaleRepository newRepository();

    private SaleRepository repo;

    @BeforeEach
    void setUp() {
        repo = newRepository();
    }

    private Sale saved(int client, int cashier, LocalDateTime when, int... products) {
        Sale s = new Sale(client, cashier, when, PaymentMethod.PIX, Money.ofCents(100));
        for (int p : products) {
            s.addItem(p, 2, Money.ofCents(1000));
        }
        repo.save(s);
        return s;
    }

    @Test
    void saveAssignsIdsAndKeepsLinesAndDiscount() {
        Sale a = saved(1, 5, LocalDateTime.of(2026, 6, 10, 9, 0), 1, 2);
        Sale b = saved(1, 5, LocalDateTime.of(2026, 6, 10, 9, 0));
        assertTrue(a.id() > 0);
        assertNotEquals(a.id(), b.id());
        Sale loaded = repo.findById(a.id());
        assertEquals(2, loaded.itemCount());
        assertEquals(Money.ofCents(100), loaded.discount());
        assertEquals(Money.ofCents(3900), loaded.total(), "Σ items − discount (D5/N5)");
        assertEquals(PaymentMethod.PIX, loaded.paymentMethod());
        assertNull(repo.findById(999));
    }

    @Test
    void statusAndLinesPersistThroughUpdate() {
        Sale a = saved(1, 5, LocalDateTime.of(2026, 6, 10, 9, 0), 1);
        Sale loaded = repo.findById(a.id());
        loaded.addItem(2, 1, Money.ofCents(500));
        loaded.changeStatus(SaleStatus.PAGA);
        assertEquals(SaleStatus.ABERTA, repo.findById(a.id()).status());
        repo.update(loaded);
        Sale reloaded = repo.findById(a.id());
        assertEquals(SaleStatus.PAGA, reloaded.status());
        assertEquals(2, reloaded.itemCount());
    }

    @Test
    void findAllIsNewestFirst() {
        Sale older = saved(1, 5, LocalDateTime.of(2026, 6, 9, 9, 0));
        Sale newer = saved(1, 5, LocalDateTime.of(2026, 6, 11, 9, 0));
        Sale sameTime = saved(2, 5, LocalDateTime.of(2026, 6, 11, 9, 0));
        assertEquals(List.of(sameTime.id(), newer.id(), older.id()),
                repo.findAll().stream().map(Sale::id).toList(), "date desc, then id desc");
    }

    @Test
    void linkChecksAndDelete() {
        Sale a = saved(1, 5, LocalDateTime.of(2026, 6, 10, 9, 0), 7);
        assertTrue(repo.existsByClient(1));
        assertTrue(repo.existsByCashier(5));
        assertTrue(repo.existsByProduct(7));
        assertFalse(repo.existsByClient(2));
        assertFalse(repo.existsByCashier(6));
        assertFalse(repo.existsByProduct(8));
        repo.delete(a.id());
        assertFalse(repo.exists(a.id()));
        assertFalse(repo.existsByProduct(7));
    }
}
