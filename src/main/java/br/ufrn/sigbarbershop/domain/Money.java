package br.ufrn.sigbarbershop.domain;

/**
 * Immutable non-negative amount of money in cents (never {@code double}). The upper bound is the
 * largest value of the original {@code DECIMAL(10,2)} columns, 99,999,999.99. Operations that would
 * leave that range throw {@link ArithmeticException}; callers that can prove the bound use the
 * {@code normal_behavior} case.
 */
public final class Money {

    /** Largest amount representable in {@code DECIMAL(10,2)}: 99,999,999.99. */
    public static final long MAX_CENTS = 9_999_999_999L;

    private final /*@ spec_public @*/ long cents;

    //@ public invariant 0 <= cents && cents <= MAX_CENTS;

    //@ private normal_behavior
    //@   requires 0 <= cents && cents <= MAX_CENTS;
    //@   ensures this.cents == cents;
    //@ pure
    private Money(long cents) {
        this.cents = cents;
    }

    //@ public normal_behavior
    //@   requires 0 <= cents && cents <= MAX_CENTS;
    //@   ensures \result.cents == cents;
    //@ also
    //@ public exceptional_behavior
    //@   requires cents < 0 || cents > MAX_CENTS;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public static Money ofCents(long cents) {
        if (cents < 0 || cents > MAX_CENTS) {
            throw new IllegalArgumentException("cents out of range");
        }
        return new Money(cents);
    }

    /** Zero amount (a factory, not a constant: OpenJML needs a {@code static_initializer} spec for object constants). */
    //@ public normal_behavior
    //@   ensures \result.cents == 0;
    //@ pure
    public static Money zero() {
        return new Money(0L);
    }

    //@ public normal_behavior
    //@   ensures \result == cents;
    //@ pure
    public long cents() {
        return cents;
    }

    //@ public normal_behavior
    //@   ensures \result == (cents == 0);
    //@ pure
    public boolean isZero() {
        return cents == 0;
    }

    //@ public normal_behavior
    //@   requires other != null;
    //@   requires cents + other.cents <= MAX_CENTS;
    //@   ensures \result.cents == cents + other.cents;
    //@ also
    //@ public exceptional_behavior
    //@   requires other != null;
    //@   requires cents + other.cents > MAX_CENTS;
    //@   signals_only ArithmeticException;
    //@ pure
    public Money plus(Money other) {
        // Both operands are <= MAX_CENTS (about 1e10), so the long sum cannot overflow.
        long sum = cents + other.cents;
        if (sum > MAX_CENTS) {
            throw new ArithmeticException("money overflow");
        }
        return new Money(sum);
    }

    /** Exact subtraction; the result is never negative. */
    //@ public normal_behavior
    //@   requires other != null;
    //@   requires other.cents <= cents;
    //@   ensures \result.cents == cents - other.cents;
    //@ also
    //@ public exceptional_behavior
    //@   requires other != null;
    //@   requires other.cents > cents;
    //@   signals_only ArithmeticException;
    //@ pure
    public Money minus(Money other) {
        if (other.cents > cents) {
            throw new ArithmeticException("negative money");
        }
        return new Money(cents - other.cents);
    }

    /** Unit price times quantity (sale item subtotal). */
    //@ public normal_behavior
    //@   requires quantity >= 0;
    //@   requires cents * quantity <= MAX_CENTS;
    //@   ensures \result.cents == cents * quantity;
    //@ also
    //@ public exceptional_behavior
    //@   requires quantity < 0 || cents * quantity > MAX_CENTS;
    //@   signals_only IllegalArgumentException, ArithmeticException;
    //@ pure
    public Money times(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("negative quantity");
        }
        // Division instead of multiplication keeps the overflow test itself overflow-free.
        if (quantity != 0 && cents > MAX_CENTS / quantity) {
            throw new ArithmeticException("money overflow");
        }
        return new Money(cents * quantity);
    }

    /** Three-way comparison: -1, 0 or 1. */
    //@ requires other != null;
    //@ ensures \result == (cents < other.cents ? -1 : (cents == other.cents ? 0 : 1));
    //@ pure
    public int compareTo(Money other) {
        if (cents < other.cents) {
            return -1;
        }
        return cents == other.cents ? 0 : 1;
    }

    //@ requires other != null;
    //@ ensures \result == (cents > other.cents);
    //@ pure
    public boolean isGreaterThan(Money other) {
        return cents > other.cents;
    }

    /**
     * Plain decimal text with exactly two decimals, as Pydantic serializes {@code Decimal}
     * ({@code 3500 -> "35.00"}, {@code 5 -> "0.05"}).
     */
    //@ ensures \result != null;
    //@ pure
    public String toPlainString() {
        long units = cents / 100;
        long fraction = cents % 100;
        return units + (fraction < 10 ? ".0" : ".") + fraction;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money && cents == ((Money) o).cents;
    }

    // skipesc: value semantics conflict with the model fields of Object.jml (theHashCode / modelString).
    //@ skipesc
    @Override
    public int hashCode() {
        return Long.hashCode(cents);
    }

    //@ skipesc
    @Override
    public String toString() {
        return toPlainString();
    }
}
