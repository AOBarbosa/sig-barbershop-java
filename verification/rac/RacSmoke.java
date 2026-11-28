import br.ufrn.sigbarbershop.domain.Money;

/**
 * RAC smoke test (issue E6-1): exercises Money compiled with {@code openjml --rac}. Any contract
 * violated at run time is reported by the JML runtime on stderr. Not part of the Maven build.
 */
public final class RacSmoke {

    private RacSmoke() {
    }

    public static void main(String[] args) {
        Money price = Money.ofCents(3500);
        Money total = price.times(3).plus(Money.ofCents(150)).minus(Money.ofCents(50));
        check("106.00".equals(total.toPlainString()), "total");
        check(Money.zero().isZero(), "zero");
        check(total.compareTo(price) == 1 && total.isGreaterThan(price), "comparison");
        try {
            Money.ofCents(Money.MAX_CENTS).plus(Money.ofCents(1));
            check(false, "overflow must throw");
        } catch (ArithmeticException expected) {
            // exceptional_behavior of plus
        }
        System.out.println("RAC smoke OK: " + total);
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("RAC smoke failed: " + what);
        }
    }
}
