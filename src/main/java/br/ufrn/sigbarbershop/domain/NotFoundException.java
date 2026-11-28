package br.ufrn.sigbarbershop.domain;

/** Entity not found (HTTP 404). */
public final class NotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    //@ requires message != null;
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
