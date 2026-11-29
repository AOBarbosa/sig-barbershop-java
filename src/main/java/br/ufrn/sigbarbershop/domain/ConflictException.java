package br.ufrn.sigbarbershop.domain;

/** Conflict with existing data or state (HTTP 409). */
public final class ConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    // pure: only stores the message (without it the ESC assumes 'assignable \everything' and
    // every caller that throws loses its invariants; docs/jml-notes.md, R19).
    //@ public normal_behavior
    //@   requires message != null;
    //@ pure
    public ConflictException(String message) {
        super(message);
    }

    //@ also
    //@   ensures \result == 409;
    //@ pure
    @Override
    public int status() {
        return 409;
    }
}
