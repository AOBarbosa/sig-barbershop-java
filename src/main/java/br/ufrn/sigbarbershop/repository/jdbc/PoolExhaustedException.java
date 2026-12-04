package br.ufrn.sigbarbershop.repository.jdbc;

/** No connection became free within the timeout of {@link SimpleConnectionPool#borrow(long)}. */
public final class PoolExhaustedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PoolExhaustedException(String message) {
        super(message);
    }
}
