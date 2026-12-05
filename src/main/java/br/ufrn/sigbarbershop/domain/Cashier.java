package br.ufrn.sigbarbershop.domain;

/** Cashier role of a person ({@code CAIXA}); the id is the person's id. Immutable. */
public final class Cashier {

    private final /*@ spec_public @*/ int personId;

    //@ public invariant personId > 0;

    //@ public normal_behavior
    //@   requires personId > 0;
    //@   ensures this.personId == personId;
    //@ also
    //@ public exceptional_behavior
    //@   requires personId <= 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Cashier(int personId) {
        if (personId <= 0) {
            throw new IllegalArgumentException("personId must be > 0");
        }
        this.personId = personId;
    }

    /** Same as the person's id ({@code PESSOA_id_pessoa}). */
    //@ public normal_behavior
    //@   ensures \result == personId;
    //@ pure helper
    public int id() {
        return personId;
    }
}
