package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class IntervalsTest {

    private static TimeRange tr(int h1, int h2) {
        return new TimeRange(LocalTime.of(h1, 0), LocalTime.of(h2, 0));
    }

    private static DateTimeInterval di(int h1, int h2) {
        return new DateTimeInterval(LocalDateTime.of(2026, 6, 10, h1, 0), LocalDateTime.of(2026, 6, 10, h2, 0));
    }

    @Test
    void timeRangeRejectsEmptyOrInverted() {
        BusinessRuleException e = assertThrows(BusinessRuleException.class, () -> tr(10, 10));
        assertEquals(DomainMessages.END_BEFORE_START, e.detail());
        assertThrows(BusinessRuleException.class, () -> tr(11, 10));
    }

    @Test
    void timeRangeOverlapBorders() {
        assertFalse(tr(8, 10).overlaps(tr(10, 12)), "end == start does not overlap");
        assertFalse(tr(10, 12).overlaps(tr(8, 10)));
        assertTrue(tr(8, 11).overlaps(tr(10, 12)));
        assertTrue(tr(8, 12).overlaps(tr(9, 10)), "contained");
        assertTrue(tr(9, 10).overlaps(tr(8, 12)));
        assertTrue(tr(8, 10).overlaps(tr(8, 10)), "identical");
        assertFalse(tr(8, 9).overlaps(tr(11, 12)), "disjoint");
    }

    @Test
    void timeRangeContains() {
        TimeRange r = tr(8, 10);
        assertTrue(r.contains(LocalTime.of(8, 0)));
        assertTrue(r.contains(LocalTime.of(9, 59)));
        assertFalse(r.contains(LocalTime.of(10, 0)));
        assertFalse(r.contains(LocalTime.of(7, 59)));
        assertTrue(r.contains(tr(8, 10)));
        assertTrue(r.contains(tr(9, 10)));
        assertFalse(r.contains(tr(9, 11)));
        assertFalse(r.contains(tr(7, 9)));
    }

    @Test
    void timeRangeEquality() {
        assertEquals(tr(8, 10), tr(8, 10));
        assertEquals(tr(8, 10).hashCode(), tr(8, 10).hashCode());
        assertFalse(tr(8, 10).equals(tr(8, 11)));
    }

    @Test
    void dateTimeIntervalOverlapBorders() {
        assertFalse(di(8, 10).overlaps(di(10, 12)));
        assertFalse(di(10, 12).overlaps(di(8, 10)));
        assertTrue(di(8, 11).overlaps(di(10, 12)));
        assertTrue(di(8, 12).overlaps(di(9, 10)));
        assertTrue(di(8, 10).overlaps(di(8, 10)));
        LocalDateTime other = LocalDateTime.of(2026, 6, 11, 8, 0);
        assertFalse(di(8, 10).overlaps(new DateTimeInterval(other, other.plusHours(2))));
    }

    @Test
    void dateTimeIntervalByDuration() {
        LocalDateTime s = LocalDateTime.of(2026, 6, 10, 23, 30);
        DateTimeInterval i = DateTimeInterval.ofMinutes(s, 45);
        assertEquals(LocalDateTime.of(2026, 6, 11, 0, 15), i.end());
        assertTrue(i.contains(s));
        assertFalse(i.contains(i.end()));
        assertThrows(IllegalArgumentException.class, () -> DateTimeInterval.ofMinutes(s, 0));
        assertThrows(IllegalArgumentException.class, () -> DateTimeInterval.ofMinutes(s, -5));
        assertThrows(IllegalArgumentException.class, () -> new DateTimeInterval(s, s));
        assertEquals(di(8, 9), di(8, 9));
    }

    @Test
    void dayOfWeekMapsBothWays() {
        for (DayOfWeek d : DayOfWeek.values()) {
            assertEquals(d, DayOfWeekPt.from(d).toJava());
        }
        assertEquals(DayOfWeekPt.SEGUNDA, DayOfWeekPt.from(DayOfWeek.MONDAY));
        assertEquals(DayOfWeekPt.TERCA, DayOfWeekPt.from(DayOfWeek.TUESDAY));
        assertEquals(DayOfWeekPt.SABADO, DayOfWeekPt.from(DayOfWeek.SATURDAY));
        assertEquals(DayOfWeekPt.DOMINGO, DayOfWeekPt.from(DayOfWeek.SUNDAY));
        assertEquals(7, DayOfWeekPt.values().length);
        assertEquals(DayOfWeekPt.QUARTA, DayOfWeekPt.valueOf("QUARTA"));
    }
}
