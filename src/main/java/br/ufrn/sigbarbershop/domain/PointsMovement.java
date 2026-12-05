package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;

/**
 * One row of the points history ({@code HISTORICO_PONTOS}). Decision D1 = A: a movement has
 * <b>exactly one</b> origin, a sale <i>or</i> an appointment (no more fake sale for appointment
 * points, finding P4). Absent origins are {@code 0}, so the XOR invariant is over {@code int}s.
 * Immutable.
 */
public final class PointsMovement {

    /** Database id; {@code 0} while the object has not been saved. Set once by the repository. */
    private /*@ spec_public @*/ int id;

    private final /*@ spec_public @*/ int clientId;
    private final /*@ spec_public @*/ int saleId;
    private final /*@ spec_public @*/ int appointmentId;
    private final /*@ spec_public @*/ int ruleId;
    private final /*@ spec_public @*/ int points;
    private final /*@ spec_public @*/ MovementType type;
    private final /*@ spec_public @*/ LocalDateTime dateTime;

    //@ public invariant id >= 0;
    //@ public constraint \old(id) != 0 ==> id == \old(id);
    //@ public invariant clientId > 0 && ruleId > 0 && points > 0;
    //@ public invariant saleId >= 0 && appointmentId >= 0;
    //@ public invariant (saleId > 0) != (appointmentId > 0);

    //@ public normal_behavior
    //@   requires type != null && dateTime != null;
    //@   requires clientId > 0 && ruleId > 0 && points > 0;
    //@   requires saleId >= 0 && appointmentId >= 0 && (saleId > 0) != (appointmentId > 0);
    //@   ensures this.clientId == clientId && this.saleId == saleId && this.appointmentId == appointmentId;
    //@   ensures this.ruleId == ruleId && this.points == points && this.type == type;
    //@   ensures this.dateTime == dateTime;
    //@ also
    //@ public exceptional_behavior
    //@   requires type != null && dateTime != null;
    //@   requires !(clientId > 0 && ruleId > 0 && points > 0
    //@              && saleId >= 0 && appointmentId >= 0 && (saleId > 0) != (appointmentId > 0));
    //@   signals_only IllegalArgumentException;
    //@ pure
    public PointsMovement(int clientId, int saleId, int appointmentId, int ruleId, int points,
                          MovementType type, LocalDateTime dateTime) {
        if (clientId <= 0 || ruleId <= 0 || points <= 0) {
            throw new IllegalArgumentException("clientId, ruleId and points must be > 0");
        }
        if (saleId < 0 || appointmentId < 0 || (saleId > 0) == (appointmentId > 0)) {
            throw new IllegalArgumentException("exactly one origin (sale or appointment) required");
        }
        this.clientId = clientId;
        this.saleId = saleId;
        this.appointmentId = appointmentId;
        this.ruleId = ruleId;
        this.points = points;
        this.type = type;
        this.dateTime = dateTime;
    }

    /** Movement originated by a sale. */
    //@ public normal_behavior
    //@   requires type != null && dateTime != null;
    //@   requires clientId > 0 && saleId > 0 && ruleId > 0 && points > 0;
    //@   ensures \result.saleId == saleId && \result.appointmentId == 0;
    //@   ensures \result.clientId == clientId && \result.ruleId == ruleId;
    //@   ensures \result.points == points && \result.type == type;
    //@ pure
    public static PointsMovement forSale(int clientId, int saleId, int ruleId, int points,
                                         MovementType type, LocalDateTime dateTime) {
        return new PointsMovement(clientId, saleId, 0, ruleId, points, type, dateTime);
    }

    /** Movement originated by an appointment. */
    //@ public normal_behavior
    //@   requires type != null && dateTime != null;
    //@   requires clientId > 0 && appointmentId > 0 && ruleId > 0 && points > 0;
    //@   ensures \result.appointmentId == appointmentId && \result.saleId == 0;
    //@   ensures \result.clientId == clientId && \result.ruleId == ruleId;
    //@   ensures \result.points == points && \result.type == type;
    //@ pure
    public static PointsMovement forAppointment(int clientId, int appointmentId, int ruleId, int points,
                                                MovementType type, LocalDateTime dateTime) {
        return new PointsMovement(clientId, 0, appointmentId, ruleId, points, type, dateTime);
    }

    //@ public normal_behavior
    //@   ensures \result == clientId;
    //@ pure helper
    public int clientId() {
        return clientId;
    }

    /** Origin sale, or {@code 0} when the origin is an appointment. */
    //@ public normal_behavior
    //@   ensures \result == saleId;
    //@ pure helper
    public int saleId() {
        return saleId;
    }

    /** Origin appointment, or {@code 0} when the origin is a sale. */
    //@ public normal_behavior
    //@   ensures \result == appointmentId;
    //@ pure helper
    public int appointmentId() {
        return appointmentId;
    }

    //@ public normal_behavior
    //@   ensures \result == ruleId;
    //@ pure helper
    public int ruleId() {
        return ruleId;
    }

    //@ public normal_behavior
    //@   ensures \result == points;
    //@ pure helper
    public int points() {
        return points;
    }

    //@ public normal_behavior
    //@   ensures \result == type;
    //@ spec_pure helper
    public MovementType type() {
        return type;
    }

    //@ public normal_behavior
    //@   ensures \result == dateTime;
    //@ spec_pure helper
    public LocalDateTime dateTime() {
        return dateTime;
    }

    /** Database id ({@code 0} while not saved). */
    //@ public normal_behavior
    //@   ensures \result == id;
    //@ pure helper
    public int id() {
        return id;
    }

    /**
     * Sets the id generated by the repository (first save) or read from storage (load). Only once:
     * an id never changes.
     */
    //@ public normal_behavior
    //@   requires this.id == 0 && id > 0;
    //@   assignable this.id;
    //@   ensures this.id == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires this.id != 0 || id <= 0;
    //@   assignable \nothing;
    //@   signals_only IllegalStateException;
    public void assignId(int id) {
        if (this.id != 0 || id <= 0) {
            throw new IllegalStateException("id already assigned or not positive");
        }
        this.id = id;
    }
}
