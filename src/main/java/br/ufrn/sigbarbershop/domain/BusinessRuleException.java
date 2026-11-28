package br.ufrn.sigbarbershop.domain;

/** Business rule violated (HTTP 422). */
public final class BusinessRuleException extends DomainException {

    private static final long serialVersionUID = 1L;

    //@ requires message != null;
    public BusinessRuleException(String message) {
        super(message);
    }

    //@ also
    //@   ensures \result == 422;
    //@ pure
    @Override
    public int status() {
        return 422;
    }
}
