package br.ufrn.sigbarbershop.domain;

/** Entity not found (HTTP 404). */
public final class NotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    // pure: only stores the message (without it the ESC assumes 'assignable \everything' and
    // every caller that throws loses its invariants; docs/jml-notes.md, R19).
    //@ public normal_behavior
    //@   requires message != null;
    //@ pure
    public NotFoundException(String message) {
        super(message);
    }

    //@ also
    //@   ensures \result == 404;
    //@ pure
    @Override
    public int status() {
        return 404;
    }
}
