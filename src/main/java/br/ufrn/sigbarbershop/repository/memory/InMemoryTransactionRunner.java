package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.service.TransactionRunner;
import br.ufrn.sigbarbershop.service.TransactionalWork;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * {@link TransactionRunner} for the in-memory repositories (MIGRATION_PLAN §8.1). A global
 * reentrant lock serializes transactions; the lock's hold count tells whether a call is the
 * outermost one. On entering the outermost call every registered {@link Snapshotable} takes a
 * snapshot; if the work throws, all of them are restored before the exception is rethrown.
 *
 * <p>Infrastructure: checked with RAC and tests, not ESC.
 */
public final class InMemoryTransactionRunner implements TransactionRunner {

    private final ReentrantLock lock = new ReentrantLock();
    private final List<Snapshotable<?>> repositories;

    //@ requires repositories != null;
    public InMemoryTransactionRunner(List<? extends Snapshotable<?>> repositories) {
        this.repositories = List.copyOf(repositories);
    }

    @Override
    public <T> T inTransaction(TransactionalWork<T> work) {
        if (work == null) {
            throw new NullPointerException("work");
        }
        lock.lock();
        try {
            if (lock.getHoldCount() > 1) {
                // REQUIRED: join the outer transaction; it alone commits or rolls back.
                return work.run();
            }
            List<Runnable> rollback = snapshotAll();
            try {
                return work.run();
            } catch (RuntimeException | Error e) {
                for (Runnable restore : rollback) {
                    restore.run();
                }
                throw e;
            }
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean isInTransaction() {
        return lock.isHeldByCurrentThread();
    }

    private List<Runnable> snapshotAll() {
        List<Runnable> rollback = new ArrayList<>(repositories.size());
        for (Snapshotable<?> repository : repositories) {
            rollback.add(restorerFor(repository));
        }
        return rollback;
    }

    /** Takes the snapshot now and returns the action that puts it back (captures {@code S}). */
    private static <S> Runnable restorerFor(Snapshotable<S> repository) {
        S state = repository.snapshot();
        return () -> repository.restore(state);
    }
}
