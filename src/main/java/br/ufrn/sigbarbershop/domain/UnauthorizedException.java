package br.ufrn.sigbarbershop.domain;

/** Not authenticated (HTTP 401). */
public final class UnauthorizedException extends DomainException {

    private static final long serialVersionUID = 1L;

    // pure: only stores the message (without it the ESC assumes 'assignable \everything' and
    // every caller that throws loses its invariants; docs/jml-notes.md, R19).
    //@ public normal_behavior
    //@   requires message != null;
    //@ pure
    public UnauthorizedException(String message) {
        super(message);
    }

    //@ also
    //@   ensures \result == 401;
    //@ pure
    @Override
    public int status() {
        return 401;
    }
}
