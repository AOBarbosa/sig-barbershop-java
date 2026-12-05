package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.AvailabilityPolicy;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Availabilities and busy slots (routes #29, #30, #36–#39). Every operation runs in a transaction.
 *
 * <ul>
 *   <li>Overlap with another availability of the same barber and day, inactive ones included
 *       (finding N11, parity): 409 "Barbeiro ja possui disponibilidade sobreposta neste dia".</li>
 *   <li>{@code hora_fim <= hora_inicio}: 422 "hora_fim deve ser posterior a hora_inicio".</li>
 *   <li>{@code ativo} sent on creation is respected (decision D5/N8; the original always stored 1).</li>
 * </ul>
 */
public final class AvailabilityService {

    /**
     * How far before {@code inicio} the busy-slot query looks for appointments that started earlier
     * but still cover the window (fix P3). {@code findActiveByBarberBetween} filters by start; no
     * appointment lasts a day.
     */
    static final int BUSY_LOOKBACK_HOURS = 24;

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ AvailabilityRepository availabilities;
    private final /*@ spec_public @*/ BarberRepository barbers;
    private final /*@ spec_public @*/ AppointmentRepository appointments;

    public AvailabilityService(TransactionRunner tx, AvailabilityRepository availabilities,
                               BarberRepository barbers, AppointmentRepository appointments) {
        this.tx = tx;
        this.availabilities = availabilities;
        this.barbers = barbers;
        this.appointments = appointments;
    }

    /** {@code GET /disponibilidades/{id}}; 404 "Disponibilidade nao encontrada". */
    //@ public normal_behavior
    //@   requires availabilities.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !availabilities.exists(id);
    //@   signals_only NotFoundException;
    public Availability get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /**
     * {@code GET /barbeiros/{id}/disponibilidades}: active and inactive, SEGUNDA..DOMINGO then
     * {@code hora_inicio}; 404 "Barbeiro nao encontrado".
     */
    //@ public normal_behavior
    //@   requires barbers.exists(barberId);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !barbers.exists(barberId);
    //@   signals_only NotFoundException;
    public List<Availability> listByBarber(int barberId) {
        return tx.inTransaction(() -> {
            requireBarber(barberId);
            return availabilities.findByBarber(barberId);
        });
    }

    /** {@code POST /disponibilidades}: 404 barber; 422 range; 409 overlap. */
    //@ public behavior
    //@   requires day != null && start != null && end != null;
    //@   ensures \result.id() > 0 && \result.barberId() == barberId && \result.active() == active;
    //@   signals_only NotFoundException, BusinessRuleException, ConflictException;
    //@   signals (NotFoundException e) !barbers.exists(barberId);
    public Availability create(int barberId, DayOfWeekPt day, LocalTime start, LocalTime end, boolean active) {
        return tx.inTransaction(() -> {
            requireBarber(barberId);
            Availability candidate = Availability.of(barberId, day, start, end, active);
            requireNoOverlap(candidate, 0);
            availabilities.save(candidate);
            return candidate;
        });
    }

    /**
     * {@code PUT /disponibilidades/{id}} (partial): 404 availability (or the new barber); 422
     * range; 409 overlap with the <b>other</b> availabilities of the barber.
     */
    //@ public behavior
    //@   requires changes != null;
    //@   ensures \result.id() == id;
    //@   signals_only NotFoundException, BusinessRuleException, ConflictException;
    //@   signals (NotFoundException e) !availabilities.exists(id)
    //@                                 || (changes.barberId() != null && !barbers.exists(changes.barberId()));
    public Availability update(int id, AvailabilityUpdate changes) {
        return tx.inTransaction(() -> {
            Availability stored = require(id);
            int barberId = changes.barberId() != null ? changes.barberId() : stored.barberId();
            if (barberId != stored.barberId()) {
                requireBarber(barberId);
            }
            Availability updated = Availability.of(barberId,
                    changes.day() != null ? changes.day() : stored.day(),
                    changes.start() != null ? changes.start() : stored.start(),
                    changes.end() != null ? changes.end() : stored.end(),
                    changes.active() != null ? changes.active() : stored.active());
            requireNoOverlap(updated, id);
            updated.assignId(id);
            availabilities.update(updated);
            return updated;
        });
    }

    /** {@code DELETE /disponibilidades/{id}}; 404. */
    //@ public normal_behavior
    //@   requires availabilities.exists(id);
    //@   ensures !availabilities.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !availabilities.exists(id);
    //@   signals_only NotFoundException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            availabilities.delete(id);
            return null;
        });
    }

    /**
     * {@code GET /barbeiros/{id}/horarios-ocupados?inicio=&fim=}: starts to hide in the booking grid,
     * {@code inicio <= x <= fim}, ascending. Besides the start of each non-cancelled appointment (as
     * in the original), includes the 30-minute grid starts covered by long appointments (fix P3), also
     * for appointments that started before {@code inicio}. No 404 for an unknown barber (parity).
     */
    //@ public normal_behavior
    //@   requires from != null && to != null;
    //@   ensures \result != null;
    public List<LocalDateTime> busySlots(int barberId, LocalDateTime from, LocalDateTime to) {
        return tx.inTransaction(() -> {
            List<Appointment> found = appointments.findActiveByBarberBetween(
                    barberId, from.minusHours(BUSY_LOOKBACK_HOURS), to);
            return AvailabilityPolicy.occupiedSlotStarts(found.toArray(new Appointment[0]), from, to);
        });
    }

    /** 409 when {@code candidate} overlaps another availability of its barber ({@code ownId} excluded). */
    private void requireNoOverlap(Availability candidate, int ownId) {
        List<Availability> others = new ArrayList<>();
        for (Availability a : availabilities.findByBarber(candidate.barberId())) {
            if (a.id() != ownId) {
                others.add(a);
            }
        }
        if (AvailabilityPolicy.overlapsAny(candidate, others.toArray(new Availability[0]))) {
            throw new ConflictException(DomainMessages.AVAILABILITY_OVERLAP);
        }
    }

    private Availability require(int id) {
        Availability availability = availabilities.findById(id);
        if (availability == null) {
            throw new NotFoundException(DomainMessages.AVAILABILITY_NOT_FOUND);
        }
        return availability;
    }

    private void requireBarber(int barberId) {
        if (!barbers.exists(barberId)) {
            throw new NotFoundException(DomainMessages.BARBER_NOT_FOUND);
        }
    }
}
