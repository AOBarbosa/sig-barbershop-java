package br.ufrn.sigbarbershop.domain;

/** Authenticated but not allowed (HTTP 403). */
public final class ForbiddenException extends DomainException {

    private static final long serialVersionUID = 1L;

    //@ requires message != null;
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
