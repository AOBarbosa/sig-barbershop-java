package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import java.util.List;

/**
 * Phones (routes #8, #12–#15). The key is (person, number). A duplicate gives 409 "Telefone ja
 * cadastrado para esta pessoa" instead of the original 500 (finding N9).
 */
public final class PhoneService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ PhoneRepository phones;
    private final /*@ spec_public @*/ PersonRepository people;

    public PhoneService(TransactionRunner tx, PhoneRepository phones, PersonRepository people) {
        this.tx = tx;
        this.phones = phones;
        this.people = people;
    }

    /** {@code GET /pessoas/{id}/telefones}: ordered by number; 404 "Pessoa nao encontrada". */
    //@ public normal_behavior
    //@   requires people.exists(personId);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !people.exists(personId);
    //@   signals_only NotFoundException;
    public List<Phone> listByPerson(int personId) {
        return tx.inTransaction(() -> {
            requirePerson(personId);
            return phones.findByPerson(personId);
        });
    }

    /** {@code GET /telefones/{pessoa_id}/{telefone}}; 404 "Telefone nao encontrado". */
    //@ public normal_behavior
    //@   requires number != null && phones.exists(personId, number);
    //@   ensures \result.personId() == personId;
    //@ also
    //@ public exceptional_behavior
    //@   requires number != null && !phones.exists(personId, number);
    //@   signals_only NotFoundException;
    public Phone get(int personId, String number) {
        return tx.inTransaction(() -> require(personId, number));
    }

    /** {@code POST /telefones}: 404 person; 409 duplicate (N9). */
    //@ public normal_behavior
    //@   requires number != null && people.exists(personId) && !phones.exists(personId, number);
    //@   ensures phones.exists(personId, number);
    //@ also
    //@ public exceptional_behavior
    //@   requires number != null && !people.exists(personId);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires number != null && people.exists(personId) && phones.exists(personId, number);
    //@   signals_only ConflictException;
    public Phone create(int personId, String number) {
        return tx.inTransaction(() -> {
            requirePerson(personId);
            if (phones.exists(personId, number)) {
                throw new ConflictException(DomainMessages.PHONE_TAKEN);
            }
            Phone phone = new Phone(personId, number);
            phones.save(phone);
            return phone;
        });
    }

    /**
     * {@code PUT /telefones/{pessoa_id}/{telefone}}: {@code newNumber == null} (not sent) keeps it;
     * 404 "Telefone nao encontrado"; 409 when the new number already exists for the person (N9).
     */
    //@ public behavior
    //@   requires number != null;
    //@   ensures \result.personId() == personId;
    //@   ensures phones.exists(personId, \result.number());
    //@   signals_only NotFoundException, ConflictException;
    //@   signals (NotFoundException e) !phones.exists(personId, number);
    public Phone update(int personId, String number, /*@ nullable @*/ String newNumber) {
        return tx.inTransaction(() -> {
            Phone stored = require(personId, number);
            if (newNumber == null || newNumber.equals(number)) {
                return stored;
            }
            if (phones.exists(personId, newNumber)) {
                throw new ConflictException(DomainMessages.PHONE_TAKEN);
            }
            phones.changeNumber(personId, number, newNumber);
            return new Phone(personId, newNumber);
        });
    }

    /** {@code DELETE /telefones/{pessoa_id}/{telefone}}; 404. */
    //@ public normal_behavior
    //@   requires number != null && phones.exists(personId, number);
    //@   ensures !phones.exists(personId, number);
    //@ also
    //@ public exceptional_behavior
    //@   requires number != null && !phones.exists(personId, number);
    //@   signals_only NotFoundException;
    public void delete(int personId, String number) {
        tx.<Void>inTransaction(() -> {
            require(personId, number);
            phones.delete(personId, number);
            return null;
        });
    }

    private Phone require(int personId, String number) {
        Phone phone = phones.find(personId, number);
        if (phone == null) {
            throw new NotFoundException(DomainMessages.PHONE_NOT_FOUND);
        }
        return phone;
    }

    private void requirePerson(int personId) {
        if (!people.exists(personId)) {
            throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
        }
    }
}
