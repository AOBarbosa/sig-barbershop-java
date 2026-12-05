package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Availability;
import java.util.List;

/**
 * Barber availabilities ({@code DISPONIBILIDADE}). Abstract state as in {@link PersonRepository}.
 * Overlap between availabilities of the same barber and day (409) is checked by the service with
 * {@code AvailabilityPolicy} over {@link #findByBarber}, inactive ones included (finding N11).
 */
public interface AvailabilityRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Availability findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /**
     * Availabilities of a barber, active and inactive, ordered by day of week (SEGUNDA..DOMINGO)
     * and then start time ({@code ORDER BY FIELD(dia_semana, ...), hora_inicio}).
     */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Availability> findByBarber(int barberId);

    /** Inserts and assigns the id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires availability != null && availability.id() == 0;
    //@   assignable contents, availability.id;
    //@   ensures availability.id() > 0;
    //@   ensures !\old(exists(availability.id()));
    //@   ensures exists(availability.id());
    //@   ensures count == \old(count) + 1;
    void save(Availability availability);

    //@ public normal_behavior
    //@   requires availability != null && availability.id() > 0 && exists(availability.id());
    //@   assignable contents;
    //@   ensures exists(availability.id());
    //@   ensures count == \old(count);
    void update(Availability availability);

    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);
}
