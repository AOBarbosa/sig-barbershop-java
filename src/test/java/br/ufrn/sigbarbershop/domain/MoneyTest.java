package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MoneyTest {

    private static final Money MAX = Money.ofCents(Money.MAX_CENTS);

    @Test
    void ofCentsAcceptsTheWholeDecimalRange() {
        assertEquals(0L, Money.ofCents(0).cents());
        assertEquals(Money.MAX_CENTS, MAX.cents());
        assertTrue(Money.zero().isZero());
        assertFalse(Money.ofCents(1).isZero());
    }

    @Test
    void ofCentsRejectsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> Money.ofCents(-1));
        assertThrows(IllegalArgumentException.class, () -> Money.ofCents(Money.MAX_CENTS + 1));
        assertThrows(IllegalArgumentException.class, () -> Money.ofCents(Long.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> Money.ofCents(Long.MAX_VALUE));
    }

    @Test
    void plus() {
        assertEquals(Money.ofCents(5000), Money.ofCents(3500).plus(Money.ofCents(1500)));
        assertEquals(MAX, MAX.plus(Money.zero()));
        assertEquals(MAX, Money.ofCents(Money.MAX_CENTS - 1).plus(Money.ofCents(1)));
        assertThrows(ArithmeticException.class, () -> MAX.plus(Money.ofCents(1)));
        assertThrows(ArithmeticException.class, () -> MAX.plus(MAX));
    }

    @Test
    void minusIsExactAndNeverNegative() {
        assertEquals(Money.ofCents(2000), Money.ofCents(3500).minus(Money.ofCents(1500)));
        assertEquals(Money.zero(), Money.ofCents(3500).minus(Money.ofCents(3500)));
        assertEquals(Money.zero(), MAX.minus(MAX));
        assertThrows(ArithmeticException.class, () -> Money.ofCents(1).minus(Money.ofCents(2)));
    }

    @Test
    void times() {
        assertEquals(Money.ofCents(10500), Money.ofCents(3500).times(3));
        assertEquals(Money.zero(), Money.ofCents(3500).times(0));
        assertEquals(Money.zero(), MAX.times(0));
        assertEquals(MAX, MAX.times(1));
        assertEquals(Money.zero(), Money.zero().times(Integer.MAX_VALUE));
        assertEquals(Money.ofCents(Money.MAX_CENTS - 1), Money.ofCents(Money.MAX_CENTS / 2).times(2));
    }

    @Test
    void timesRejectsNegativeQuantityAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> Money.ofCents(100).times(-1));
        assertThrows(ArithmeticException.class, () -> MAX.times(2));
        assertThrows(ArithmeticException.class, () -> Money.ofCents(Money.MAX_CENTS / 2 + 1).times(2));
        // Would overflow a long if multiplied naively (1e10 * 2^31 > 9.2e18).
        assertThrows(ArithmeticException.class, () -> MAX.times(Integer.MAX_VALUE));
    }

    @Test
    void comparison() {
        Money a = Money.ofCents(100);
        Money b = Money.ofCents(200);
        assertEquals(-1, a.compareTo(b));
        assertEquals(1, b.compareTo(a));
        assertEquals(0, a.compareTo(Money.ofCents(100)));
        assertTrue(b.isGreaterThan(a));
        assertFalse(a.isGreaterThan(b));
        assertFalse(a.isGreaterThan(Money.ofCents(100)));
    }

    @Test
    void plainStringAlwaysHasTwoDecimals() {
        assertEquals("35.00", Money.ofCents(3500).toPlainString());
        assertEquals("0.00", Money.zero().toPlainString());
        assertEquals("0.05", Money.ofCents(5).toPlainString());
        assertEquals("0.50", Money.ofCents(50).toPlainString());
        assertEquals("12.34", Money.ofCents(1234).toPlainString());
        assertEquals("100.09", Money.ofCents(10009).toPlainString());
        assertEquals("99999999.99", MAX.toPlainString());
        assertEquals("35.00", Money.ofCents(3500).toString());
    }

    @Test
    void valueEquality() {
        assertEquals(Money.ofCents(3500), Money.ofCents(3500));
        assertEquals(Money.ofCents(3500).hashCode(), Money.ofCents(3500).hashCode());
        assertNotEquals(Money.ofCents(3500), Money.ofCents(3501));
        assertNotEquals(Money.ofCents(3500), "35.00");
    }
}
