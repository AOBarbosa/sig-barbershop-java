package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contracts of the person-role repositories ({@link CustomerRepository},
 * {@link CashierRepository}, {@link BarberRepository}): the id is the person's id, lists are
 * ordered by id. Subclasses provide empty repositories.
 */
public abstract class AbstractRoleRepositoriesContractTest {

    protected abstract CustomerRepository newCustomers();

    protected abstract CashierRepository newCashiers();

    protected abstract BarberRepository newBarbers();

    @Test
    void customers() {
        CustomerRepository repo = newCustomers();
        repo.save(new Customer(3, "corte baixo", null));
        repo.save(new Customer(1, null, "alergia"));
        assertTrue(repo.exists(3));
        assertNull(repo.findById(2));
        assertEquals("corte baixo", repo.findById(3).preferences());
        assertEquals(List.of(1, 3), repo.findAll().stream().map(Customer::id).toList(), "ordered by id");

        repo.update(new Customer(3, "degradê", "x"));
        assertEquals("degradê", repo.findById(3).preferences());
        repo.delete(3);
        assertFalse(repo.exists(3));
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void cashiers() {
        CashierRepository repo = newCashiers();
        repo.save(new Cashier(5));
        repo.save(new Cashier(2));
        assertTrue(repo.exists(5));
        assertNull(repo.findById(9));
        assertEquals(List.of(2, 5), repo.findAll().stream().map(Cashier::id).toList());
        repo.delete(5);
        assertFalse(repo.exists(5));
    }

    @Test
    void barbers() {
        BarberRepository repo = newBarbers();
        repo.save(new Barber(8, "Zé", Percentage.ofHundredths(3500)));
        repo.save(new Barber(6, "Marcão", Percentage.ofHundredths(4000)));
        repo.save(new Barber(7, null, null));
        assertEquals(List.of(6, 7, 8), repo.findAll().stream().map(Barber::id).toList());
        assertEquals(Percentage.ofHundredths(3500), repo.findById(8).commission());
        assertNull(repo.findById(7).commission());

        repo.update(new Barber(7, "Novo", Percentage.ofHundredths(4500)));
        assertEquals("Novo", repo.findById(7).nickname());
        repo.delete(6);
        assertFalse(repo.exists(6));
        assertNull(repo.findById(6));
    }
}
