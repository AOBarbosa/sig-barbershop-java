package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link AvailabilityRepository}. Availabilities are immutable (except the id) and shared. */
public final class InMemoryAvailabilityRepository
        implements AvailabilityRepository, Snapshotable<TableState<Availability>> {

    /** SEGUNDA..DOMINGO (enum order), then start time, then id. */
    private static final Comparator<Availability> ORDER = Comparator
            .comparingInt((Availability a) -> a.day().ordinal())
            .thenComparingInt(Availability::startSecond)
            .thenComparingInt(Availability::id);

    private final /*@ spec_public @*/ TreeMap<Integer, Availability> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Availability findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Availability> findByBarber(int barberId) {
        List<Availability> out = new ArrayList<>();
        for (Availability a : rows.values()) {
            if (a.barberId() == barberId) {
                out.add(a);
            }
        }
        out.sort(ORDER);
        return out;
    }

    @Override
    public void save(Availability availability) {
        lastId = lastId + 1;
        availability.assignId(lastId);
        rows.put(lastId, availability);
        n = rows.size();
    }

    @Override
    public void update(Availability availability) {
        rows.put(availability.id(), availability);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    /** Removes all availabilities of a barber ({@code ON DELETE CASCADE}). */
    public void deleteByBarber(int barberId) {
        rows.values().removeIf(a -> a.barberId() == barberId);
        n = rows.size();
    }

    @Override
    public TableState<Availability> snapshot() {
        return new TableState<>(new TreeMap<>(rows), lastId);
    }

    @Override
    public void restore(TableState<Availability> state) {
        rows.clear();
        rows.putAll(state.rows());
        lastId = state.lastId();
        n = rows.size();
    }
}
