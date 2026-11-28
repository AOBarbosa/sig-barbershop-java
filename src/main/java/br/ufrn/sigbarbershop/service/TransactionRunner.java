package br.ufrn.sigbarbershop.service;

/**
 * Transaction boundary used by every service (MIGRATION_PLAN §8.1). Implementations: in memory
 * (snapshot/restore of the repositories) and JDBC (a real MySQL transaction).
 *
 * <p><b>Atomicity:</b> the effects of {@code work} persist only if it finishes normally. If it
 * throws, every write made since the outermost {@code inTransaction} started is undone and the
 * same exception is rethrown unchanged.
 *
 * <p><b>Propagation REQUIRED:</b> a call made while a transaction is already open on the current
 * thread joins it. A nested call never commits or rolls back on its own; only the outermost call
 * decides. Consequently, if an outer work catches an exception thrown by a nested call and then
 * finishes normally, the writes of the nested call are kept.
 */
public interface TransactionRunner {

    //@ public normal_behavior
    //@   requires work != null;
    //@   ensures (* \result is the value returned by work.run() *);
    //@   ensures (* the writes of work are kept *);
    //@ also
    //@ public exceptional_behavior
    //@   requires work != null;
    //@   signals (RuntimeException e) (* e is the exception thrown by work.run() *);
    //@   signals (RuntimeException e) (* if this was the outermost call, no write of the
    //@                                   transaction persists *);
    //@   signals_only RuntimeException, Error;
    <T> /*@ nullable @*/ T inTransaction(TransactionalWork<T> work);

    /** True while the current thread is inside {@link #inTransaction}. */
    //@ pure
    boolean isInTransaction();
}
