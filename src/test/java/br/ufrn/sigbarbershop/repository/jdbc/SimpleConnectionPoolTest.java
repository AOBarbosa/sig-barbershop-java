package br.ufrn.sigbarbershop.repository.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class SimpleConnectionPoolTest {

    /** State behind a fake {@link Connection}. */
    static final class FakeState {
        volatile boolean autoCommit = true;
        volatile boolean valid = true;
        volatile boolean closed;
        volatile boolean failRollback;
        final AtomicInteger rollbacks = new AtomicInteger();
    }

    /** Opens fake connections and remembers their state. */
    static final class FakeFactory implements SimpleConnectionPool.ConnectionFactory {
        final List<FakeState> opened = new ArrayList<>();
        final List<Connection> connections = new ArrayList<>();
        volatile boolean fail;

        @Override
        public synchronized Connection open() throws SQLException {
            if (fail) {
                throw new SQLException("database down");
            }
            FakeState st = new FakeState();
            Connection c = (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getAutoCommit": return st.autoCommit;
                            case "setAutoCommit": st.autoCommit = (Boolean) args[0]; return null;
                            case "rollback":
                                if (st.failRollback) {
                                    throw new SQLException("connection lost");
                                }
                                st.rollbacks.incrementAndGet();
                                return null;
                            case "isValid": return st.valid && !st.closed;
                            case "close": st.closed = true; return null;
                            case "isClosed": return st.closed;
                            case "hashCode": return System.identityHashCode(proxy);
                            case "equals": return proxy == args[0];
                            case "toString": return "FakeConnection";
                            default: throw new UnsupportedOperationException(method.getName());
                        }
                    });
            opened.add(st);
            connections.add(c);
            return c;
        }

        synchronized int openedCount() {
            return opened.size();
        }

        synchronized FakeState state(Connection c) {
            return opened.get(connections.indexOf(c));
        }
    }

    private final FakeFactory factory = new FakeFactory();

    @Test
    void defaultSizeIsFiveAndCreationIsLazy() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        assertEquals(5, pool.size());
        assertEquals(0, factory.openedCount(), "nothing opened before the first borrow");
        assertEquals(5, pool.freeCount());

        Connection c = pool.borrow(0);
        assertEquals(1, factory.openedCount());
        assertTrue(pool.isBorrowed(c));
        assertEquals(1, pool.borrowedCount());
        assertEquals(4, pool.freeCount());

        pool.release(c);
        assertFalse(pool.isBorrowed(c));
        assertSame(c, pool.borrow(0), "a free opened connection is reused");
        assertEquals(1, factory.openedCount());
    }

    @Test
    void exhaustionAfterTimeout() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        Set<Connection> distinct = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            distinct.add(pool.borrow(0));
        }
        assertEquals(5, distinct.size());
        assertEquals(0, pool.freeCount());

        long t0 = System.nanoTime();
        assertThrows(PoolExhaustedException.class, () -> pool.borrow(100));
        assertTrue(System.nanoTime() - t0 >= TimeUnit.MILLISECONDS.toNanos(90), "waited the timeout");
        assertThrows(PoolExhaustedException.class, () -> pool.borrow(0));
        assertEquals(5, pool.borrowedCount());
    }

    @Test
    void releaseWakesUpAWaitingBorrower() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory, 1);
        Connection held = pool.borrow(0);
        ExecutorService exec = Executors.newSingleThreadExecutor();
        try {
            Future<Connection> waiting = exec.submit(() -> pool.borrow(10_000));
            Thread.sleep(100);
            assertFalse(waiting.isDone(), "blocked while the only connection is borrowed");
            pool.release(held);
            assertSame(held, waiting.get(5, TimeUnit.SECONDS));
        } finally {
            exec.shutdownNow();
        }
    }

    @Test
    void moreThreadsThanConnections() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        int threads = 20;
        int rounds = 50;
        AtomicInteger inUse = new AtomicInteger();
        AtomicInteger maxInUse = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService exec = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            futures.add(exec.submit(() -> {
                start.await();
                for (int r = 0; r < rounds; r++) {
                    Connection c = pool.borrow(10_000);
                    int now = inUse.incrementAndGet();
                    maxInUse.accumulateAndGet(now, Math::max);
                    c.setAutoCommit(r % 2 == 0); // half of them leave a "transaction" open
                    Thread.yield();
                    inUse.decrementAndGet();
                    pool.release(c);
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get(20, TimeUnit.SECONDS);
        }
        exec.shutdown();

        assertTrue(maxInUse.get() <= 5, "never more than 5 borrowed at once: " + maxInUse.get());
        assertEquals(5, factory.openedCount(), "at most 5 physical connections");
        assertEquals(0, pool.borrowedCount());
        assertEquals(5, pool.freeCount());
        for (FakeState st : factory.opened) {
            assertTrue(st.autoCommit, "every connection back in autocommit");
        }
    }

    @Test
    void releaseRollsBackAnOpenTransaction() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        Connection c = pool.borrow(0);
        FakeState st = factory.state(c);
        assertTrue(st.autoCommit, "borrowed in autocommit");

        c.setAutoCommit(false);
        pool.release(c);
        assertEquals(1, st.rollbacks.get());
        assertTrue(st.autoCommit);

        Connection again = pool.borrow(0);
        pool.release(again);
        assertEquals(1, st.rollbacks.get(), "no rollback in autocommit mode");
    }

    @Test
    void connectionThatFailsTheRollbackIsDiscarded() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory, 1);
        Connection c = pool.borrow(0);
        FakeState st = factory.state(c);
        c.setAutoCommit(false);
        st.failRollback = true;

        pool.release(c);
        assertTrue(st.closed);
        assertEquals(0, pool.borrowedCount());
        assertNotSame(c, pool.borrow(0), "a new connection replaces it");
        assertEquals(2, factory.openedCount());
    }

    @Test
    void releasingWhatIsNotBorrowedIsRejected() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        Connection c = pool.borrow(0);
        pool.release(c);
        assertThrows(IllegalArgumentException.class, () -> pool.release(c), "double release");
        Connection stranger = new FakeFactory().open();
        assertThrows(IllegalArgumentException.class, () -> pool.release(stranger));
        assertEquals(0, pool.borrowedCount());
    }

    @Test
    void brokenConnectionIsReplacedOnBorrow() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory, 1);
        Connection c = pool.borrow(0);
        pool.release(c);
        factory.state(c).valid = false;

        Connection fresh = pool.borrow(0);
        assertNotSame(c, fresh);
        assertTrue(factory.state(c).closed, "the broken one is closed");
        assertTrue(pool.isBorrowed(fresh));
    }

    @Test
    void openFailureLeavesTheSlotFree() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory, 1);
        factory.fail = true;
        assertThrows(SQLException.class, () -> pool.borrow(0));
        assertEquals(0, pool.borrowedCount());

        factory.fail = false;
        assertTrue(pool.isBorrowed(pool.borrow(0)));
    }

    @Test
    void closeClosesEverythingAndStopsBorrowers() throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(factory, 2);
        Connection a = pool.borrow(0);
        pool.release(pool.borrow(0));
        Connection b = pool.borrow(0);
        ExecutorService exec = Executors.newSingleThreadExecutor();
        try {
            Future<Connection> waiting = exec.submit(() -> pool.borrow(10_000));
            Thread.sleep(100);
            pool.close();
            Exception e = assertThrows(Exception.class, () -> waiting.get(5, TimeUnit.SECONDS));
            assertTrue(e.getCause() instanceof IllegalStateException, "waiting borrower fails: " + e);
        } finally {
            exec.shutdownNow();
        }
        assertTrue(factory.state(a).closed);
        assertTrue(factory.state(b).closed);
        assertThrows(IllegalStateException.class, () -> pool.borrow(0));
        pool.close(); // idempotent
    }

    @Test
    void invalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new SimpleConnectionPool(factory, 0));
        SimpleConnectionPool pool = new SimpleConnectionPool(factory);
        assertThrows(IllegalArgumentException.class, () -> pool.borrow(-1));
        assertFalse(pool.isBorrowed(null));
    }
}
