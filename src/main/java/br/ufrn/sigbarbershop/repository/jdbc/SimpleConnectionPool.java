package br.ufrn.sigbarbershop.repository.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Fixed-size JDBC connection pool (MIGRATION_PLAN §8.2), without HikariCP. Size 5 like the original
 * ({@code pool_size=5}); connections are opened lazily, in autocommit mode.
 *
 * <ul>
 *   <li>{@link #borrow(long)} waits for a free slot up to the timeout ({@link PoolExhaustedException}
 *       otherwise), checks the connection with {@code isValid(2)} and replaces it when broken.</li>
 *   <li>{@link #release(Connection)} rolls back a transaction left open ({@code autoCommit == false})
 *       and restores autocommit, like {@code get_db} in the original; then frees the slot.</li>
 *   <li>{@link #close()} closes every connection (shutdown).</li>
 * </ul>
 *
 * <p>All state is guarded by the monitor ({@code synchronized} + {@code wait/notifyAll}). The
 * invariants below are infrastructure contracts checked with RAC and tests, not ESC.
 */
public final class SimpleConnectionPool implements AutoCloseable {

    /** Pool size of the original API. */
    public static final int DEFAULT_SIZE = 5;

    /** Seconds given to {@link Connection#isValid(int)}. */
    private static final int VALIDATION_TIMEOUT_SECONDS = 2;

    /** Opens a new physical connection. */
    @FunctionalInterface
    public interface ConnectionFactory {
        Connection open() throws SQLException;
    }

    private final ConnectionFactory factory;
    private final /*@ spec_public @*/ /*@ nullable @*/ Connection /*@ non_null @*/ [] all;
    private final /*@ spec_public @*/ boolean[] borrowed;
    private /*@ spec_public @*/ int borrowedCount;
    private /*@ spec_public @*/ boolean closed;

    //@ public invariant all.length == borrowed.length && all.length > 0;
    //@ public invariant 0 <= borrowedCount && borrowedCount <= all.length;
    //@ public invariant borrowedCount == (\num_of int i; 0 <= i && i < borrowed.length; borrowed[i]);
    //@ public invariant (\forall int i; 0 <= i && i < all.length; borrowed[i] ==> all[i] != null);

    //@ public normal_behavior
    //@   requires factory != null && size > 0;
    //@   ensures all.length == size && borrowedCount == 0 && !closed;
    //@ also
    //@ public exceptional_behavior
    //@   requires factory != null && size <= 0;
    //@   signals_only IllegalArgumentException;
    public SimpleConnectionPool(ConnectionFactory factory, int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be > 0");
        }
        this.factory = factory;
        this.all = new Connection[size];
        this.borrowed = new boolean[size];
        this.borrowedCount = 0;
        this.closed = false;
    }

    /** Pool of {@link #DEFAULT_SIZE} connections. */
    public SimpleConnectionPool(ConnectionFactory factory) {
        this(factory, DEFAULT_SIZE);
    }

    /**
     * A free, valid connection in autocommit mode. Waits up to {@code timeoutMillis} for a slot
     * ({@code 0}: does not wait). If opening a connection fails, the slot stays free.
     */
    //@ public behavior
    //@   requires timeoutMillis >= 0;
    //@   ensures isBorrowed(\result);
    //@   signals_only SQLException, PoolExhaustedException, IllegalStateException, InterruptedException;
    //@ also
    //@ public behavior
    //@   requires timeoutMillis >= 0 && !closed && borrowedCount < all.length;
    //@   ensures borrowedCount == \old(borrowedCount) + 1;
    //@   signals (SQLException e) borrowedCount == \old(borrowedCount);
    public synchronized Connection borrow(long timeoutMillis) throws SQLException, InterruptedException {
        if (timeoutMillis < 0) {
            throw new IllegalArgumentException("timeout must be >= 0");
        }
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (!closed && borrowedCount == all.length) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                throw new PoolExhaustedException("No free connection after " + timeoutMillis + " ms");
            }
            wait(remaining);
        }
        if (closed) {
            throw new IllegalStateException("pool closed");
        }
        int slot = freeSlot();
        /*@ nullable @*/ Connection current = all[slot];
        if (current != null && !isValid(current)) {
            closeQuietly(current);
            all[slot] = null;
            current = null;
        }
        Connection c = current != null ? current : open();
        all[slot] = c;
        borrowed[slot] = true;
        borrowedCount++;
        return c;
    }

    /**
     * Returns {@code c} to the pool, rolling back an open transaction first. A connection that fails
     * the rollback is closed and its slot reopened on the next borrow.
     */
    //@ public normal_behavior
    //@   requires c != null && isBorrowed(c);
    //@   ensures !isBorrowed(c);
    //@   ensures borrowedCount == \old(borrowedCount) - 1;
    //@ also
    //@ public exceptional_behavior
    //@   requires c != null && !isBorrowed(c);
    //@   signals_only IllegalArgumentException;
    public synchronized void release(Connection c) {
        int slot = slotOf(c);
        if (slot < 0) {
            throw new IllegalArgumentException("connection not borrowed from this pool");
        }
        try {
            if (!c.getAutoCommit()) {
                c.rollback();
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            closeQuietly(c);
            all[slot] = null;
        }
        borrowed[slot] = false;
        borrowedCount--;
        notifyAll();
    }

    /** {@code c} is currently borrowed from this pool. */
    //@ public normal_behavior
    //@   ensures \result == (\exists int i; 0 <= i && i < all.length; borrowed[i] && all[i] == c);
    //@ pure
    public synchronized boolean isBorrowed(/*@ nullable @*/ Connection c) {
        return slotOf(c) >= 0;
    }

    //@ public normal_behavior
    //@   ensures \result == all.length;
    //@ pure
    public int size() {
        return all.length;
    }

    //@ public normal_behavior
    //@   ensures \result == borrowedCount;
    //@ pure
    public synchronized int borrowedCount() {
        return borrowedCount;
    }

    /** Free slots, including the ones whose connection was not opened yet. */
    //@ public normal_behavior
    //@   ensures \result == all.length - borrowedCount;
    //@   ensures borrowedCount + \result == size();
    //@ pure
    public synchronized int freeCount() {
        return all.length - borrowedCount;
    }

    /** Closes every connection, borrowed or not; later and waiting borrows fail. Idempotent. */
    //@ also
    //@ public normal_behavior
    //@   ensures closed;
    @Override
    public synchronized void close() {
        closed = true;
        for (int i = 0; i < all.length; i++) {
            /*@ nullable @*/ Connection c = all[i];
            if (c != null) {
                closeQuietly(c);
            }
        }
        notifyAll();
    }

    /** Free slot, preferring one that already has a connection (lazy creation). */
    private int freeSlot() {
        int empty = -1;
        for (int i = 0; i < all.length; i++) {
            if (!borrowed[i]) {
                if (all[i] != null) {
                    return i;
                }
                if (empty < 0) {
                    empty = i;
                }
            }
        }
        if (empty < 0) {
            throw new IllegalStateException("unreachable: no free slot");
        }
        return empty;
    }

    private int slotOf(/*@ nullable @*/ Connection c) {
        if (c == null) {
            return -1;
        }
        for (int i = 0; i < all.length; i++) {
            if (borrowed[i] && all[i] == c) {
                return i;
            }
        }
        return -1;
    }

    /** New physical connection in autocommit mode. */
    private Connection open() throws SQLException {
        Connection fresh = factory.open();
        try {
            fresh.setAutoCommit(true);
        } catch (SQLException e) {
            closeQuietly(fresh);
            throw e;
        }
        return fresh;
    }

    private static boolean isValid(Connection c) {
        try {
            return c.isValid(VALIDATION_TIMEOUT_SECONDS);
        } catch (SQLException e) {
            return false;
        }
    }

    private static void closeQuietly(Connection c) {
        try {
            c.close();
        } catch (SQLException ignored) {
            // the connection is being discarded
        }
    }
}
