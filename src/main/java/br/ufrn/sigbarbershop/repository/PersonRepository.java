package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Person;
import java.util.List;

/**
 * People ({@code PESSOA}) and their password hashes.
 *
 * <p>Abstract state (docs/jml-guidelines.md §6): the data group {@code contents} holds everything
 * stored; {@code count} is the number of people. The in-memory and JDBC implementations give
 * {@code count} a {@code represents} clause and put their fields {@code in contents}, so these
 * contracts hold for both. Lookups return fresh or shared objects depending on the
 * implementation: compare by id, never by reference.
 */
public interface PersonRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    /** The person with this id, or {@code null}. */
    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Person findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** Everyone, ordered by name ({@code ORDER BY nome}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Person> findAll();

    /** The person with this CPF, or {@code null} (CPF is unique). */
    //@ public normal_behavior
    //@   requires cpf != null;
    //@   ensures \result == null || (\result.cpf() != null && \result.cpf().equals(cpf));
    //@ spec_pure
    /*@ nullable @*/ Person findByCpf(String cpf);

    /** The person with this e-mail, or {@code null} (e-mail is unique). */
    //@ public normal_behavior
    //@   requires email != null;
    //@   ensures \result == null || (\result.email() != null && \result.email().equals(email));
    //@ spec_pure
    /*@ nullable @*/ Person findByEmail(String email);

    /** Inserts a new person and assigns its id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires person != null && person.id() == 0;
    //@   assignable contents, person.id;
    //@   ensures person.id() > 0;
    //@   ensures !\old(exists(person.id()));
    //@   ensures exists(person.id());
    //@   ensures count == \old(count) + 1;
    void save(Person person);

    /** Replaces the stored data of {@code person.id()} (the password hash is kept). */
    //@ public normal_behavior
    //@   requires person != null && person.id() > 0 && exists(person.id());
    //@   assignable contents;
    //@   ensures exists(person.id());
    //@   ensures count == \old(count);
    void update(Person person);

    /** Removes the person (phones cascade). Links (customer, barber, cashier) are checked by the service (409). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);

    /** Stored password hash ({@code senha_hash}), or {@code null} when the person has no login. */
    //@ public normal_behavior
    //@   requires exists(id);
    //@ spec_pure
    /*@ nullable @*/ String passwordHash(int id);

    //@ public normal_behavior
    //@   requires hash != null && exists(id);
    //@   assignable contents;
    //@   ensures hash.equals(passwordHash(id));
    //@   ensures count == \old(count);
    void setPasswordHash(int id, String hash);
}
