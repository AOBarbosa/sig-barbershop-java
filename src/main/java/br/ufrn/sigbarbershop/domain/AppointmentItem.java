package br.ufrn.sigbarbershop.domain;

/**
 * One service line of an appointment ({@code ATENDIMENTO_SERVICO}): the price charged, copied from
 * the current price history when the service was added, and the service duration at that moment
 * (used by the effective interval, fix P3). Immutable.
 *
 * <p>Amounts are kept in cents ({@code long}) so the invariants are over primitives
 * (docs/jml-notes.md, R7/R16).
 */
public final class AppointmentItem {

    /** Upper bound on the duration of one service, in minutes (one day). */
    public static final int MAX_DURATION_MINUTES = 1_440;

    private final /*@ spec_public @*/ int serviceId;
    private final /*@ spec_public @*/ long chargedCents;
    private final /*@ spec_public @*/ int durationMinutes;

    //@ public invariant serviceId > 0;
    //@ public invariant 0 <= chargedCents && chargedCents <= Money.MAX_CENTS;
    //@ public invariant 0 < durationMinutes && durationMinutes <= MAX_DURATION_MINUTES;

    //@ public normal_behavior
    //@   requires charged != null;
    //@   requires serviceId > 0 && 0 < durationMinutes && durationMinutes <= MAX_DURATION_MINUTES;
    //@   ensures this.serviceId == serviceId && this.chargedCents == charged.cents;
    //@   ensures this.durationMinutes == durationMinutes;
    //@ also
    //@ public exceptional_behavior
    //@   requires charged != null;
    //@   requires serviceId <= 0 || durationMinutes <= 0 || durationMinutes > MAX_DURATION_MINUTES;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public AppointmentItem(int serviceId, Money charged, int durationMinutes) {
        if (serviceId <= 0) {
            throw new IllegalArgumentException("serviceId must be > 0");
        }
        if (durationMinutes <= 0 || durationMinutes > MAX_DURATION_MINUTES) {
            throw new IllegalArgumentException("duration out of range");
        }
        this.serviceId = serviceId;
        this.chargedCents = charged.cents();
        this.durationMinutes = durationMinutes;
    }

    //@ public normal_behavior
    //@   ensures \result == serviceId;
    //@ pure helper
    public int serviceId() {
        return serviceId;
    }

    /** {@code preco_cobrado} in cents. */
    //@ public normal_behavior
    //@   ensures \result == chargedCents;
    //@ pure helper
    public long chargedCents() {
        return chargedCents;
    }

    /** {@code preco_cobrado}. */
    //@ public normal_behavior
    //@   ensures \result.cents == chargedCents;
    //@ spec_pure
    public Money charged() {
        return Money.ofCents(chargedCents);
    }

    //@ public normal_behavior
    //@   ensures \result == durationMinutes;
    //@ pure helper
    public int durationMinutes() {
        return durationMinutes;
    }
}
