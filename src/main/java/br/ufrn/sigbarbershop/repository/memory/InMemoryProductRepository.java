package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;

/**
 * In-memory {@link ProductRepository}. Products are immutable (except the id) and shared; price
 * entries are mutable and therefore stored and returned as copies.
 */
public final class InMemoryProductRepository
        implements ProductRepository, Snapshotable<InMemoryProductRepository.State> {

    /** Copy of the whole state, for transaction rollback. */
    public record State(TableState<Product> products, HashMap<Integer, List<ProductPriceEntry>> histories,
                        int lastEntryId) {
    }

    private final /*@ spec_public @*/ TreeMap<Integer, Product> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private final HashMap<Integer, List<ProductPriceEntry>> histories = new HashMap<>(); //@ in contents;
    private int lastId; //@ in contents;
    private int lastEntryId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Product findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Product> findAll() {
        List<Product> all = new ArrayList<>(rows.values());
        all.sort(Comparator.comparing(Product::name, Copies.NAME_ORDER).thenComparingInt(Product::id));
        return all;
    }

    @Override
    public void save(Product product) {
        lastId = lastId + 1;
        product.assignId(lastId);
        rows.put(lastId, product);
        histories.put(lastId, List.of());
        n = rows.size();
    }

    @Override
    public void update(Product product) {
        rows.put(product.id(), product);
        n = rows.size();
    }

    /** Removes the product and its price history (decision D5/N3). */
    @Override
    public void delete(int id) {
        rows.remove(id);
        histories.remove(id);
        n = rows.size();
    }

    @Override
    public PriceHistory<ProductPriceEntry> priceHistory(int productId) {
        return Copies.history(Copies.copyProductEntries(histories.getOrDefault(productId, List.of())));
    }

    @Override
    public void savePriceHistory(int productId, PriceHistory<ProductPriceEntry> history) {
        List<ProductPriceEntry> entries = history.entries();
        for (ProductPriceEntry e : entries) {
            if (e.id() == 0) {
                lastEntryId = lastEntryId + 1;
                e.assignId(lastEntryId);
            }
        }
        histories.put(productId, List.copyOf(Copies.copyProductEntries(entries)));
    }

    @Override
    public State snapshot() {
        return new State(new TableState<>(new TreeMap<>(rows), lastId), new HashMap<>(histories), lastEntryId);
    }

    @Override
    public void restore(State state) {
        rows.clear();
        rows.putAll(state.products().rows());
        lastId = state.products().lastId();
        histories.clear();
        histories.putAll(state.histories());
        lastEntryId = state.lastEntryId();
        n = rows.size();
    }
}
