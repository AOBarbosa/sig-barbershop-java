package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class EntitiesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 10, 9, 0);

    // ---- registry entities ----

    @Test
    void person() {
        Person p = new Person("Ana", "123.456.789-00", "ana@email.com", LocalDate.of(1990, 3, 15), false);
        assertEquals(0, p.id(), "not saved yet");
        assertEquals("Ana", p.name());
        assertEquals("123.456.789-00", p.cpf());
        assertEquals("ana@email.com", p.email());
        assertEquals(LocalDate.of(1990, 3, 15), p.birthDate());
        assertFalse(p.admin());

        Person minimal = new Person("Bruno", null, null, null, true);
        assertNull(minimal.cpf());
        assertNull(minimal.email());
        assertNull(minimal.birthDate());
        assertTrue(minimal.admin());
    }

    @Test
    void phone() {
        Phone phone = new Phone(3, "84999990000");
        assertEquals(3, phone.personId());
        assertEquals("84999990000", phone.number());
        assertThrows(IllegalArgumentException.class, () -> new Phone(0, "1"));
    }

    @Test
    void rolesUseThePersonId() {
        Customer c = new Customer(1, "corte baixo", null);
        assertEquals(1, c.id());
        assertEquals("corte baixo", c.preferences());
        assertNull(c.notes());

        assertEquals(5, new Cashier(5).id());

        Barber b = new Barber(6, "Marcao", Percentage.ofHundredths(4000));
        assertEquals(6, b.id());
        assertEquals("Marcao", b.nickname());
        assertEquals(Percentage.ofHundredths(4000), b.commission());
        assertNull(new Barber(7, null, null).commission());

        assertThrows(IllegalArgumentException.class, () -> new Customer(0, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Cashier(-1));
        assertThrows(IllegalArgumentException.class, () -> new Barber(0, null, null));
    }

    @Test
    void catalog() {
        ServiceOffering s = new ServiceOffering("Corte", true);
        assertEquals("Corte", s.name());
        assertTrue(s.active());
        assertEquals(0, s.id());

        Product p = new Product("Pomada", "Finalizadores", false);
        assertEquals("Pomada", p.name());
        assertEquals("Finalizadores", p.category());
        assertFalse(p.active());
        assertNull(new Product("Cera", null, true).category());
    }

    // ---- assignId: once, positive ----

    @Test
    void idIsAssignedOnceByTheRepository() {
        Person p = new Person("Ana", null, null, null, false);
        p.assignId(7);
        assertEquals(7, p.id());
        assertThrows(IllegalStateException.class, () -> p.assignId(8), "an id never changes");
        assertEquals(7, p.id());

        ServiceOffering s = new ServiceOffering("Corte", true);
        assertThrows(IllegalStateException.class, () -> s.assignId(0), "ids are > 0");
        assertThrows(IllegalStateException.class, () -> s.assignId(-3));
        assertEquals(0, s.id());
    }

    @Test
    void everyPersistedAggregateHasAnAssignableId() {
        Product product = new Product("Pomada", null, true);
        Sale sale = new Sale(1, 5, NOW, PaymentMethod.PIX, Money.zero());
        Appointment appointment = new Appointment(1, 6, NOW);
        LoyaltyRule rule = LoyaltyRule.forProduct(1, 5, 50, true);
        PointsMovement movement = PointsMovement.forSale(1, 2, 3, 10, MovementType.ACUMULA, NOW);
        ServicePriceEntry entry = ServicePriceEntry.opening(LocalDate.of(2026, 1, 1), Money.ofCents(3500), 30, 10);
        Availability availability = new Availability(6, DayOfWeekPt.SEGUNDA, 8 * 3600, 12 * 3600, true);

        product.assignId(1);
        sale.assignId(2);
        appointment.assignId(3);
        rule.assignId(4);
        movement.assignId(5);
        entry.assignId(6);
        availability.assignId(7);

        assertEquals(1, product.id());
        assertEquals(2, sale.id());
        assertEquals(3, appointment.id());
        assertEquals(4, rule.id());
        assertEquals(5, movement.id());
        assertEquals(6, entry.id());
        assertEquals(7, availability.id());
        assertThrows(IllegalStateException.class, () -> sale.assignId(9));
        assertThrows(IllegalStateException.class, () -> entry.assignId(9));
    }
}
