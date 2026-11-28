package br.ufrn.sigbarbershop.domain;

/** Pure masking rules applied to responses by role. */
public final class ResponseMasking {

    /** How much of a person a caller may see. */
    public enum PersonVisibility {
        /** All fields. */
        FULL,
        /** Barber only; cpf, email and birth date null, admin=false. */
        MASKED,
        /** Filtered out of listings. */
        HIDDEN
    }

    private ResponseMasking() {
    }

    /** Value for admins, {@code null} for everyone else (commission, cost price). */
    //@ ensures role == Role.ADMIN ==> \result == value;
    //@ ensures role != Role.ADMIN ==> \result == null;
    //@ pure
    public static <T> /*@ nullable @*/ T adminOnly(Role role, /*@ nullable @*/ T value) {
        return role == Role.ADMIN ? value : null;
    }

    //@ requires role != null;
    //@ ensures role.atLeast(Role.STAFF) ==> \result == PersonVisibility.FULL;
    //@ ensures !role.atLeast(Role.STAFF) && isBarber ==> \result == PersonVisibility.MASKED;
    //@ ensures !role.atLeast(Role.STAFF) && !isBarber ==> \result == PersonVisibility.HIDDEN;
    //@ pure
    public static PersonVisibility personVisibility(Role role, boolean isBarber) {
        if (role.atLeast(Role.STAFF)) {
            return PersonVisibility.FULL;
        }
        return isBarber ? PersonVisibility.MASKED : PersonVisibility.HIDDEN;
    }
}
