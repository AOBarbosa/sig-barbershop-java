package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link CashierRepository}; ordered by id. Cashiers are immutable and shared. */
public final class InMemoryCashierRepository implements CashierRepository, Snapshotable<TreeMap<Integer, Cashier>> {

    private final /*@ spec_public @*/ TreeMap<Integer, Cashier> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Cashier findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Cashier> findAll() {
        return new ArrayList<>(rows.values());
    }

    @Override
    public void save(Cashier cashier) {
        rows.put(cashier.id(), cashier);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public TreeMap<Integer, Cashier> snapshot() {
        return new TreeMap<>(rows);
    }

    @Override
    public void restore(TreeMap<Integer, Cashier> state) {
        rows.clear();
        rows.putAll(state);
        n = rows.size();
    }
}
