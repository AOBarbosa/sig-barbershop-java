package br.ufrn.sigbarbershop.domain;

/** Authenticated but not allowed (HTTP 403). */
public final class ForbiddenException extends DomainException {

    private static final long serialVersionUID = 1L;

    // pure: only stores the message (without it the ESC assumes 'assignable \everything' and
    // every caller that throws loses its invariants; docs/jml-notes.md, R19).
    //@ public normal_behavior
    //@   requires message != null;
    //@ pure
    public ForbiddenException(String message) {
        super(message);
    }

    //@ also
    //@   ensures \result == 403;
    //@ pure
    @Override
    public int status() {
        return 403;
    }
}
