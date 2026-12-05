package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.PersonRepository;

/**
 * Person rules shared by the services that create or edit people (barbers here; people, customers
 * and registration in #23): CPF and e-mail unique (409, CPF checked first, as in the original) and
 * merging a partial update.
 */
final class PersonRules {

    private PersonRules() {
    }

    /**
     * 409 "CPF ja cadastrado" / "Email ja cadastrado" when another person ({@code id != ownId})
     * already uses the value. {@code null} values are never taken (the UNIQUE columns accept many
     * NULLs). {@code ownId == 0} for a new person.
     */
    //@ requires people != null && ownId >= 0;
    //@ signals_only ConflictException;
    static void requireUnique(PersonRepository people, /*@ nullable @*/ String cpf,
                              /*@ nullable @*/ String email, int ownId) {
        if (cpf != null) {
            Person other = people.findByCpf(cpf);
            if (other != null && other.id() != ownId) {
                throw new ConflictException(DomainMessages.CPF_TAKEN);
            }
        }
        if (email != null) {
            Person other = people.findByEmail(email);
            if (other != null && other.id() != ownId) {
                throw new ConflictException(DomainMessages.EMAIL_TAKEN);
            }
        }
    }

    /** New, unsaved person. */
    //@ requires data != null;
    //@ ensures \result.id() == 0;
    static Person newPerson(PersonData data) {
        return new Person(data.name(), data.cpf(), data.email(), data.birthDate(), data.admin());
    }

    /** {@code stored} with the fields sent in {@code changes}; same id. */
    //@ requires stored != null && changes != null && stored.id() > 0;
    //@ ensures \result.id() == stored.id();
    static Person merge(Person stored, PersonUpdate changes) {
        Person merged = new Person(
                changes.name() != null ? changes.name() : stored.name(),
                changes.clearCpf() ? null : changes.cpf() != null ? changes.cpf() : stored.cpf(),
                changes.clearEmail() ? null : changes.email() != null ? changes.email() : stored.email(),
                changes.clearBirthDate() ? null
                        : changes.birthDate() != null ? changes.birthDate() : stored.birthDate(),
                changes.admin() != null ? changes.admin() : stored.admin());
        merged.assignId(stored.id());
        return merged;
    }
}
