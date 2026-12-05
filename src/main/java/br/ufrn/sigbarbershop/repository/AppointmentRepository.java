package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Appointment;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Appointments ({@code ATENDIMENTO}) with their service lines ({@code ATENDIMENTO_SERVICO}): the
 * aggregate is stored and loaded as a whole. Abstract state as in {@link PersonRepository}.
 */
public interface AppointmentRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    /** The appointment with its lines, or {@code null}. */
    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Appointment findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All appointments, newest first ({@code ORDER BY data_hora_inicio DESC, id_atendimento DESC}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Appointment> findAll();

    /** Appointments of one client (customer view of {@code GET /atendimentos}), same order as {@link #findAll}. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Appointment> findByClient(int clientId);

    /**
     * Non-cancelled appointments of a barber starting in {@code [from, to]}, ordered by start. Used
     * for the busy slots ({@code GET /barbeiros/{id}/horarios-ocupados}) and the schedule conflict
     * check (fix P3).
     */
    //@ public normal_behavior
    //@   requires from != null && to != null;
    //@   ensures \result != null;
    //@ spec_pure
    List<Appointment> findActiveByBarberBetween(int barberId, LocalDateTime from, LocalDateTime to);

    /** Inserts the appointment and its lines and assigns the id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires appointment != null && appointment.id() == 0;
    //@   assignable contents, appointment.id;
    //@   ensures appointment.id() > 0;
    //@   ensures !\old(exists(appointment.id()));
    //@   ensures exists(appointment.id());
    //@   ensures count == \old(count) + 1;
    void save(Appointment appointment);

    /** Replaces status and lines of a stored appointment. */
    //@ public normal_behavior
    //@   requires appointment != null && appointment.id() > 0 && exists(appointment.id());
    //@   assignable contents;
    //@   ensures exists(appointment.id());
    //@   ensures count == \old(count);
    void update(Appointment appointment);

    /** Removes the appointment (lines cascade). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);

    /** Blocks deleting a customer (409). */
    //@ public normal_behavior
    //@ pure
    boolean existsByClient(int clientId);

    /** Blocks deleting a barber (409 "Barbeiro possui atendimentos vinculados"). */
    //@ public normal_behavior
    //@ pure
    boolean existsByBarber(int barberId);

    /** Blocks deleting a service (409 "Servico possui atendimentos vinculados"). */
    //@ public normal_behavior
    //@ pure
    boolean existsByService(int serviceId);
}
