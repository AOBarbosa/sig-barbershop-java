package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriceHistoryTest {

    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate JUN_10 = LocalDate.of(2026, 6, 10);

    private static ServicePriceEntry service(LocalDate day, long cents) {
        return ServicePriceEntry.opening(day, Money.ofCents(cents), 30, 10);
    }

    private static int currentCount(PriceHistory<?> history) {
        int n = 0;
        for (PriceEntry e : history.entries()) {
            if (e.isCurrent()) {
                n++;
            }
        }
        return n;
    }

    // ---- entries ----

    @Test
    void openingEntryIsCurrent() {
        ServicePriceEntry e = service(JAN_1, 3500);
        assertTrue(e.isCurrent());
        assertTrue(e.active());
        assertNull(e.endDate());
        assertEquals(JAN_1, e.startDate());
        assertEquals(Money.ofCents(3500), e.price());
        assertEquals(30, e.durationMinutes());
        assertEquals(10, e.points());
    }

    @Test
    void entryWithEndDateOrInactiveIsNotCurrent() {
        assertFalse(new ServicePriceEntry(JAN_1, JUN_10, false, Money.ofCents(1), 30, 0).isCurrent());
        assertFalse(new ServicePriceEntry(JAN_1, null, false, Money.ofCents(1), 30, 0).isCurrent());
        assertFalse(new ServicePriceEntry(JAN_1, JUN_10, true, Money.ofCents(1), 30, 0).isCurrent());
    }

    @Test
    void entryValidation() {
        assertThrows(IllegalArgumentException.class,
                () -> new ServicePriceEntry(JUN_10, JAN_1, false, Money.ofCents(1), 30, 0));
        assertThrows(IllegalArgumentException.class, () -> ServicePriceEntry.opening(JAN_1, Money.zero(), 0, 0));
        assertThrows(IllegalArgumentException.class, () -> ServicePriceEntry.opening(JAN_1, Money.zero(), 30, -1));
        assertThrows(IllegalArgumentException.class,
                () -> new ProductPriceEntry(JUN_10, JAN_1, false, Money.zero(), Money.zero(), 0));
        assertThrows(IllegalArgumentException.class,
                () -> ProductPriceEntry.opening(JAN_1, Money.zero(), Money.zero(), -1));
        // Same-day close is valid (endDate == startDate).
        assertEquals(JAN_1, new ServicePriceEntry(JAN_1, JAN_1, false, Money.zero(), 30, 0).endDate());
    }

    @Test
    void productEntryValues() {
        ProductPriceEntry e = ProductPriceEntry.opening(JAN_1, Money.ofCents(4500), Money.ofCents(2000), 5);
        assertTrue(e.isCurrent());
        assertEquals(Money.ofCents(4500), e.salePrice());
        assertEquals(Money.ofCents(2000), e.costPrice());
        assertEquals(5, e.points());
    }

    // ---- history ----

    @Test
    void itemWithoutCurrentPriceHasNullCurrent() {
        assertNull(new PriceHistory<ServicePriceEntry>().current());
        PriceHistory<ServicePriceEntry> closedOnly = PriceHistory.of(List.of(
                new ServicePriceEntry(JAN_1, JUN_10, false, Money.ofCents(3000), 30, 0)));
        assertNull(closedOnly.current());
        assertEquals(1, closedOnly.size());
    }

    @Test
    void firstPriceOnEmptyHistory() {
        PriceHistory<ServicePriceEntry> h = new PriceHistory<>();
        ServicePriceEntry first = service(JAN_1, 3500);
        h.changePrice(first);
        assertSame(first, h.current());
        assertEquals(1, h.size());
    }

    @Test
    void changePriceClosesCurrentAndOpensNew() {
        ServicePriceEntry first = service(JAN_1, 3500);
        PriceHistory<ServicePriceEntry> h = PriceHistory.of(List.of(first));
        ServicePriceEntry second = service(JUN_10, 4000);

        h.changePrice(second);

        assertSame(second, h.current());
        assertEquals(JUN_10, first.endDate());
        assertFalse(first.active());
        assertEquals(List.of(first, second), h.entries());
        assertEquals(1, currentCount(h));
    }

    @Test
    void twoChangesOnTheSameDay() {
        // Finding N10: allowed; both new entries share the start date, at most one stays current.
        PriceHistory<ServicePriceEntry> h = PriceHistory.of(List.of(service(JAN_1, 3500)));
        ServicePriceEntry morning = service(JUN_10, 4000);
        ServicePriceEntry afternoon = service(JUN_10, 4200);

        h.changePrice(morning);
        h.changePrice(afternoon);

        assertSame(afternoon, h.current());
        assertEquals(JUN_10, morning.startDate());
        assertEquals(JUN_10, morning.endDate());
        assertFalse(morning.active());
        assertEquals(3, h.size());
        assertEquals(1, currentCount(h));
    }

    @Test
    void manyChangesGrowTheHistory() {
        PriceHistory<ServicePriceEntry> h = new PriceHistory<>();
        for (int i = 0; i < 20; i++) {
            h.changePrice(service(JAN_1.plusDays(i), 1000 + i));
        }
        assertEquals(20, h.size());
        assertEquals(1, currentCount(h));
        assertEquals(Money.ofCents(1019), h.current().price());
        assertEquals(JAN_1, h.entries().get(0).startDate());
    }

    @Test
    void changePriceRejectsInvalidNextEntry() {
        PriceHistory<ServicePriceEntry> h = PriceHistory.of(List.of(service(JAN_1, 3500)));
        ServicePriceEntry closed = new ServicePriceEntry(JUN_10, JUN_10, false, Money.zero(), 30, 0);
        assertThrows(IllegalArgumentException.class, () -> h.changePrice(closed));
        assertThrows(IllegalArgumentException.class, () -> h.changePrice(h.current()),
                "entry already in the history");
        assertEquals(1, h.size(), "failed changes leave the history untouched");
        assertTrue(h.current().isCurrent());
    }

    @Test
    void changePriceRejectsEntryStartingBeforeCurrent() {
        PriceHistory<ServicePriceEntry> h = PriceHistory.of(List.of(service(JUN_10, 3500)));
        assertThrows(IllegalArgumentException.class, () -> h.changePrice(service(JAN_1, 4000)));
        assertNull(h.current().endDate());
        assertEquals(1, h.size());
    }

    @Test
    void loadingRejectsTwoCurrentEntries() {
        List<ServicePriceEntry> broken = List.of(service(JAN_1, 3500), service(JUN_10, 4000));
        assertThrows(IllegalArgumentException.class, () -> PriceHistory.of(broken));
    }

    @Test
    void loadingKeepsOrder() {
        ProductPriceEntry old = new ProductPriceEntry(JAN_1, JUN_10, false, Money.ofCents(1), Money.zero(), 0);
        ProductPriceEntry now = ProductPriceEntry.opening(JUN_10, Money.ofCents(2), Money.zero(), 0);
        PriceHistory<ProductPriceEntry> h = PriceHistory.of(List.of(old, now));
        assertEquals(List.of(old, now), h.entries());
        assertSame(now, h.current());
    }

    @Test
    void entriesIsAnUnmodifiableSnapshot() {
        PriceHistory<ServicePriceEntry> h = PriceHistory.of(List.of(service(JAN_1, 3500)));
        List<ServicePriceEntry> snapshot = h.entries();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(service(JAN_1, 1)));
        h.changePrice(service(JUN_10, 4000));
        assertEquals(1, snapshot.size());
        assertEquals(2, h.size());
    }
}
