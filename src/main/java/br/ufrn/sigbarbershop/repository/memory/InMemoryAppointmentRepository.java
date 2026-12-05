package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link AppointmentRepository}. Appointments are mutable: stored and returned as copies. */
public final class InMemoryAppointmentRepository
        implements AppointmentRepository, Snapshotable<TableState<Appointment>> {

    /** {@code data_hora_inicio DESC, id DESC}. */
    private static final Comparator<Appointment> NEWEST_FIRST = Comparator
            .comparing(Appointment::start).thenComparingInt(Appointment::id).reversed();

    private final /*@ spec_public @*/ TreeMap<Integer, Appointment> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Appointment findById(int id) {
        Appointment a = rows.get(id);
        return a == null ? null : Copies.copy(a);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Appointment> findAll() {
        return sortedCopies(new ArrayList<>(rows.values()), NEWEST_FIRST);
    }

    @Override
    public List<Appointment> findByClient(int clientId) {
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : rows.values()) {
            if (a.clientId() == clientId) {
                out.add(a);
            }
        }
        return sortedCopies(out, NEWEST_FIRST);
    }

    @Override
    public List<Appointment> findActiveByBarberBetween(int barberId, LocalDateTime from, LocalDateTime to) {
        List<Appointment> out = new ArrayList<>();
        for (Appointment a : rows.values()) {
            if (a.barberId() == barberId && a.status() != AppointmentStatus.CANCELADO
                    && !a.start().isBefore(from) && !a.start().isAfter(to)) {
                out.add(a);
            }
        }
        return sortedCopies(out, Comparator.comparing(Appointment::start).thenComparingInt(Appointment::id));
    }

    @Override
    public void save(Appointment appointment) {
        lastId = lastId + 1;
        appointment.assignId(lastId);
        rows.put(lastId, Copies.copy(appointment));
        n = rows.size();
    }

    @Override
    public void update(Appointment appointment) {
        rows.put(appointment.id(), Copies.copy(appointment));
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public boolean existsByClient(int clientId) {
        return rows.values().stream().anyMatch(a -> a.clientId() == clientId);
    }

    @Override
    public boolean existsByBarber(int barberId) {
        return rows.values().stream().anyMatch(a -> a.barberId() == barberId);
    }

    @Override
    public boolean existsByService(int serviceId) {
        for (Appointment a : rows.values()) {
            for (AppointmentItem item : a.items()) {
                if (item.serviceId() == serviceId) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public TableState<Appointment> snapshot() {
        return new TableState<>(new TreeMap<>(rows), lastId);
    }

    @Override
    public void restore(TableState<Appointment> state) {
        rows.clear();
        rows.putAll(state.rows());
        lastId = state.lastId();
        n = rows.size();
    }

    private static List<Appointment> sortedCopies(List<Appointment> stored, Comparator<Appointment> order) {
        stored.sort(order);
        List<Appointment> out = new ArrayList<>(stored.size());
        for (Appointment a : stored) {
            out.add(Copies.copy(a));
        }
        return out;
    }
}
