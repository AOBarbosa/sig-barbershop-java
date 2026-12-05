package br.ufrn.sigbarbershop.domain;

/**
 * Phone number of a person ({@code TELEFONE}). Value object: the key is the pair
 * {@code (personId, number)}. Immutable.
 */
public final class Phone {

    private final /*@ spec_public @*/ int personId;
    private final /*@ spec_public @*/ String number;

    //@ public invariant personId > 0;

    //@ public normal_behavior
    //@   requires number != null && personId > 0;
    //@   ensures this.personId == personId && this.number == number;
    //@ also
    //@ public exceptional_behavior
    //@   requires number != null && personId <= 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Phone(int personId, String number) {
        if (personId <= 0) {
            throw new IllegalArgumentException("personId must be > 0");
        }
        this.personId = personId;
        this.number = number;
    }

    //@ public normal_behavior
    //@   ensures \result == personId;
    //@ pure helper
    public int personId() {
        return personId;
    }

    //@ public normal_behavior
    //@   ensures \result == number;
    //@ spec_pure helper
    public String number() {
        return number;
    }
}
