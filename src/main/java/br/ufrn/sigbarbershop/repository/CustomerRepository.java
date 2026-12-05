package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Customer;
import java.util.List;

/**
 * Customers ({@code CLIENTE}); the id is the person's id. Abstract state as in
 * {@link PersonRepository}. Links that block a deletion (409 "Cliente possui atendimentos, vendas
 * ou historico de pontos") are queried on {@link AppointmentRepository#existsByClient},
 * {@link SaleRepository#existsByClient} and {@link PointsMovementRepository#existsByClient}.
 */
public interface CustomerRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Customer findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All customers, ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Customer> findAll();

    /** Registers the customer role of an existing person (409 if already a customer). */
    //@ public normal_behavior
    //@   requires customer != null && !exists(customer.id());
    //@   assignable contents;
    //@   ensures exists(customer.id());
    //@   ensures count == \old(count) + 1;
    void save(Customer customer);

    //@ public normal_behavior
    //@   requires customer != null && exists(customer.id());
    //@   assignable contents;
    //@   ensures exists(customer.id());
    //@   ensures count == \old(count);
    void update(Customer customer);

    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);
}
