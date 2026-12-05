package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Cashier;
import java.util.List;

/**
 * Cashiers ({@code CAIXA}); the id is the person's id. Abstract state as in
 * {@link PersonRepository}. A cashier with sales cannot be deleted
 * ({@link SaleRepository#existsByCashier}, 409).
 */
public interface CashierRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Cashier findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All cashiers, ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Cashier> findAll();

    /** Registers the cashier role of an existing person (409 if already a cashier). */
    //@ public normal_behavior
    //@   requires cashier != null && !exists(cashier.id());
    //@   assignable contents;
    //@   ensures exists(cashier.id());
    //@   ensures count == \old(count) + 1;
    void save(Cashier cashier);

    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);
}
