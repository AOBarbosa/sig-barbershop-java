package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PercentageTest {

    @Test
    void ofHundredthsAcceptsTheWholeDecimalRange() {
        assertEquals(0L, Percentage.ofHundredths(0).hundredths());
        assertEquals(4000L, Percentage.ofHundredths(4000).hundredths());
        assertEquals(Percentage.MAX_HUNDREDTHS, Percentage.ofHundredths(Percentage.MAX_HUNDREDTHS).hundredths());
    }

    @Test
    void ofHundredthsRejectsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> Percentage.ofHundredths(-1));
        assertThrows(IllegalArgumentException.class, () -> Percentage.ofHundredths(Percentage.MAX_HUNDREDTHS + 1));
    }

    @Test
    void pythonFloatString() {
        // Seed commissions (40, 45, 35) and the examples of MIGRATION_PLAN §6.
        assertEquals("40.0", Percentage.ofHundredths(4000).toPythonFloatString());
        assertEquals("45.0", Percentage.ofHundredths(4500).toPythonFloatString());
        assertEquals("12.5", Percentage.ofHundredths(1250).toPythonFloatString());
        assertEquals("33.33", Percentage.ofHundredths(3333).toPythonFloatString());
        assertEquals("0.0", Percentage.ofHundredths(0).toPythonFloatString());
        assertEquals("0.05", Percentage.ofHundredths(5).toPythonFloatString());
        assertEquals("0.5", Percentage.ofHundredths(50).toPythonFloatString());
        assertEquals("100.0", Percentage.ofHundredths(10000).toPythonFloatString());
        assertEquals("10.01", Percentage.ofHundredths(1001).toPythonFloatString());
        assertEquals("999.99", Percentage.ofHundredths(Percentage.MAX_HUNDREDTHS).toPythonFloatString());
        assertEquals("12.5", Percentage.ofHundredths(1250).toString());
    }

    @Test
    void valueEquality() {
        assertEquals(Percentage.ofHundredths(4000), Percentage.ofHundredths(4000));
        assertEquals(Percentage.ofHundredths(4000).hashCode(), Percentage.ofHundredths(4000).hashCode());
        assertNotEquals(Percentage.ofHundredths(4000), Percentage.ofHundredths(4001));
        assertNotEquals(Percentage.ofHundredths(4000), Money.ofCents(4000));
    }
}
