package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SaleTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 10, 9, 0);

    private static Sale sale(long discountCents) {
        return new Sale(1, 5, NOW, PaymentMethod.PIX, Money.ofCents(discountCents));
    }

    // ---- SaleItem ----

    @Test
    void itemSubtotalIsQuantityTimesUnitPrice() {
        SaleItem item = new SaleItem(3, 4, Money.ofCents(2500));
        assertEquals(3, item.productId());
        assertEquals(4, item.quantity());
        assertEquals(Money.ofCents(2500), item.unitPrice());
        assertEquals(Money.ofCents(10000), item.subtotal());
        assertEquals(10000L, item.subtotalCents());
    }

    @Test
    void itemValidation() {
        assertThrows(IllegalArgumentException.class, () -> new SaleItem(0, 1, Money.ofCents(1)));
        assertThrows(IllegalArgumentException.class, () -> new SaleItem(1, 0, Money.ofCents(1)));
        assertThrows(IllegalArgumentException.class, () -> new SaleItem(1, -1, Money.ofCents(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new SaleItem(1, SaleItem.MAX_QUANTITY + 1, Money.ofCents(1)));
        assertThrows(ArithmeticException.class, () -> new SaleItem(1, 2, Money.ofCents(Money.MAX_CENTS)));
        assertEquals(Money.ofCents(Money.MAX_CENTS), new SaleItem(1, 1, Money.ofCents(Money.MAX_CENTS)).subtotal());
        assertEquals(Money.zero(), new SaleItem(1, 3, Money.zero()).subtotal(), "free product");
    }

    // ---- creation ----

    @Test
    void newSaleIsOpenAndEmpty() {
        Sale s = new Sale(1, 5, NOW, PaymentMethod.DINHEIRO, Money.ofCents(500));
        assertEquals(SaleStatus.ABERTA, s.status());
        assertEquals(0, s.itemCount());
        assertEquals(Money.zero(), s.total(), "valor_total = 0 at creation (discount larger than nothing)");
        assertEquals(1, s.clientId());
        assertEquals(5, s.cashierId());
        assertEquals(NOW, s.dateTime());
        assertEquals(PaymentMethod.DINHEIRO, s.paymentMethod());
        assertEquals(Money.ofCents(500), s.discount());
        assertTrue(s.items().isEmpty());
    }

    @Test
    void creationRejectsInvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> new Sale(0, 5, NOW, PaymentMethod.PIX, Money.zero()));
        assertThrows(IllegalArgumentException.class, () -> new Sale(1, 0, NOW, PaymentMethod.PIX, Money.zero()));
    }

    // ---- total (D5/N5) ----

    @Test
    void totalWithoutDiscount() {
        Sale s = sale(0);
        s.addItem(1, 2, Money.ofCents(3500));
        s.addItem(2, 1, Money.ofCents(1250));
        assertEquals(8250L, s.grossCents());
        assertEquals(Money.ofCents(8250), s.total());
    }

    @Test
    void totalSubtractsTheDiscount() {
        Sale s = sale(1000);
        s.addItem(1, 2, Money.ofCents(3500));
        assertEquals(Money.ofCents(6000), s.total());
    }

    @Test
    void discountLargerThanGrossGivesZero() {
        Sale s = sale(10000);
        s.addItem(1, 1, Money.ofCents(3500));
        assertEquals(Money.zero(), s.total());
        Sale exact = sale(3500);
        exact.addItem(1, 1, Money.ofCents(3500));
        assertEquals(Money.zero(), exact.total());
    }

    // ---- items ----

    @Test
    void sameProductTwiceIsAConflict() {
        Sale s = sale(0);
        s.addItem(1, 2, Money.ofCents(3500));
        ConflictException e = assertThrows(ConflictException.class, () -> s.addItem(1, 1, Money.ofCents(3500)));
        assertEquals(DomainMessages.PRODUCT_ALREADY_LINKED, e.detail());
        assertEquals(1, s.itemCount());
    }

    @Test
    void addItemRejectsInvalidQuantityAndOverflow() {
        Sale s = sale(0);
        assertThrows(IllegalArgumentException.class, () -> s.addItem(1, 0, Money.ofCents(100)));
        s.addItem(1, 1, Money.ofCents(Money.MAX_CENTS - 10));
        assertThrows(ArithmeticException.class, () -> s.addItem(2, 1, Money.ofCents(11)),
                "gross would exceed DECIMAL(10,2)");
        assertEquals(1, s.itemCount());
        s.addItem(3, 1, Money.ofCents(10));
        assertEquals(Money.ofCents(Money.MAX_CENTS), s.total());
    }

    @Test
    void removeItem() {
        Sale s = sale(0);
        s.addItem(1, 1, Money.ofCents(100));
        s.addItem(2, 1, Money.ofCents(200));
        s.addItem(3, 1, Money.ofCents(300));
        s.removeItem(1);
        assertFalse(s.hasProduct(1));
        assertTrue(s.hasProduct(2));
        assertTrue(s.hasProduct(3));
        assertEquals(2, s.itemCount());
        assertEquals(Money.ofCents(500), s.total());
        NotFoundException e = assertThrows(NotFoundException.class, () -> s.removeItem(1));
        assertEquals(DomainMessages.PRODUCT_NOT_LINKED, e.detail());
        s.addItem(1, 2, Money.ofCents(100));
        assertEquals(Money.ofCents(700), s.total(), "removed product can be added again");
    }

    @Test
    void manyItemsGrowTheStorage() {
        Sale s = sale(0);
        for (int p = 1; p <= 50; p++) {
            s.addItem(p, 1, Money.ofCents(100));
        }
        assertEquals(50, s.itemCount());
        assertEquals(Money.ofCents(5000), s.total());
        Set<Integer> ids = new HashSet<>();
        for (SaleItem item : s.items()) {
            ids.add(item.productId());
        }
        assertEquals(50, ids.size());
        assertThrows(UnsupportedOperationException.class, () -> s.items().clear());
    }

    // ---- items only while ABERTA (D5/N6) ----

    @Test
    void closedSaleRejectsItemChanges() {
        for (SaleStatus closed : new SaleStatus[] {SaleStatus.PAGA, SaleStatus.CANCELADA, SaleStatus.ESTORNADA}) {
            Sale s = sale(0);
            s.addItem(1, 1, Money.ofCents(100));
            if (closed == SaleStatus.ESTORNADA) {
                s.changeStatus(SaleStatus.PAGA);
            }
            s.changeStatus(closed);

            ConflictException add = assertThrows(ConflictException.class, () -> s.addItem(2, 1, Money.ofCents(100)));
            assertEquals(DomainMessages.SALE_NOT_OPEN, add.detail());
            ConflictException remove = assertThrows(ConflictException.class, () -> s.removeItem(1));
            assertEquals(DomainMessages.SALE_NOT_OPEN, remove.detail());
            assertEquals(Money.ofCents(100), s.total(), closed + ": total unchanged");
        }
    }

    // ---- status (P2) ----

    @Test
    void validTransitions() {
        Sale paid = sale(0);
        paid.changeStatus(SaleStatus.PAGA);
        assertSame(SaleStatus.PAGA, paid.status());
        paid.changeStatus(SaleStatus.ESTORNADA);
        assertSame(SaleStatus.ESTORNADA, paid.status());

        Sale cancelled = sale(0);
        cancelled.changeStatus(SaleStatus.CANCELADA);
        assertSame(SaleStatus.CANCELADA, cancelled.status());
    }

    @Test
    void paidCannotGoBackToOpen() {
        // Acceptance criterion of #13: PAGA -> ABERTA -> PAGA is impossible.
        Sale s = sale(0);
        s.changeStatus(SaleStatus.PAGA);
        ConflictException e = assertThrows(ConflictException.class, () -> s.changeStatus(SaleStatus.ABERTA));
        assertEquals(DomainMessages.INVALID_STATUS_TRANSITION, e.detail());
        assertSame(SaleStatus.PAGA, s.status());
    }

    @Test
    void invalidTransitionsAreConflicts() {
        Sale s = sale(0);
        assertThrows(ConflictException.class, () -> s.changeStatus(SaleStatus.ABERTA), "same state");
        assertThrows(ConflictException.class, () -> s.changeStatus(SaleStatus.ESTORNADA), "refund before paid");
        s.changeStatus(SaleStatus.CANCELADA);
        for (SaleStatus next : SaleStatus.values()) {
            assertThrows(ConflictException.class, () -> s.changeStatus(next), "CANCELADA is terminal");
        }
    }
}
