package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link CustomerRepository}; ordered by id. Customers are immutable and shared. */
public final class InMemoryCustomerRepository implements CustomerRepository, Snapshotable<TreeMap<Integer, Customer>> {

    private final /*@ spec_public @*/ TreeMap<Integer, Customer> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Customer findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Customer> findAll() {
        return new ArrayList<>(rows.values());
    }

    @Override
    public void save(Customer customer) {
        rows.put(customer.id(), customer);
        n = rows.size();
    }

    @Override
    public void update(Customer customer) {
        rows.put(customer.id(), customer);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public TreeMap<Integer, Customer> snapshot() {
        return new TreeMap<>(rows);
    }

    @Override
    public void restore(TreeMap<Integer, Customer> state) {
        rows.clear();
        rows.putAll(state);
        n = rows.size();
    }
}
