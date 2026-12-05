package br.ufrn.sigbarbershop.service;

/**
 * Password hashing for {@code PESSOA.senha_hash} (MIGRATION_PLAN §7.2). The hash is self-describing
 * (algorithm, cost and salt inside the string), so {@link #verify} needs nothing else.
 */
public interface PasswordHasher {

    /** A new hash of {@code password}, with a random salt (two calls give different strings). */
    //@ public normal_behavior
    //@   requires password != null;
    //@   ensures \result != null && \result.length() <= 255;
    //@   ensures verify(\result, password);
    String hash(String password);

    /**
     * {@code password} matches {@code hash}. {@code false} (never an exception) when {@code hash} is
     * {@code null} or not in this hasher's format.
     */
    //@ public normal_behavior
    //@   requires password != null;
    //@   ensures hash == null ==> !\result;
    //@ pure
    boolean verify(/*@ nullable @*/ String hash, String password);
}
