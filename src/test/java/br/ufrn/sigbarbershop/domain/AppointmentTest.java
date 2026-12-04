package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class AppointmentTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 6, 10, 9, 0);

    private static Appointment appointment() {
        return new Appointment(1, 2, START);
    }

    // ---- AppointmentItem ----

    @Test
    void itemKeepsChargedPriceAndDuration() {
        AppointmentItem item = new AppointmentItem(3, Money.ofCents(3500), 45);
        assertEquals(3, item.serviceId());
        assertEquals(3500L, item.chargedCents());
        assertEquals(Money.ofCents(3500), item.charged());
        assertEquals(45, item.durationMinutes());
    }

    @Test
    void itemValidation() {
        assertThrows(IllegalArgumentException.class, () -> new AppointmentItem(0, Money.zero(), 30));
        assertThrows(IllegalArgumentException.class, () -> new AppointmentItem(1, Money.zero(), 0));
        assertThrows(IllegalArgumentException.class,
                () -> new AppointmentItem(1, Money.zero(), AppointmentItem.MAX_DURATION_MINUTES + 1));
        assertEquals(Money.zero(), new AppointmentItem(1, Money.zero(), 30).charged(), "free service");
    }

    // ---- creation ----

    @Test
    void newAppointmentIsScheduledAndEmpty() {
        Appointment a = appointment();
        assertEquals(AppointmentStatus.AGENDADO, a.status());
        assertEquals(0, a.itemCount());
        assertEquals(Money.zero(), a.total(), "valor_total = 0 at creation");
        assertEquals(1, a.clientId());
        assertEquals(2, a.barberId());
        assertEquals(START, a.start());
        assertTrue(a.items().isEmpty());
    }

    @Test
    void creationValidation() {
        assertThrows(IllegalArgumentException.class, () -> new Appointment(0, 2, START));
        assertThrows(IllegalArgumentException.class, () -> new Appointment(1, 0, START));
    }

    // ---- total and duplicates ----

    @Test
    void totalIsSumOfChargedPrices() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(3500), 30);
        a.addItem(2, Money.ofCents(1500), 20);
        a.addItem(3, Money.zero(), 10);
        assertEquals(3, a.itemCount());
        assertEquals(5000L, a.totalCents());
        assertEquals(Money.ofCents(5000), a.total());
        assertTrue(a.hasService(2));
        assertFalse(a.hasService(9));
    }

    @Test
    void duplicateServiceIsConflict() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(3500), 30);
        ConflictException e = assertThrows(ConflictException.class, () -> a.addItem(1, Money.ofCents(100), 10));
        assertEquals(DomainMessages.SERVICE_ALREADY_LINKED, e.detail());
        assertEquals(1, a.itemCount());
        assertEquals(3500L, a.totalCents());
    }

    @Test
    void totalOverflowLeavesAppointmentUnchanged() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(Money.MAX_CENTS), 30);
        assertThrows(ArithmeticException.class, () -> a.addItem(2, Money.ofCents(1), 30));
        assertEquals(1, a.itemCount());
        assertEquals(Money.ofCents(Money.MAX_CENTS), a.total());
    }

    @Test
    void growsBeyondInitialCapacity() {
        Appointment a = appointment();
        for (int id = 1; id <= Appointment.MAX_ITEMS; id++) {
            a.addItem(id, Money.ofCents(10), 5);
        }
        assertEquals(Appointment.MAX_ITEMS, a.itemCount());
        assertEquals(1000L, a.totalCents());
        assertThrows(IllegalStateException.class, () -> a.addItem(1000, Money.ofCents(10), 5));
    }

    // ---- removal ----

    @Test
    void removeItemUpdatesTotal() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(3500), 30);
        a.addItem(2, Money.ofCents(1500), 20);
        a.addItem(3, Money.ofCents(500), 10);
        a.removeItem(1);
        assertEquals(2, a.itemCount());
        assertFalse(a.hasService(1));
        assertEquals(2000L, a.totalCents());
        a.addItem(1, Money.ofCents(100), 10);
        assertEquals(2100L, a.totalCents());
    }

    @Test
    void removeMissingServiceIsNotFound() {
        Appointment a = appointment();
        NotFoundException e = assertThrows(NotFoundException.class, () -> a.removeItem(7));
        assertEquals(DomainMessages.SERVICE_NOT_LINKED, e.detail());
    }

    // ---- closed states (P7a) ----

    @Test
    void itemsEditableWhileScheduledAndInProgress() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(100), 30);
        a.changeStatus(AppointmentStatus.EM_EXECUCAO);
        a.addItem(2, Money.ofCents(200), 30);
        a.removeItem(1);
        assertEquals(1, a.itemCount());
    }

    @Test
    void closedAppointmentRejectsItemChanges() {
        for (AppointmentStatus closed : new AppointmentStatus[] {AppointmentStatus.CONCLUIDO, AppointmentStatus.CANCELADO}) {
            Appointment a = appointment();
            a.addItem(1, Money.ofCents(100), 30);
            if (closed == AppointmentStatus.CONCLUIDO) {
                a.changeStatus(AppointmentStatus.EM_EXECUCAO);
            }
            a.changeStatus(closed);
            ConflictException add = assertThrows(ConflictException.class, () -> a.addItem(2, Money.ofCents(1), 30));
            ConflictException remove = assertThrows(ConflictException.class, () -> a.removeItem(1));
            assertEquals(DomainMessages.APPOINTMENT_NOT_OPEN, add.detail());
            assertEquals(DomainMessages.APPOINTMENT_NOT_OPEN, remove.detail());
            assertEquals(1, a.itemCount());
            assertEquals(100L, a.totalCents());
        }
    }

    // ---- effective interval (P3, D4) ----

    @Test
    void effectiveIntervalWithoutServicesUsesMinimum() {
        Appointment a = appointment();
        assertEquals(0, a.totalDurationMinutes());
        assertEquals(Appointment.MIN_DURATION_MINUTES, a.effectiveMinutes());
        assertEquals(new DateTimeInterval(START, START.plusMinutes(30)), a.effectiveInterval());
    }

    @Test
    void effectiveIntervalShortServicesUseMinimum() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(100), 10);
        a.addItem(2, Money.ofCents(100), 15);
        assertEquals(25, a.totalDurationMinutes());
        assertEquals(30, a.effectiveMinutes());
    }

    @Test
    void effectiveIntervalLongServicesUseSumOfDurations() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(100), 30);
        a.addItem(2, Money.ofCents(100), 45);
        assertEquals(75, a.totalDurationMinutes());
        assertEquals(75, a.effectiveMinutes());
        assertEquals(new DateTimeInterval(START, START.plusMinutes(75)), a.effectiveInterval());
        assertTrue(a.effectiveInterval().overlaps(new DateTimeInterval(START.plusMinutes(60), START.plusMinutes(90))));
        assertFalse(a.effectiveInterval().overlaps(new DateTimeInterval(START.plusMinutes(75), START.plusMinutes(105))));
    }

    @Test
    void effectiveIntervalFollowsRemovedServices() {
        Appointment a = appointment();
        a.addItem(1, Money.ofCents(100), 60);
        a.addItem(2, Money.ofCents(100), 60);
        a.removeItem(2);
        assertEquals(60, a.effectiveMinutes());
    }

    // ---- status ----

    @Test
    void changeStatusReportsPointsCreditOnlyOnCompletion() {
        Appointment a = appointment();
        assertFalse(a.changeStatus(AppointmentStatus.EM_EXECUCAO));
        assertEquals(AppointmentStatus.EM_EXECUCAO, a.status());
        assertTrue(a.changeStatus(AppointmentStatus.CONCLUIDO));
        assertEquals(AppointmentStatus.CONCLUIDO, a.status());
    }

    @Test
    void cancellationDoesNotCreditPoints() {
        Appointment a = appointment();
        assertFalse(a.changeStatus(AppointmentStatus.CANCELADO));
    }

    @Test
    void invalidTransitionIsConflictAndKeepsStatus() {
        Appointment a = appointment();
        ConflictException skip = assertThrows(ConflictException.class,
                () -> a.changeStatus(AppointmentStatus.CONCLUIDO));
        assertEquals(DomainMessages.INVALID_STATUS_TRANSITION, skip.detail());
        assertThrows(ConflictException.class, () -> a.changeStatus(AppointmentStatus.AGENDADO));
        assertEquals(AppointmentStatus.AGENDADO, a.status());
        a.changeStatus(AppointmentStatus.CANCELADO);
        assertThrows(ConflictException.class, () -> a.changeStatus(AppointmentStatus.EM_EXECUCAO));
    }
}
