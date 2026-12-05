package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link BarberRepository}; ordered by id. Barbers are immutable and shared. */
public final class InMemoryBarberRepository implements BarberRepository, Snapshotable<TreeMap<Integer, Barber>> {

    private final /*@ spec_public @*/ TreeMap<Integer, Barber> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Barber findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Barber> findAll() {
        return new ArrayList<>(rows.values());
    }

    @Override
    public void save(Barber barber) {
        rows.put(barber.id(), barber);
        n = rows.size();
    }

    @Override
    public void update(Barber barber) {
        rows.put(barber.id(), barber);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public TreeMap<Integer, Barber> snapshot() {
        return new TreeMap<>(rows);
    }

    @Override
    public void restore(TreeMap<Integer, Barber> state) {
        rows.clear();
        rows.putAll(state);
        n = rows.size();
    }
}
