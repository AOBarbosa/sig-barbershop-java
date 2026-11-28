package br.ufrn.sigbarbershop.domain;

/**
 * Immutable non-negative percentage in hundredths ({@code 4000 == 40%}, {@code 1250 == 12.5%}),
 * used for the barber's {@code comissao_percentual}. The upper bound is the largest value of the
 * original {@code DECIMAL(5,2)} column, 999.99.
 */
public final class Percentage {

    /** Largest value representable in {@code DECIMAL(5,2)}: 999.99. */
    public static final long MAX_HUNDREDTHS = 99_999L;

    private final /*@ spec_public @*/ long hundredths;

    //@ public invariant 0 <= hundredths && hundredths <= MAX_HUNDREDTHS;

    //@ private normal_behavior
    //@   requires 0 <= hundredths && hundredths <= MAX_HUNDREDTHS;
    //@   ensures this.hundredths == hundredths;
    //@ pure
    private Percentage(long hundredths) {
        this.hundredths = hundredths;
    }

    //@ public normal_behavior
    //@   requires 0 <= hundredths && hundredths <= MAX_HUNDREDTHS;
    //@   ensures \result.hundredths == hundredths;
    //@ also
    //@ public exceptional_behavior
    //@   requires hundredths < 0 || hundredths > MAX_HUNDREDTHS;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public static Percentage ofHundredths(long hundredths) {
        if (hundredths < 0 || hundredths > MAX_HUNDREDTHS) {
            throw new IllegalArgumentException("percentage out of range");
        }
        return new Percentage(hundredths);
    }

    //@ ensures \result == hundredths;
    //@ pure
    public long hundredths() {
        return hundredths;
    }

    /**
     * Text as Python's {@code repr(float)} for values with at most two decimals: integer part,
     * a dot and the decimals without trailing zeros, at least one ({@code 4000 -> "40.0"},
     * {@code 1250 -> "12.5"}, {@code 3333 -> "33.33"}, {@code 5 -> "0.05"}).
     */
    //@ ensures \result != null;
    //@ pure
    public String toPythonFloatString() {
        long units = hundredths / 100;
        long fraction = hundredths % 100;
        if (fraction == 0) {
            return units + ".0";
        }
        if (fraction % 10 == 0) {
            return units + "." + (fraction / 10);
        }
        return units + (fraction < 10 ? ".0" : ".") + fraction;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Percentage && hundredths == ((Percentage) o).hundredths;
    }

    // skipesc: value semantics conflict with the model fields of Object.jml (theHashCode / modelString).
    //@ skipesc
    @Override
    public int hashCode() {
        return Long.hashCode(hundredths);
    }

    //@ skipesc
    @Override
    public String toString() {
        return toPythonFloatString();
    }
}
