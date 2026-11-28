package br.ufrn.sigbarbershop.domain;

/**
 * Business-rule failure carrying the HTTP status and the exact {@code detail} text of the
 * original Python API (replaces FastAPI's {@code HTTPException}). Messages come from
 * {@link DomainMessages}; they are ASCII, without accents, to keep parity.
 */
public abstract class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    protected DomainException(String message) {
        super(message);
    }

    /** HTTP status code the HTTP layer must answer with. */
    //@ ensures 400 <= \result && \result <= 499;
    public abstract int status();

    /** The {@code detail} field of the JSON error body. */
    public String detail() {
        return getMessage();
    }
}
