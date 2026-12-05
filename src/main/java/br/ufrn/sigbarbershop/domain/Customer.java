package br.ufrn.sigbarbershop.domain;

/**
 * Customer role of a person ({@code CLIENTE}); the id is the person's id. The points balance is
 * derived from the points history ({@link PointsLedger}), not stored. Immutable.
 */
public final class Customer {

    private final /*@ spec_public @*/ int personId;
    private final /*@ spec_public nullable @*/ String preferences;
    private final /*@ spec_public nullable @*/ String notes;

    //@ public invariant personId > 0;

    //@ public normal_behavior
    //@   requires personId > 0;
    //@   ensures this.personId == personId && this.preferences == preferences && this.notes == notes;
    //@ also
    //@ public exceptional_behavior
    //@   requires personId <= 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Customer(int personId, /*@ nullable @*/ String preferences, /*@ nullable @*/ String notes) {
        if (personId <= 0) {
            throw new IllegalArgumentException("personId must be > 0");
        }
        this.personId = personId;
        this.preferences = preferences;
        this.notes = notes;
    }

    /** Same as the person's id ({@code PESSOA_id_pessoa}). */
    //@ public normal_behavior
    //@   ensures \result == personId;
    //@ pure helper
    public int id() {
        return personId;
    }

    //@ public normal_behavior
    //@   ensures \result == preferences;
    //@ spec_pure helper
    public /*@ nullable @*/ String preferences() {
        return preferences;
    }

    //@ public normal_behavior
    //@   ensures \result == notes;
    //@ spec_pure helper
    public /*@ nullable @*/ String notes() {
        return notes;
    }
}
