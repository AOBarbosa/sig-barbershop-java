package br.ufrn.sigbarbershop.domain;

/** Access level derived on every request. ANONYMOUS means no valid login. */
public enum Role {
    ANONYMOUS(0, null),
    CLIENT(1, "cliente"),
    STAFF(2, "funcionario"),
    ADMIN(3, "admin");

    private final /*@ spec_public @*/ int level;
    private final /*@ spec_public nullable @*/ String claim;

    Role(int level, /*@ nullable @*/ String claim) {
        this.level = level;
        this.claim = claim;
    }

    /** Value of the {@code role} claim in the JWT (read by the frontend middleware); null for ANONYMOUS. */
    //@ public normal_behavior
    //@   ensures \result == claim;
    //@ spec_pure
    public /*@ nullable @*/ String claim() {
        return claim;
    }

    //@ public normal_behavior
    //@   requires other != null;
    //@   ensures \result == (level >= other.level);
    //@ pure
    public boolean atLeast(Role other) {
        return level >= other.level;
    }

    //@ public normal_behavior
    //@   ensures \result == (this != ANONYMOUS);
    //@ pure
    public boolean isAuthenticated() {
        return this != ANONYMOUS;
    }
}
