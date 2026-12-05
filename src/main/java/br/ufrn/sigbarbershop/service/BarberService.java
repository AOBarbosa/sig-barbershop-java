package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import java.util.List;

/**
 * Barbers (routes #27, #28, #31–#35). Every operation runs in a transaction; the {@code /completo}
 * routes write the person and the barber in the same one. Hiding the commission from non-admins is
 * the HTTP layer's job.
 */
public final class BarberService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ BarberRepository barbers;
    private final /*@ spec_public @*/ PersonRepository people;
    private final /*@ spec_public @*/ AvailabilityRepository availabilities;
    private final /*@ spec_public @*/ AppointmentRepository appointments;

    public BarberService(TransactionRunner tx, BarberRepository barbers, PersonRepository people,
                         AvailabilityRepository availabilities, AppointmentRepository appointments) {
        this.tx = tx;
        this.barbers = barbers;
        this.people = people;
        this.availabilities = availabilities;
        this.appointments = appointments;
    }

    /** {@code GET /barbeiros}: ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<Barber> list() {
        return tx.inTransaction(barbers::findAll);
    }

    /** {@code GET /barbeiros/{id}}; 404 "Barbeiro nao encontrado". */
    //@ public normal_behavior
    //@   requires barbers.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !barbers.exists(id);
    //@   signals_only NotFoundException;
    public Barber get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /**
     * {@code POST /barbeiros}: gives the barber role to an existing person. 404 "Pessoa nao
     * encontrada"; 409 "Pessoa ja esta cadastrada como barbeiro".
     */
    //@ public normal_behavior
    //@   requires people.exists(personId) && !barbers.exists(personId);
    //@   ensures \result.id() == personId && barbers.exists(personId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !people.exists(personId);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires people.exists(personId) && barbers.exists(personId);
    //@   signals_only ConflictException;
    public Barber create(int personId, /*@ nullable @*/ String nickname, /*@ nullable @*/ Percentage commission) {
        return tx.inTransaction(() -> {
            if (!people.exists(personId)) {
                throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
            }
            if (barbers.exists(personId)) {
                throw new ConflictException(DomainMessages.ALREADY_BARBER);
            }
            Barber barber = new Barber(personId, nickname, commission);
            barbers.save(barber);
            return barber;
        });
    }

    /** {@code POST /barbeiros/completo}: new person + barber; 409 CPF / e-mail already used. */
    //@ public behavior
    //@   requires person != null;
    //@   ensures \result.person().id() > 0 && \result.barber().id() == \result.person().id();
    //@   ensures barbers.exists(\result.barber().id());
    //@   signals_only ConflictException;
    public BarberView createComplete(PersonData person, /*@ nullable @*/ String nickname,
                                     /*@ nullable @*/ Percentage commission) {
        return tx.inTransaction(() -> {
            PersonRules.requireUnique(people, person.cpf(), person.email(), 0);
            Person saved = PersonRules.newPerson(person);
            people.save(saved);
            Barber barber = new Barber(saved.id(), nickname, commission);
            barbers.save(barber);
            return new BarberView(barber, saved);
        });
    }

    /** {@code PUT /barbeiros/{id}} (partial); 404 "Barbeiro nao encontrado". */
    //@ public normal_behavior
    //@   requires changes != null && barbers.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires changes != null && !barbers.exists(id);
    //@   signals_only NotFoundException;
    public Barber update(int id, BarberUpdate changes) {
        return tx.inTransaction(() -> applyBarber(require(id), changes));
    }

    /**
     * {@code PUT /barbeiros/{id}/completo} (partial): person and barber in one transaction. 404
     * "Barbeiro nao encontrado" / "Pessoa nao encontrada"; 409 CPF / e-mail used by someone else.
     */
    //@ public behavior
    //@   requires personChanges != null && barberChanges != null;
    //@   ensures \result.barber().id() == id && \result.person().id() == id;
    //@   signals_only NotFoundException, ConflictException;
    //@   signals (NotFoundException e) !barbers.exists(id) || !people.exists(id);
    public BarberView updateComplete(int id, PersonUpdate personChanges, BarberUpdate barberChanges) {
        return tx.inTransaction(() -> {
            Barber barber = require(id);
            Person person = people.findById(id);
            if (person == null) {
                throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
            }
            if (personChanges.changesAnything()) {
                person = PersonRules.merge(person, personChanges);
                PersonRules.requireUnique(people, person.cpf(), person.email(), id);
                people.update(person);
            }
            return new BarberView(applyBarber(barber, barberChanges), person);
        });
    }

    /**
     * {@code DELETE /barbeiros/{id}}: 404; 409 "Barbeiro possui atendimentos vinculados"; otherwise
     * removes the barber role and its availabilities ({@code ON DELETE CASCADE}). The person stays.
     */
    //@ public normal_behavior
    //@   requires barbers.exists(id) && !appointments.existsByBarber(id);
    //@   ensures !barbers.exists(id) && availabilities.findByBarber(id).isEmpty();
    //@ also
    //@ public exceptional_behavior
    //@   requires !barbers.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires barbers.exists(id) && appointments.existsByBarber(id);
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (appointments.existsByBarber(id)) {
                throw new ConflictException(DomainMessages.BARBER_HAS_APPOINTMENTS);
            }
            for (Availability a : availabilities.findByBarber(id)) {
                availabilities.delete(a.id());
            }
            barbers.delete(id);
            return null;
        });
    }

    private Barber applyBarber(Barber stored, BarberUpdate changes) {
        if (!changes.changesAnything()) {
            return stored;
        }
        Barber updated = new Barber(stored.id(),
                changes.clearNickname() ? null : changes.nickname() != null ? changes.nickname() : stored.nickname(),
                changes.clearCommission() ? null
                        : changes.commission() != null ? changes.commission() : stored.commission());
        barbers.update(updated);
        return updated;
    }

    private Barber require(int id) {
        Barber barber = barbers.findById(id);
        if (barber == null) {
            throw new NotFoundException(DomainMessages.BARBER_NOT_FOUND);
        }
        return barber;
    }
}
