package br.ufrn.sigbarbershop.domain;

/**
 * Barber role of a person ({@code BARBEIRO}); the id is the person's id. The commission is shown
 * only to admins ({@link ResponseMasking}). Immutable.
 */
public final class Barber {

    private final /*@ spec_public @*/ int personId;
    private final /*@ spec_public nullable @*/ String nickname;
    private final /*@ spec_public nullable @*/ Percentage commission;

    //@ public invariant personId > 0;

    //@ public normal_behavior
    //@   requires personId > 0;
    //@   ensures this.personId == personId && this.nickname == nickname && this.commission == commission;
    //@ also
    //@ public exceptional_behavior
    //@   requires personId <= 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Barber(int personId, /*@ nullable @*/ String nickname, /*@ nullable @*/ Percentage commission) {
        if (personId <= 0) {
            throw new IllegalArgumentException("personId must be > 0");
        }
        this.personId = personId;
        this.nickname = nickname;
        this.commission = commission;
    }

    /** Same as the person's id ({@code PESSOA_id_pessoa}). */
    //@ public normal_behavior
    //@   ensures \result == personId;
    //@ pure helper
    public int id() {
        return personId;
    }

    //@ public normal_behavior
    //@   ensures \result == nickname;
    //@ spec_pure helper
    public /*@ nullable @*/ String nickname() {
        return nickname;
    }

    /** {@code comissao_percentual}, or {@code null} when not set. */
    //@ public normal_behavior
    //@   ensures \result == commission;
    //@ spec_pure helper
    public /*@ nullable @*/ Percentage commission() {
        return commission;
    }
}
