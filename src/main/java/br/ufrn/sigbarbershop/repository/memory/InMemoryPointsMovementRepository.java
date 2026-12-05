package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link PointsMovementRepository}; append-only. Movements are immutable (except the id) and shared. */
public final class InMemoryPointsMovementRepository
        implements PointsMovementRepository, Snapshotable<TableState<PointsMovement>> {

    /** {@code data_movimentacao DESC, id_movimentacao DESC}. */
    private static final Comparator<PointsMovement> NEWEST_FIRST = Comparator
            .comparing(PointsMovement::dateTime).thenComparingInt(PointsMovement::id).reversed();

    private final /*@ spec_public @*/ TreeMap<Integer, PointsMovement> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public List<PointsMovement> findByClient(int clientId) {
        List<PointsMovement> out = new ArrayList<>();
        for (PointsMovement m : rows.values()) {
            if (m.clientId() == clientId) {
                out.add(m);
            }
        }
        out.sort(NEWEST_FIRST);
        return out;
    }

    @Override
    public void save(PointsMovement movement) {
        lastId = lastId + 1;
        movement.assignId(lastId);
        rows.put(lastId, movement);
        n = rows.size();
    }

    @Override
    public boolean existsByClient(int clientId) {
        return rows.values().stream().anyMatch(m -> m.clientId() == clientId);
    }

    @Override
    public boolean existsBySale(int saleId) {
        return rows.values().stream().anyMatch(m -> m.saleId() == saleId);
    }

    @Override
    public boolean existsByAppointment(int appointmentId) {
        return rows.values().stream().anyMatch(m -> m.appointmentId() == appointmentId);
    }

    @Override
    public boolean existsByRule(int ruleId) {
        return rows.values().stream().anyMatch(m -> m.ruleId() == ruleId);
    }

    @Override
    public TableState<PointsMovement> snapshot() {
        return new TableState<>(new TreeMap<>(rows), lastId);
    }

    @Override
    public void restore(TableState<PointsMovement> state) {
        rows.clear();
        rows.putAll(state.rows());
        lastId = state.lastId();
        n = rows.size();
    }
}
