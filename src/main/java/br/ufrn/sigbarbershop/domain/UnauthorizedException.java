package br.ufrn.sigbarbershop.domain;

/** Not authenticated (HTTP 401). */
public final class UnauthorizedException extends DomainException {

    private static final long serialVersionUID = 1L;

    //@ requires message != null;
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
