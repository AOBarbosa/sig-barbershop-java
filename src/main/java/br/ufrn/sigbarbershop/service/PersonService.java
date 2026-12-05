package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.AccessPolicy;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.ForbiddenException;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.domain.ResponseMasking.PersonVisibility;
import br.ufrn.sigbarbershop.domain.ResponseMasking;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import java.util.ArrayList;
import java.util.List;

/**
 * People (routes #6, #7, #9–#11) with fix P1 (MIGRATION_PLAN §4.2), without changing the contract:
 * <ul>
 *   <li>reading: staff see everyone; anonymous callers and clients see <b>only barbers</b>, with
 *       {@code cpf}, {@code email} and {@code data_nascimento} null and {@code admin=false} (the
 *       public booking page still calls {@code GET /pessoas} for the barbers' names);</li>
 *   <li>writing (staff, checked by the HTTP layer): creating or changing a person with
 *       {@code admin=true}, or changing the {@code admin} field, requires admin (403).</li>
 * </ul>
 * CPF and e-mail unique (409); a person with a role cannot be deleted (409); phones cascade.
 */
public final class PersonService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ PersonRepository people;
    private final /*@ spec_public @*/ PhoneRepository phones;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ BarberRepository barbers;
    private final /*@ spec_public @*/ CashierRepository cashiers;

    public PersonService(TransactionRunner tx, PersonRepository people, PhoneRepository phones,
                         CustomerRepository customers, BarberRepository barbers, CashierRepository cashiers) {
        this.tx = tx;
        this.people = people;
        this.phones = phones;
        this.customers = customers;
        this.barbers = barbers;
        this.cashiers = cashiers;
    }

    /** {@code GET /pessoas}: ordered by name, filtered and masked for {@code viewer} (P1). */
    //@ public normal_behavior
    //@   requires viewer != null;
    //@   ensures \result != null;
    public List<Person> list(Role viewer) {
        return tx.inTransaction(() -> {
            List<Person> out = new ArrayList<>();
            for (Person p : people.findAll()) {
                Person visible = visibleTo(viewer, p);
                if (visible != null) {
                    out.add(visible);
                }
            }
            return out;
        });
    }

    /** {@code GET /pessoas/{id}}: 404 "Pessoa nao encontrada", also when hidden from {@code viewer} (P1). */
    //@ public behavior
    //@   requires viewer != null;
    //@   ensures \result.id() == id;
    //@   signals_only NotFoundException;
    public Person get(int id, Role viewer) {
        return tx.inTransaction(() -> {
            Person visible = visibleTo(viewer, require(id));
            if (visible == null) {
                throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
            }
            return visible;
        });
    }

    /** {@code POST /pessoas}: 403 if {@code admin=true} and the actor is not admin; 409 CPF / e-mail. */
    //@ public behavior
    //@   requires data != null && actor != null;
    //@   ensures \result.id() > 0 && people.exists(\result.id());
    //@   signals_only ForbiddenException, UnauthorizedException, ConflictException;
    public Person create(PersonData data, Role actor) {
        return tx.inTransaction(() -> {
            AccessPolicy.requireAdminToTouchAdminFlag(actor, data.admin());
            PersonRules.requireUnique(people, data.cpf(), data.email(), 0);
            Person person = PersonRules.newPerson(data);
            people.save(person);
            return person;
        });
    }

    /**
     * {@code PUT /pessoas/{id}} (partial): 404; 403 when it sets {@code admin=true} or changes the
     * flag and the actor is not admin; 409 CPF / e-mail used by someone else. The password is kept.
     */
    //@ public behavior
    //@   requires changes != null && actor != null;
    //@   ensures \result.id() == id;
    //@   signals_only NotFoundException, ForbiddenException, UnauthorizedException, ConflictException;
    //@   signals (NotFoundException e) !people.exists(id);
    public Person update(int id, PersonUpdate changes, Role actor) {
        return tx.inTransaction(() -> {
            Person stored = require(id);
            Boolean admin = changes.admin();
            AccessPolicy.requireAdminToTouchAdminFlag(actor,
                    admin != null && (admin || admin != stored.admin()));
            if (!changes.changesAnything()) {
                return stored;
            }
            Person merged = PersonRules.merge(stored, changes);
            PersonRules.requireUnique(people, merged.cpf(), merged.email(), id);
            people.update(merged);
            return merged;
        });
    }

    /**
     * {@code DELETE /pessoas/{id}}: 404; 409 "Pessoa possui vinculos (cliente, barbeiro ou caixa)";
     * otherwise removes the person and its phones.
     */
    //@ public normal_behavior
    //@   requires people.exists(id) && !customers.exists(id) && !barbers.exists(id) && !cashiers.exists(id);
    //@   ensures !people.exists(id) && phones.findByPerson(id).isEmpty();
    //@ also
    //@ public exceptional_behavior
    //@   requires !people.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires people.exists(id) && (customers.exists(id) || barbers.exists(id) || cashiers.exists(id));
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (customers.exists(id) || barbers.exists(id) || cashiers.exists(id)) {
                throw new ConflictException(DomainMessages.PERSON_HAS_LINKS);
            }
            for (Phone phone : phones.findByPerson(id)) {
                phones.delete(id, phone.number());
            }
            people.delete(id);
            return null;
        });
    }

    /** {@code person} as {@code viewer} may see it, or {@code null} when hidden (P1). */
    private /*@ nullable @*/ Person visibleTo(Role viewer, Person person) {
        PersonVisibility visibility = ResponseMasking.personVisibility(viewer, barbers.exists(person.id()));
        switch (visibility) {
            case FULL:
                return person;
            case MASKED:
                Person masked = new Person(person.name(), null, null, null, false);
                masked.assignId(person.id());
                return masked;
            default:
                return null;
        }
    }

    private Person require(int id) {
        Person person = people.findById(id);
        if (person == null) {
            throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
        }
        return person;
    }
}
