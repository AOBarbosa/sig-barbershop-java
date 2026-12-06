package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.service.TransactionRunner;
import br.ufrn.sigbarbershop.service.TransactionalWork;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * {@link TransactionRunner} over MySQL (MIGRATION_PLAN §8.1). The outermost call borrows a
 * connection from the {@link SimpleConnectionPool}, turns autocommit off and keeps the connection
 * in a {@code ThreadLocal} (the connection context) so every repository called by the work uses
 * the same transaction. Normal end: commit; any exception: rollback and rethrow it unchanged.
 * A nested call joins the open transaction (propagation REQUIRED).
 *
 * <p>Outside a transaction (only the repository contract tests do this), {@link #withConnection}
 * borrows a connection for a single statement group in autocommit mode.
 *
 * <p>Infrastructure: checked with {@code --check} and tests, not ESC.
 */
public final class JdbcTransactionRunner implements TransactionRunner {

    /** How long a request waits for a free connection (the original pool raised at once). */
    public static final long BORROW_TIMEOUT_MILLIS = 10_000L;

    /** Work that uses a connection. */
    @FunctionalInterface
    public interface SqlWork<T> {
        /*@ nullable @*/ T run(Connection connection) throws SQLException;
    }

    private final SimpleConnectionPool pool;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();

    public JdbcTransactionRunner(SimpleConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public <T> /*@ nullable @*/ T inTransaction(TransactionalWork<T> work) {
        if (work == null) {
            throw new NullPointerException("work");
        }
        if (current.get() != null) {
            return work.run(); // REQUIRED: join; only the outermost call commits or rolls back
        }
        Connection c = borrow();
        current.set(c);
        try {
            c.setAutoCommit(false);
            T result = work.run();
            c.commit();
            return result;
        } catch (RuntimeException | Error e) {
            rollbackQuietly(c, e);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(c, e);
            throw new DataAccessException("commit failed", e);
        } finally {
            current.remove();
            try {
                c.setAutoCommit(true);
            } catch (SQLException ignored) {
                // the pool validates the connection on the next borrow
            }
            pool.release(c);
        }
    }

    @Override
    public boolean isInTransaction() {
        return current.get() != null;
    }

    /**
     * Runs {@code work} on the connection of the open transaction, or on a connection borrowed in
     * autocommit mode when there is none. {@link SQLException}s become {@link DataAccessException}.
     */
    public <T> /*@ nullable @*/ T withConnection(SqlWork<T> work) {
        Connection open = current.get();
        try {
            if (open != null) {
                return work.run(open);
            }
            Connection c = borrow();
            try {
                return work.run(c);
            } finally {
                pool.release(c);
            }
        } catch (SQLException e) {
            throw new DataAccessException(e.getMessage() == null ? "database error" : e.getMessage(), e);
        }
    }

    private Connection borrow() {
        try {
            return pool.borrow(BORROW_TIMEOUT_MILLIS);
        } catch (SQLException e) {
            throw new DataAccessException("could not open a database connection", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataAccessException("interrupted while waiting for a database connection", e);
        }
    }

    private static void rollbackQuietly(Connection c, Throwable cause) {
        try {
            c.rollback();
        } catch (SQLException e) {
            cause.addSuppressed(e);
        }
    }
}
