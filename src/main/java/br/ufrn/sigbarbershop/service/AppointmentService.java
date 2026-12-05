package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.AvailabilityPolicy;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DateTimeInterval;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyCalculator;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Appointments (routes #52–#60): fixes P2 (state machine, also through PUT), P3 (conflict by
 * effective interval) and P7a (services only while open), with points credited on the transition to
 * {@code CONCLUIDO} (decision D1: the movement points to the appointment, no fictitious sale).
 *
 * <p>Decision D4 is applied with the options recommended in MIGRATION_PLAN §10, each behind a
 * constant so it can be switched off if the team decides otherwise:
 * <ol>
 *   <li>minimum effective duration of 30 min ({@code Appointment.MIN_DURATION_MINUTES});</li>
 *   <li>{@link #REQUIRE_END_WITHIN_AVAILABILITY}: the whole effective interval must fit in an
 *       active availability (422), not only the start as in the original;</li>
 *   <li>{@link #CHECK_SCHEDULE_ON_ADD_SERVICE}: adding a service that extends the appointment over
 *       another one gives 409 (and 422 if it leaves the availability); the appointment stays as it
 *       was;</li>
 *   <li>invalid status transition: 409 ({@code Appointment.changeStatus}).</li>
 * </ol>
 * Who may call each route (client only for themselves, etc.) is checked by the HTTP layer with
 * {@code AccessPolicy}.
 */
public final class AppointmentService {

    /** D4 sub-decision 2. {@code false}: only the start must be inside an availability (original). */
    static final boolean REQUIRE_END_WITHIN_AVAILABILITY = true;

    /** D4 sub-decision 3. {@code false}: adding a service never re-checks the schedule. */
    static final boolean CHECK_SCHEDULE_ON_ADD_SERVICE = true;

    /** How far back the conflict query looks for appointments that started earlier (see AvailabilityService). */
    private static final int CONFLICT_LOOKBACK_HOURS = AvailabilityService.BUSY_LOOKBACK_HOURS;

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ AppointmentRepository appointments;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ BarberRepository barbers;
    private final /*@ spec_public @*/ AvailabilityRepository availabilities;
    private final /*@ spec_public @*/ ServiceOfferingRepository services;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ PointsMovementRepository movements;
    private final /*@ spec_public @*/ Clock clock;

    public AppointmentService(TransactionRunner tx, AppointmentRepository appointments, CustomerRepository customers,
                              BarberRepository barbers, AvailabilityRepository availabilities,
                              ServiceOfferingRepository services, LoyaltyRuleRepository rules,
                              PointsMovementRepository movements, Clock clock) {
        this.tx = tx;
        this.appointments = appointments;
        this.customers = customers;
        this.barbers = barbers;
        this.availabilities = availabilities;
        this.services = services;
        this.rules = rules;
        this.movements = movements;
        this.clock = clock;
    }

    /** {@code GET /atendimentos} for staff: newest first. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<Appointment> list() {
        return tx.inTransaction(appointments::findAll);
    }

    /** {@code GET /atendimentos} for a client: only their own, newest first. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<Appointment> listByClient(int clientId) {
        return tx.inTransaction(() -> appointments.findByClient(clientId));
    }

    /** {@code GET /atendimentos/{id}}; 404 "Atendimento nao encontrado". */
    //@ public normal_behavior
    //@   requires appointments.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !appointments.exists(id);
    //@   signals_only NotFoundException;
    public Appointment get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /** {@code GET /atendimentos/{id}/servicos}: ordered by service id; 404. */
    //@ public normal_behavior
    //@   requires appointments.exists(id);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !appointments.exists(id);
    //@   signals_only NotFoundException;
    public List<AppointmentItem> items(int id) {
        return tx.inTransaction(() -> {
            List<AppointmentItem> items = new ArrayList<>(require(id).items());
            items.sort(Comparator.comparingInt(AppointmentItem::serviceId));
            return items;
        });
    }

    /**
     * {@code POST /atendimentos}: always {@code AGENDADO} (the HTTP layer rejects another status with
     * 422). 404 client / barber; 422 "Horario fora da disponibilidade do barbeiro"; 409 "Horario
     * indisponivel para este barbeiro".
     */
    //@ public behavior
    //@   requires start != null;
    //@   ensures \result.id() > 0 && \result.status() == AppointmentStatus.AGENDADO;
    //@   ensures \result.clientId() == clientId && \result.barberId() == barberId;
    //@   signals_only NotFoundException, BusinessRuleException, ConflictException;
    //@   signals (NotFoundException e) !customers.exists(clientId) || !barbers.exists(barberId);
    public Appointment create(int clientId, int barberId, LocalDateTime start, /*@ nullable @*/ LocalDateTime end,
                              /*@ nullable @*/ String notes) {
        return tx.inTransaction(() -> {
            requireClient(clientId);
            requireBarber(barberId);
            Appointment appointment = new Appointment(clientId, barberId, start);
            appointment.setEnd(end);
            appointment.setNotes(notes);
            requireSchedule(appointment, 0);
            appointments.save(appointment);
            return appointment;
        });
    }

    /**
     * {@code PUT /atendimentos/{id}} (partial): 404 appointment / client / barber; changing barber or
     * start re-checks availability (422) and conflicts (409) unless the result is cancelled; a status
     * goes through the state machine (409) and credits points on {@code → CONCLUIDO} (fix P2).
     */
    //@ public behavior
    //@   requires changes != null;
    //@   ensures \result.id() == id;
    //@   signals_only NotFoundException, BusinessRuleException, ConflictException;
    //@   signals (NotFoundException e) !appointments.exists(id)
    //@        || (changes.clientId() != null && !customers.exists(changes.clientId()))
    //@        || (changes.barberId() != null && !barbers.exists(changes.barberId()));
    public Appointment update(int id, AppointmentUpdate changes) {
        return tx.inTransaction(() -> {
            Appointment stored = require(id);
            int clientId = changes.clientId() != null ? changes.clientId() : stored.clientId();
            int barberId = changes.barberId() != null ? changes.barberId() : stored.barberId();
            LocalDateTime start = changes.start() != null ? changes.start() : stored.start();
            if (clientId != stored.clientId()) {
                requireClient(clientId);
            }
            if (barberId != stored.barberId()) {
                requireBarber(barberId);
            }
            Appointment updated = Appointment.restore(id, clientId, barberId, start, stored.status(), stored.items(),
                    changes.clearEnd() ? null : changes.end() != null ? changes.end() : stored.end(),
                    changes.clearNotes() ? null : changes.notes() != null ? changes.notes() : stored.notes());
            boolean concluded = false;
            if (changes.status() != null) {
                concluded = updated.changeStatus(changes.status());
            }
            boolean moved = barberId != stored.barberId() || !start.equals(stored.start());
            if (moved && updated.status() != AppointmentStatus.CANCELADO) {
                requireSchedule(updated, id);
            }
            appointments.update(updated);
            if (concluded) {
                accrue(updated);
            }
            return updated;
        });
    }

    /**
     * {@code PATCH /atendimentos/{id}/status}: state machine (409 invalid or same state); points
     * credited only on the transition to {@code CONCLUIDO}, so concluding twice is impossible.
     */
    //@ public behavior
    //@   requires next != null;
    //@   ensures \result.id() == id && \result.status() == next;
    //@   signals_only NotFoundException, ConflictException;
    //@   signals (NotFoundException e) !appointments.exists(id);
    public Appointment changeStatus(int id, AppointmentStatus next) {
        return tx.inTransaction(() -> {
            Appointment appointment = require(id);
            boolean concluded = appointment.changeStatus(next);
            appointments.update(appointment);
            if (concluded) {
                accrue(appointment);
            }
            return appointment;
        });
    }

    /**
     * {@code POST /atendimentos/{id}/servicos}: price and duration copied from the current price
     * history. 404 appointment / service; 409 closed (P7a) or already linked; 422 "Servico sem preco
     * vigente"; with D4.3, 422/409 when the longer appointment leaves the availability or runs into
     * another one (nothing is changed).
     */
    //@ public behavior
    //@   ensures \result.id() == appointmentId && \result.hasService(serviceId);
    //@   signals_only NotFoundException, ConflictException, BusinessRuleException;
    //@   signals (NotFoundException e) !appointments.exists(appointmentId) || !services.exists(serviceId);
    public Appointment addService(int appointmentId, int serviceId) {
        return tx.inTransaction(() -> {
            Appointment appointment = require(appointmentId);
            if (!services.exists(serviceId)) {
                throw new NotFoundException(DomainMessages.SERVICE_NOT_FOUND);
            }
            if (!appointment.status().isOpen()) {
                throw new ConflictException(DomainMessages.APPOINTMENT_NOT_OPEN);
            }
            if (appointment.hasService(serviceId)) {
                throw new ConflictException(DomainMessages.SERVICE_ALREADY_LINKED);
            }
            ServicePriceEntry current = services.priceHistory(serviceId).current();
            if (current == null) {
                throw new BusinessRuleException(DomainMessages.SERVICE_WITHOUT_PRICE);
            }
            appointment.addItem(serviceId, current.price(), current.durationMinutes());
            if (CHECK_SCHEDULE_ON_ADD_SERVICE) {
                requireSchedule(appointment, appointmentId);
            }
            appointments.update(appointment);
            return appointment;
        });
    }

    /** {@code DELETE /atendimentos/{id}/servicos/{sid}}: 404 appointment / line; 409 closed (P7a). */
    //@ public behavior
    //@   ensures \result.id() == appointmentId && !\result.hasService(serviceId);
    //@   signals_only NotFoundException, ConflictException;
    public Appointment removeService(int appointmentId, int serviceId) {
        return tx.inTransaction(() -> {
            Appointment appointment = require(appointmentId);
            appointment.removeItem(serviceId);
            appointments.update(appointment);
            return appointment;
        });
    }

    /**
     * {@code DELETE /atendimentos/{id}}: 404; 409 "Atendimento possui historico de pontos" once points
     * were credited (D1 links them to the appointment; same rule as sales).
     */
    //@ public normal_behavior
    //@   requires appointments.exists(id) && !movements.existsByAppointment(id);
    //@   ensures !appointments.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !appointments.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires appointments.exists(id) && movements.existsByAppointment(id);
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (movements.existsByAppointment(id)) {
                throw new ConflictException(DomainMessages.APPOINTMENT_HAS_POINTS);
            }
            appointments.delete(id);
            return null;
        });
    }

    // ---- schedule ----------------------------------------------------------------------------

    /**
     * 422 when outside the availability (start only, or the whole effective interval with D4.2);
     * 409 when the effective interval overlaps another non-cancelled appointment of the barber.
     * {@code ownId}: the appointment itself, left out of the comparison ({@code 0} when new).
     */
    private void requireSchedule(Appointment appointment, int ownId) {
        Availability[] slots = availabilities.findByBarber(appointment.barberId()).toArray(new Availability[0]);
        DateTimeInterval interval = appointment.effectiveInterval();
        boolean inside = REQUIRE_END_WITHIN_AVAILABILITY
                ? AvailabilityPolicy.coversWhole(slots, interval)
                : AvailabilityPolicy.covers(slots, appointment.start());
        if (!inside) {
            throw new BusinessRuleException(DomainMessages.OUTSIDE_AVAILABILITY);
        }
        List<Appointment> others = new ArrayList<>();
        for (Appointment a : appointments.findActiveByBarberBetween(appointment.barberId(),
                interval.start().minusHours(CONFLICT_LOOKBACK_HOURS), interval.end())) {
            if (a.id() != ownId) {
                others.add(a);
            }
        }
        if (AvailabilityPolicy.conflicts(interval, others.toArray(new Appointment[0]))) {
            throw new ConflictException(DomainMessages.SLOT_UNAVAILABLE);
        }
    }

    // ---- points (D1) -------------------------------------------------------------------------

    /** One ACUMULA per service with an active rule ({@code pointsEarned}, once per service). */
    private void accrue(Appointment appointment) {
        LoyaltyRule[] active = rules.activeRules();
        LocalDateTime now = LocalDateTime.now(clock);
        for (AppointmentItem item : appointment.items()) {
            int index = LoyaltyCalculator.activeRuleForService(active, item.serviceId());
            if (index < 0) {
                continue;
            }
            LoyaltyRule rule = active[index];
            if (rule.pointsEarned() > 0) {
                movements.save(PointsMovement.forAppointment(appointment.clientId(), appointment.id(), rule.id(),
                        rule.pointsEarned(), MovementType.ACUMULA, now));
            }
        }
    }

    // ---- lookups -----------------------------------------------------------------------------

    private Appointment require(int id) {
        Appointment appointment = appointments.findById(id);
        if (appointment == null) {
            throw new NotFoundException(DomainMessages.APPOINTMENT_NOT_FOUND);
        }
        return appointment;
    }

    private void requireClient(int clientId) {
        if (!customers.exists(clientId)) {
            throw new NotFoundException(DomainMessages.CLIENT_NOT_FOUND);
        }
    }

    private void requireBarber(int barberId) {
        if (!barbers.exists(barberId)) {
            throw new NotFoundException(DomainMessages.BARBER_NOT_FOUND);
        }
    }
}
