package br.ufrn.sigbarbershop.domain;

/**
 * Points balance of one client: {@code saldo = Σ ACUMULA − Σ USA}. Decision D3 = A: redemptions
 * are allowed only up to the balance, so the balance is never negative.
 *
 * <p>Invariant {@code 0 <= balance}; {@code redeem} has {@code ensures balance == \old(balance) - cost}.
 * The balance is bounded by {@link #MAX_BALANCE} so every operation is provably overflow-free.
 */
public final class PointsLedger {

    /** Upper bound on a balance (far above any real value; keeps the arithmetic safe). */
    public static final long MAX_BALANCE = 1_000_000_000_000_000L;

    /** Upper bound on the number of movements loaded at once. */
    public static final int MAX_MOVEMENTS = 1_000_000;

    private /*@ spec_public @*/ long balance;

    //@ public invariant 0 <= balance && balance <= MAX_BALANCE;

    /** Empty ledger (client without movements). */
    //@ public normal_behavior
    //@   ensures balance == 0;
    //@ pure
    public PointsLedger() {
        this.balance = 0;
    }

    //@ private normal_behavior
    //@   requires 0 <= balance && balance <= MAX_BALANCE;
    //@   ensures this.balance == balance;
    //@ pure
    private PointsLedger(long balance) {
        this.balance = balance;
    }

    /**
     * Balance computed from the client's history: {@code Σ ACUMULA − Σ USA}. Rejects a history
     * whose balance would be negative or too large (inconsistent data). Which histories are
     * consistent needs {@code \sum}, which the ESC lacks, so the contract admits both outcomes;
     * the values are covered by unit tests.
     */
    //@ public behavior
    //@   requires movements != null;
    //@   requires (\forall int i; 0 <= i && i < movements.length; movements[i] != null);
    //@   ensures 0 <= \result.balance && \result.balance <= MAX_BALANCE;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public static PointsLedger of(PointsMovement[] movements) {
        if (movements.length > MAX_MOVEMENTS) {
            throw new IllegalArgumentException("too many movements");
        }
        long sum = 0;
        //@ maintaining 0 <= i && i <= movements.length;
        //@ maintaining -((long) i * Integer.MAX_VALUE) <= sum && sum <= (long) i * Integer.MAX_VALUE;
        //@ decreases movements.length - i;
        for (int i = 0; i < movements.length; i++) {
            if (movements[i].type() == MovementType.ACUMULA) {
                sum = sum + movements[i].points();
            } else {
                sum = sum - movements[i].points();
            }
        }
        if (sum < 0 || sum > MAX_BALANCE) {
            throw new IllegalArgumentException("inconsistent points history");
        }
        return new PointsLedger(sum);
    }

    //@ public normal_behavior
    //@   ensures \result == balance;
    //@ pure
    public long balance() {
        return balance;
    }

    //@ public normal_behavior
    //@   requires cost > 0;
    //@   ensures \result == (balance >= cost);
    //@ pure
    public boolean canRedeem(long cost) {
        return balance >= cost;
    }

    /** Credits {@code points} (accrual on a paid sale or a concluded appointment). */
    //@ public normal_behavior
    //@   requires points > 0 && balance + points <= MAX_BALANCE;
    //@   assignable balance;
    //@   ensures balance == \old(balance) + points;
    //@ also
    //@ public exceptional_behavior
    //@   requires points <= 0;
    //@   assignable \nothing;
    //@   signals_only IllegalArgumentException;
    //@ also
    //@ public exceptional_behavior
    //@   requires points > 0 && balance + points > MAX_BALANCE;
    //@   assignable \nothing;
    //@   signals_only ArithmeticException;
    public void accrue(long points) {
        if (points <= 0) {
            throw new IllegalArgumentException("points must be > 0");
        }
        if (points > MAX_BALANCE - balance) {
            throw new ArithmeticException("points overflow");
        }
        balance = balance + points;
    }

    /** Debits {@code cost} (redemption). 422 "Saldo de pontos insuficiente" when the balance is lower. */
    //@ public normal_behavior
    //@   requires cost > 0 && cost <= balance;
    //@   assignable balance;
    //@   ensures balance == \old(balance) - cost;
    //@ also
    //@ public exceptional_behavior
    //@   requires cost <= 0;
    //@   assignable \nothing;
    //@   signals_only IllegalArgumentException;
    //@ also
    //@ public exceptional_behavior
    //@   requires cost > 0 && cost > balance;
    //@   assignable \nothing;
    //@   signals_only BusinessRuleException;
    public void redeem(long cost) {
        if (cost <= 0) {
            throw new IllegalArgumentException("cost must be > 0");
        }
        if (cost > balance) {
            throw new BusinessRuleException(DomainMessages.INSUFFICIENT_POINTS);
        }
        balance = balance - cost;
    }
}
