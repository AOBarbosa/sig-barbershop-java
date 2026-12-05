package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link SaleRepository}. Sales are mutable: stored and returned as copies. */
public final class InMemorySaleRepository implements SaleRepository, Snapshotable<TableState<Sale>> {

    /** {@code data_hora DESC, id_venda DESC}. */
    private static final Comparator<Sale> NEWEST_FIRST = Comparator
            .comparing(Sale::dateTime).thenComparingInt(Sale::id).reversed();

    private final /*@ spec_public @*/ TreeMap<Integer, Sale> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Sale findById(int id) {
        Sale s = rows.get(id);
        return s == null ? null : Copies.copy(s);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Sale> findAll() {
        List<Sale> stored = new ArrayList<>(rows.values());
        stored.sort(NEWEST_FIRST);
        List<Sale> out = new ArrayList<>(stored.size());
        for (Sale s : stored) {
            out.add(Copies.copy(s));
        }
        return out;
    }

    @Override
    public void save(Sale sale) {
        lastId = lastId + 1;
        sale.assignId(lastId);
        rows.put(lastId, Copies.copy(sale));
        n = rows.size();
    }

    @Override
    public void update(Sale sale) {
        rows.put(sale.id(), Copies.copy(sale));
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public boolean existsByClient(int clientId) {
        return rows.values().stream().anyMatch(s -> s.clientId() == clientId);
    }

    @Override
    public boolean existsByCashier(int cashierId) {
        return rows.values().stream().anyMatch(s -> s.cashierId() == cashierId);
    }

    @Override
    public boolean existsByProduct(int productId) {
        for (Sale s : rows.values()) {
            for (SaleItem item : s.items()) {
                if (item.productId() == productId) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public TableState<Sale> snapshot() {
        return new TableState<>(new TreeMap<>(rows), lastId);
    }

    @Override
    public void restore(TableState<Sale> state) {
        rows.clear();
        rows.putAll(state.rows());
        lastId = state.lastId();
        n = rows.size();
    }
}
