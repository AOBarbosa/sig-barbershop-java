package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link LoyaltyRuleRepository}; ordered by id. Rules are immutable (except the id) and shared. */
public final class InMemoryLoyaltyRuleRepository
        implements LoyaltyRuleRepository, Snapshotable<TableState<LoyaltyRule>> {

    private final /*@ spec_public @*/ TreeMap<Integer, LoyaltyRule> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ LoyaltyRule findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<LoyaltyRule> findAll() {
        return new ArrayList<>(rows.values());
    }

    @Override
    public LoyaltyRule[] activeRules() {
        List<LoyaltyRule> active = new ArrayList<>();
        for (LoyaltyRule r : rows.values()) {
            if (r.active()) {
                active.add(r);
            }
        }
        return active.toArray(new LoyaltyRule[0]);
    }

    @Override
    public boolean existsByService(int serviceId) {
        return rows.values().stream().anyMatch(r -> r.serviceId() == serviceId);
    }

    @Override
    public boolean existsByProduct(int productId) {
        return rows.values().stream().anyMatch(r -> r.productId() == productId);
    }

    @Override
    public void save(LoyaltyRule rule) {
        lastId = lastId + 1;
        rule.assignId(lastId);
        rows.put(lastId, rule);
        n = rows.size();
    }

    @Override
    public void update(LoyaltyRule rule) {
        rows.put(rule.id(), rule);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        n = rows.size();
    }

    @Override
    public TableState<LoyaltyRule> snapshot() {
        return new TableState<>(new TreeMap<>(rows), lastId);
    }

    @Override
    public void restore(TableState<LoyaltyRule> state) {
        rows.clear();
        rows.putAll(state.rows());
        lastId = state.lastId();
        n = rows.size();
    }
}
