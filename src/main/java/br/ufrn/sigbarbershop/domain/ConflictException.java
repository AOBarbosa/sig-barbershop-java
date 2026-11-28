package br.ufrn.sigbarbershop.domain;

/** Conflict with existing data or state (HTTP 409). */
public final class ConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    //@ requires message != null;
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
