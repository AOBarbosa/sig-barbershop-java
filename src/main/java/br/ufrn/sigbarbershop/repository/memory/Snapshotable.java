package br.ufrn.sigbarbershop.repository.memory;

/**
 * In-memory repository that can take part in an {@code InMemoryTransactionRunner} transaction:
 * it copies its whole state on {@link #snapshot()} and puts that copy back on {@link #restore}.
 *
 * @param <S> type of the state copy (opaque to the runner)
 */
public interface Snapshotable<S> {

    /**
     * Independent copy of the current state: later writes to the repository must not change it
     * (copy the collections, and the entities too if they are mutable).
     */
    //@ ensures \result != null;
    S snapshot();

    /** Replaces the whole state with {@code state}, a value returned by {@link #snapshot()}. */
    //@ requires state != null;
    void restore(S state);
}
