package br.ufrn.sigbarbershop.repository.jdbc;

/**
 * A database failure ({@link java.sql.SQLException}) seen by the JDBC repositories. Unchecked, so
 * it crosses the services and the transaction runner rolls back; the HTTP layer answers 500 without
 * exposing the message, like any unexpected error.
 */
public final class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
