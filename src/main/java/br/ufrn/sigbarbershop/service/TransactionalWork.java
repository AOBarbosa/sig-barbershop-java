package br.ufrn.sigbarbershop.service;

/**
 * Unit of work run inside a transaction by {@link TransactionRunner}. Failures are reported with
 * unchecked exceptions ({@code DomainException} or any other {@code RuntimeException}).
 *
 * @param <T> result type ({@code Void} when there is none)
 */
@FunctionalInterface
public interface TransactionalWork<T> {

    /*@ nullable @*/ T run();
}
