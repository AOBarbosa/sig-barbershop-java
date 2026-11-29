package br.ufrn.sigbarbershop.domain;

/**
 * Business-rule failure carrying the HTTP status and the exact {@code detail} text of the
 * original Python API (replaces FastAPI's {@code HTTPException}). Messages come from
 * {@link DomainMessages}; they are ASCII, without accents, to keep parity.
 */
public abstract class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    // Own copy of the message: getMessage() is nullable for the ESC, detail() is not.
    private final /*@ spec_public @*/ String detail;

    //@ protected normal_behavior
    //@   requires message != null;
    //@   ensures detail == message;
    //@ pure
    protected DomainException(String message) {
        super(message);
        this.detail = message;
    }

    /** HTTP status code the HTTP layer must answer with. */
    //@ ensures 400 <= \result && \result <= 499;
    public abstract int status();

    /** The {@code detail} field of the JSON error body (same text as {@code getMessage()}). */
    //@ public normal_behavior
    //@   ensures \result == detail;
    //@ spec_pure
    public String detail() {
        return detail;
    }
}
