import br.ufrn.sigbarbershop.repository.jdbc.PoolExhaustedException;
import br.ufrn.sigbarbershop.repository.jdbc.SimpleConnectionPool;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * RAC driver for SimpleConnectionPool (issue E8-1): runs more threads than connections against the
 * pool compiled with {@code openjml --rac}, so the invariant {@code borrowedCount + freeCount() ==
 * size} and the borrow/release contracts are checked at every call. Violations are reported by the
 * JML runtime on stderr. Not part of the Maven build.
 */
public final class PoolRac {

    private PoolRac() {
    }

    private static Connection fake() {
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[] {Connection.class}, (proxy, m, args) -> {
                    switch (m.getName()) {
                        case "getAutoCommit": return autoCommit.get();
                        case "setAutoCommit": autoCommit.set((Boolean) args[0]); return null;
                        case "isValid": return true;
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        default: return null;
                    }
                });
    }

    public static void main(String[] args) throws Exception {
        SimpleConnectionPool pool = new SimpleConnectionPool(PoolRac::fake);
        Thread[] threads = new Thread[12];
        for (int t = 0; t < threads.length; t++) {
            threads[t] = new Thread(() -> {
                for (int r = 0; r < 200; r++) {
                    try {
                        Connection c = pool.borrow(10_000);
                        c.setAutoCommit(r % 2 == 0);
                        pool.release(c);
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                }
            });
            threads[t].start();
        }
        for (Thread t : threads) {
            t.join();
        }
        check(pool.borrowedCount() == 0 && pool.freeCount() == 5, "all released");

        Connection[] held = new Connection[5];
        for (int i = 0; i < 5; i++) {
            held[i] = pool.borrow(0);
        }
        try {
            pool.borrow(10);
            check(false, "exhaustion");
        } catch (PoolExhaustedException expected) {
            // ok
        }
        for (Connection c : held) {
            pool.release(c);
        }
        pool.close();
        System.out.println("RAC pool OK: 2400 borrow/release in 12 threads");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}
