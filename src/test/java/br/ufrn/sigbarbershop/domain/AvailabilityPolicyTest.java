package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvailabilityPolicyTest {

    /** 2026-06-10 is a Wednesday (QUARTA). */
    private static LocalDateTime wed(int hour, int minute) {
        return LocalDateTime.of(2026, 6, 10, hour, minute);
    }

    private static Availability av(int barber, DayOfWeekPt day, int h1, int h2, boolean active) {
        return Availability.of(barber, day, LocalTime.of(h1, 0), LocalTime.of(h2, 0), active);
    }

    private static Appointment appt(LocalDateTime start, int... durations) {
        Appointment a = new Appointment(1, 6, start);
        for (int i = 0; i < durations.length; i++) {
            a.addItem(i + 1, Money.ofCents(1_000), durations[i]);
        }
        return a;
    }

    private static Appointment[] arr(Appointment... a) {
        return a;
    }

    // --- Availability -------------------------------------------------------------------------

    @Test
    void availabilityKeepsTimes() {
        Availability a = Availability.of(6, DayOfWeekPt.QUARTA, LocalTime.of(8, 30), LocalTime.of(12, 0), true);
        assertEquals(6, a.barberId());
        assertEquals(DayOfWeekPt.QUARTA, a.day());
        assertEquals(LocalTime.of(8, 30), a.start());
        assertEquals(LocalTime.of(12, 0), a.end());
        assertEquals(8 * 3600 + 30 * 60, a.startSecond());
        assertTrue(a.active());
    }

    @Test
    void availabilityRejectsEmptyOrInvertedRange() {
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> av(6, DayOfWeekPt.QUARTA, 10, 10, true));
        assertEquals(DomainMessages.END_BEFORE_START, e.detail());
        assertThrows(BusinessRuleException.class, () -> av(6, DayOfWeekPt.QUARTA, 11, 10, true));
    }

    @Test
    void availabilityRejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> av(0, DayOfWeekPt.QUARTA, 8, 10, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Availability(6, DayOfWeekPt.QUARTA, -1, 100, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Availability(6, DayOfWeekPt.QUARTA, 0, Availability.SECONDS_PER_DAY, true));
    }

    // --- covers -------------------------------------------------------------------------------

    @Test
    void coversStartInclusiveEndExclusive() {
        Availability[] avs = {av(6, DayOfWeekPt.QUARTA, 8, 12, true)};
        assertEquals(DayOfWeekPt.QUARTA, DayOfWeekPt.from(wed(8, 0).getDayOfWeek()));
        assertTrue(AvailabilityPolicy.covers(avs, wed(8, 0)), "hora_inicio is inside");
        assertTrue(AvailabilityPolicy.covers(avs, wed(11, 30)));
        assertTrue(AvailabilityPolicy.covers(avs, LocalDateTime.of(2026, 6, 10, 11, 59, 59)));
        assertFalse(AvailabilityPolicy.covers(avs, wed(12, 0)), "hora_fim is outside");
        assertFalse(AvailabilityPolicy.covers(avs, wed(7, 59)));
    }

    @Test
    void coversOnlyCountsActiveAvailabilitiesOfThatWeekday() {
        Availability[] inactive = {av(6, DayOfWeekPt.QUARTA, 8, 12, false)};
        assertFalse(AvailabilityPolicy.covers(inactive, wed(9, 0)), "inactive does not cover");

        Availability[] otherDay = {av(6, DayOfWeekPt.QUINTA, 8, 12, true)};
        assertFalse(AvailabilityPolicy.covers(otherDay, wed(9, 0)));
        assertTrue(AvailabilityPolicy.covers(otherDay, wed(9, 0).plusDays(1)));

        assertFalse(AvailabilityPolicy.covers(new Availability[0], wed(9, 0)), "no availability");
    }

    @Test
    void coversWithSeveralRangesOnTheSameDay() {
        Availability[] avs = {
            av(6, DayOfWeekPt.QUARTA, 8, 12, true),
            av(6, DayOfWeekPt.QUARTA, 14, 18, true),
        };
        assertTrue(AvailabilityPolicy.covers(avs, wed(10, 0)));
        assertFalse(AvailabilityPolicy.covers(avs, wed(13, 0)), "lunch gap");
        assertTrue(AvailabilityPolicy.covers(avs, wed(14, 0)));
    }

    @Test
    void coversChecksOnlyTheStart() {
        // D4 sub-decision 2 is open: 11:30 + 60 min ends after 12:00 and is still accepted.
        Availability[] avs = {av(6, DayOfWeekPt.QUARTA, 8, 12, true)};
        Appointment a = appt(wed(11, 30), 60);
        assertTrue(AvailabilityPolicy.covers(avs, a.start()));
    }

    // --- overlap between availabilities -------------------------------------------------------

    @Test
    void availabilityOverlapBorders() {
        Availability morning = av(6, DayOfWeekPt.QUARTA, 8, 12, true);
        Availability[] others = {morning};
        assertFalse(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 12, 14, true), others),
                "touching borders do not overlap");
        assertFalse(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 6, 8, true), others));
        assertTrue(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 11, 13, true), others));
        assertTrue(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 9, 10, true), others), "contained");
        assertTrue(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 7, 13, true), others), "contains");
        assertTrue(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 8, 12, true), others), "identical");
    }

    @Test
    void availabilityOverlapIncludesInactiveButNotOtherDaysOrBarbers() {
        Availability[] inactive = {av(6, DayOfWeekPt.QUARTA, 8, 12, false)};
        assertTrue(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 9, 10, true), inactive),
                "inactive availabilities still block (N11, parity)");

        Availability[] others = {av(6, DayOfWeekPt.QUARTA, 8, 12, true)};
        assertFalse(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUINTA, 8, 12, true), others));
        assertFalse(AvailabilityPolicy.overlapsAny(av(7, DayOfWeekPt.QUARTA, 8, 12, true), others));
        assertFalse(AvailabilityPolicy.overlapsAny(av(6, DayOfWeekPt.QUARTA, 8, 12, true), new Availability[0]));
    }

    // --- conflicts between appointments (P3) --------------------------------------------------

    @Test
    void sameStartConflictsAsInTheOriginal() {
        assertTrue(AvailabilityPolicy.conflicts(appt(wed(10, 0)), arr(appt(wed(10, 0)))));
    }

    @Test
    void longAppointmentBlocksTheNextSlot() {
        Appointment[] existing = arr(appt(wed(10, 0), 60));
        assertTrue(AvailabilityPolicy.conflicts(appt(wed(10, 30)), existing), "60 min at 10:00 blocks 10:30");
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(11, 0)), existing), "11:00 is free");
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(9, 30)), existing), "9:30 + 30 min ends at 10:00");
    }

    @Test
    void longCandidateRunsIntoAnExistingAppointment() {
        Appointment[] existing = arr(appt(wed(10, 30)));
        assertTrue(AvailabilityPolicy.conflicts(appt(wed(10, 0), 45), existing));
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(10, 0), 30), existing));
        assertTrue(AvailabilityPolicy.conflicts(DateTimeInterval.ofMinutes(wed(9, 0), 120), existing),
                "interval version: adding a service that extends the appointment");
    }

    @Test
    void minimumDurationIsThirtyMinutes() {
        Appointment[] existing = arr(appt(wed(10, 0), 15));
        assertTrue(AvailabilityPolicy.conflicts(appt(wed(10, 15)), existing), "15 min counts as 30");
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(10, 30)), existing));
    }

    @Test
    void cancelledAppointmentsDoNotConflict() {
        Appointment cancelled = appt(wed(10, 0), 60);
        cancelled.changeStatus(AppointmentStatus.CANCELADO);
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(10, 0)), arr(cancelled)));

        Appointment running = appt(wed(10, 0), 60);
        running.changeStatus(AppointmentStatus.EM_EXECUCAO);
        assertTrue(AvailabilityPolicy.conflicts(appt(wed(10, 30)), arr(cancelled, running)));
    }

    @Test
    void noConflictWithoutAppointments() {
        assertFalse(AvailabilityPolicy.conflicts(appt(wed(10, 0)), new Appointment[0]));
    }

    // --- occupied slots (horarios-ocupados) ---------------------------------------------------

    @Test
    void occupiedSlotsIncludeGridStartsCoveredByLongAppointments() {
        List<LocalDateTime> slots = AvailabilityPolicy.occupiedSlotStarts(
                arr(appt(wed(10, 0), 60), appt(wed(14, 0))), wed(0, 0), wed(23, 59));
        assertEquals(List.of(wed(10, 0), wed(10, 30), wed(14, 0)), slots);
    }

    @Test
    void occupiedSlotsKeepOffGridStartAndCoverItsGridSlots() {
        // 10:15 + 30 min = [10:15, 10:45): slots 10:00 and 10:30 overlap it.
        List<LocalDateTime> slots = AvailabilityPolicy.occupiedSlotStarts(
                arr(appt(wed(10, 15))), wed(0, 0), wed(23, 59));
        assertEquals(List.of(wed(10, 0), wed(10, 15), wed(10, 30)), slots);
    }

    @Test
    void occupiedSlotsSkipCancelledAndRepeatNothing() {
        Appointment cancelled = appt(wed(9, 0), 60);
        cancelled.changeStatus(AppointmentStatus.CANCELADO);
        List<LocalDateTime> slots = AvailabilityPolicy.occupiedSlotStarts(
                arr(cancelled, appt(wed(10, 0), 90), appt(wed(10, 30))), wed(0, 0), wed(23, 59));
        assertEquals(List.of(wed(10, 0), wed(10, 30), wed(11, 0)), slots);
    }

    @Test
    void occupiedSlotsRespectTheInclusiveWindow() {
        Appointment[] appts = arr(appt(wed(9, 0), 90));
        assertEquals(List.of(wed(9, 30), wed(10, 0)),
                AvailabilityPolicy.occupiedSlotStarts(appts, wed(9, 30), wed(10, 0)),
                "starts before the window still contribute; both ends inclusive");
        assertEquals(List.of(), AvailabilityPolicy.occupiedSlotStarts(appts, wed(11, 0), wed(12, 0)));
        assertEquals(List.of(), AvailabilityPolicy.occupiedSlotStarts(appts, wed(10, 0), wed(9, 0)));
    }
}
