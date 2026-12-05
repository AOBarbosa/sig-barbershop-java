package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;

/**
 * In-memory {@link ServiceOfferingRepository}. Services are immutable (except the id) and shared;
 * price entries are mutable and therefore stored and returned as copies.
 */
public final class InMemoryServiceOfferingRepository
        implements ServiceOfferingRepository, Snapshotable<InMemoryServiceOfferingRepository.State> {

    /** Copy of the whole state, for transaction rollback. */
    public record State(TableState<ServiceOffering> services, HashMap<Integer, List<ServicePriceEntry>> histories,
                        int lastEntryId) {
    }

    private final /*@ spec_public @*/ TreeMap<Integer, ServiceOffering> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private final HashMap<Integer, List<ServicePriceEntry>> histories = new HashMap<>(); //@ in contents;
    private int lastId; //@ in contents;
    private int lastEntryId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ ServiceOffering findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<ServiceOffering> findAll() {
        List<ServiceOffering> all = new ArrayList<>(rows.values());
        all.sort(Comparator.comparing(ServiceOffering::name, Copies.NAME_ORDER).thenComparingInt(ServiceOffering::id));
        return all;
    }

    @Override
    public void save(ServiceOffering service) {
        lastId = lastId + 1;
        service.assignId(lastId);
        rows.put(lastId, service);
        histories.put(lastId, List.of());
        n = rows.size();
    }

    @Override
    public void update(ServiceOffering service) {
        rows.put(service.id(), service);
        n = rows.size();
    }

    /** Removes the service and its price history (decision D5/N3). */
    @Override
    public void delete(int id) {
        rows.remove(id);
        histories.remove(id);
        n = rows.size();
    }

    @Override
    public PriceHistory<ServicePriceEntry> priceHistory(int serviceId) {
        return Copies.history(Copies.copyServiceEntries(histories.getOrDefault(serviceId, List.of())));
    }

    @Override
    public void savePriceHistory(int serviceId, PriceHistory<ServicePriceEntry> history) {
        List<ServicePriceEntry> entries = history.entries();
        for (ServicePriceEntry e : entries) {
            if (e.id() == 0) {
                lastEntryId = lastEntryId + 1;
                e.assignId(lastEntryId);
            }
        }
        histories.put(serviceId, List.copyOf(Copies.copyServiceEntries(entries)));
    }

    @Override
    public State snapshot() {
        return new State(new TableState<>(new TreeMap<>(rows), lastId), new HashMap<>(histories), lastEntryId);
    }

    @Override
    public void restore(State state) {
        rows.clear();
        rows.putAll(state.services().rows());
        lastId = state.services().lastId();
        histories.clear();
        histories.putAll(state.histories());
        lastEntryId = state.lastEntryId();
        n = rows.size();
    }
}
