package br.ufrn.sigbarbershop.domain;

/** Business rule violated (HTTP 422). */
public final class BusinessRuleException extends DomainException {

    private static final long serialVersionUID = 1L;

    // pure: only stores the message (without it the ESC assumes 'assignable \everything' and
    // every caller that throws loses its invariants; docs/jml-notes.md, R19).
    //@ public normal_behavior
    //@   requires message != null;
    //@ pure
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
