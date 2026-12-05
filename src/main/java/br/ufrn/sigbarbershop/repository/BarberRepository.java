package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Barber;
import java.util.List;

/**
 * Barbers ({@code BARBEIRO}); the id is the person's id. Abstract state as in
 * {@link PersonRepository}. A barber with appointments cannot be deleted
 * ({@link AppointmentRepository#existsByBarber}, 409); availabilities cascade.
 */
public interface BarberRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Barber findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All barbers, ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Barber> findAll();

    /** Registers the barber role of an existing person (409 if already a barber). */
    //@ public normal_behavior
    //@   requires barber != null && !exists(barber.id());
    //@   assignable contents;
    //@   ensures exists(barber.id());
    //@   ensures count == \old(count) + 1;
    void save(Barber barber);

    //@ public normal_behavior
    //@   requires barber != null && exists(barber.id());
    //@   assignable contents;
    //@   ensures exists(barber.id());
    //@   ensures count == \old(count);
    void update(Barber barber);

    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);
}
