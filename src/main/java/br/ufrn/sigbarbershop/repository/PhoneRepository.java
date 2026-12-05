package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Phone;
import java.util.List;

/**
 * Phone numbers ({@code TELEFONE}); key {@code (personId, number)}. Abstract state as in
 * {@link PersonRepository}: data group {@code contents}, {@code count} = number of phones.
 */
public interface PhoneRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    /** The phone {@code (personId, number)}, or {@code null}. */
    //@ public normal_behavior
    //@   requires number != null;
    //@   ensures \result == null || (\result.personId() == personId && \result.number().equals(number));
    //@ spec_pure
    /*@ nullable @*/ Phone find(int personId, String number);

    //@ public normal_behavior
    //@   requires number != null;
    //@   ensures \result == (find(personId, number) != null);
    //@ pure
    boolean exists(int personId, String number);

    /** Phones of a person, ordered by number ({@code ORDER BY telefone}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Phone> findByPerson(int personId);

    /** Inserts a phone; the person must exist (checked by the service, 404). */
    //@ public normal_behavior
    //@   requires phone != null && !exists(phone.personId(), phone.number());
    //@   assignable contents;
    //@   ensures exists(phone.personId(), phone.number());
    //@   ensures count == \old(count) + 1;
    void save(Phone phone);

    /** Changes the number of an existing phone (the key changes). */
    //@ public normal_behavior
    //@   requires oldNumber != null && newNumber != null;
    //@   requires exists(personId, oldNumber);
    //@   requires oldNumber.equals(newNumber) || !exists(personId, newNumber);
    //@   assignable contents;
    //@   ensures exists(personId, newNumber);
    //@   ensures oldNumber.equals(newNumber) || !exists(personId, oldNumber);
    //@   ensures count == \old(count);
    void changeNumber(int personId, String oldNumber, String newNumber);

    //@ public normal_behavior
    //@   requires number != null && exists(personId, number);
    //@   assignable contents;
    //@   ensures !exists(personId, number);
    //@   ensures count == \old(count) - 1;
    void delete(int personId, String number);
}
