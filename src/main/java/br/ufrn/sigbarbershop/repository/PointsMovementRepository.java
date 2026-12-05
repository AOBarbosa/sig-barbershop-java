package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.PointsMovement;
import java.util.List;

/**
 * Points history ({@code HISTORICO_PONTOS}); append-only. Each movement has exactly one origin,
 * a sale or an appointment (decision D1 = A). Abstract state as in {@link PersonRepository}.
 */
public interface PointsMovementRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    /**
     * Movements of a client, newest first ({@code ORDER BY data_movimentacao DESC,
     * id_movimentacao DESC}); the balance is {@code PointsLedger.of(...)} over them.
     */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<PointsMovement> findByClient(int clientId);

    /** Appends a movement and assigns its id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires movement != null && movement.id() == 0;
    //@   assignable contents, movement.id;
    //@   ensures movement.id() > 0;
    //@   ensures count == \old(count) + 1;
    void save(PointsMovement movement);

    /** Blocks deleting a customer (409). */
    //@ public normal_behavior
    //@ pure
    boolean existsByClient(int clientId);

    /** A sale with movements: decision D5/N3 on deletion (service). */
    //@ public normal_behavior
    //@ pure
    boolean existsBySale(int saleId);

    /** An appointment with movements cannot be deleted (409, like a sale). */
    //@ public normal_behavior
    //@ pure
    boolean existsByAppointment(int appointmentId);

    /** A rule already used: decision D5/N3 on deletion (service). */
    //@ public normal_behavior
    //@ pure
    boolean existsByRule(int ruleId);
}
