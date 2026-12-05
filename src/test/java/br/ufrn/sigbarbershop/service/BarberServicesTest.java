package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.DomainException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAppointmentRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAvailabilityRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryBarberRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPersonRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryTransactionRunner;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** #25: barbers, availabilities and busy slots (routes #27–#39) over the in-memory repositories. */
class BarberServicesTest {

    private InMemoryPersonRepository people;
    private InMemoryBarberRepository barbersRepo;
    private InMemoryAvailabilityRepository availabilitiesRepo;
    private InMemoryAppointmentRepository appointments;
    private BarberService barbers;
    private AvailabilityService availabilities;

    @BeforeEach
    void setUp() {
        people = new InMemoryPersonRepository();
        barbersRepo = new InMemoryBarberRepository();
        availabilitiesRepo = new InMemoryAvailabilityRepository();
        appointments = new InMemoryAppointmentRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(
                List.of(people, barbersRepo, availabilitiesRepo, appointments));
        barbers = new BarberService(tx, barbersRepo, people, availabilitiesRepo, appointments);
        availabilities = new AvailabilityService(tx, availabilitiesRepo, barbersRepo, appointments);
    }

    private static void assertDetail(Class<? extends DomainException> type, String detail, Executable call) {
        assertEquals(detail, assertThrows(type, call).detail());
    }

    private int person(String name, String cpf, String email) {
        Person p = new Person(name, cpf, email, null, false);
        people.save(p);
        return p.id();
    }

    private int barber(String name) {
        return barbers.create(person(name, null, null), name, null).id();
    }

    private static PersonData data(String name, String cpf, String email) {
        return new PersonData(name, cpf, email, LocalDate.of(1990, 5, 1), false);
    }

    private static LocalTime t(int h) {
        return LocalTime.of(h, 0);
    }

    /** 2026-06-10 is a Wednesday (QUARTA). */
    private static LocalDateTime wed(int h, int m) {
        return LocalDateTime.of(2026, 6, 10, h, m);
    }

    private Appointment appointment(int barberId, LocalDateTime start, int... durations) {
        Appointment a = new Appointment(1, barberId, start);
        for (int i = 0; i < durations.length; i++) {
            a.addItem(i + 1, Money.ofCents(1_000), durations[i]);
        }
        appointments.save(a);
        return a;
    }

    // ---- barbers: create, list, get (#27, #28, #31) ----

    @Test
    void createGivesTheBarberRoleToAnExistingPerson() {
        int id = person("Marcos", "111", "marcos@email.com");
        Barber b = barbers.create(id, "Marcao", Percentage.ofHundredths(4000));
        assertEquals(id, b.id());
        assertEquals("Marcao", barbers.get(id).nickname());
        assertEquals(Percentage.ofHundredths(4000), barbers.get(id).commission());
    }

    @Test
    void createRequiresPersonAndRejectsDuplicates() {
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> barbers.create(99, null, null));
        int id = barber("Marcos");
        assertDetail(ConflictException.class, DomainMessages.ALREADY_BARBER, () -> barbers.create(id, null, null));
    }

    @Test
    void listIsOrderedByIdAndGetIs404WhenMissing() {
        int b = barber("Zeca");
        int a = barber("Ana");
        assertEquals(List.of(b, a), barbers.list().stream().map(Barber::id).toList());
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND, () -> barbers.get(99));
    }

    // ---- /completo (#32, #33) ----

    @Test
    void createCompleteWritesPersonAndBarber() {
        BarberView v = barbers.createComplete(data("Joao", "222", "joao@email.com"), "JJ", null);
        assertTrue(v.person().id() > 0);
        assertEquals(v.person().id(), v.barber().id());
        assertEquals("joao@email.com", people.findById(v.person().id()).email());
        assertTrue(barbersRepo.exists(v.barber().id()));
    }

    @Test
    void createCompleteRejectsTakenCpfOrEmailAndSavesNothing() {
        person("Outro", "222", "outro@email.com");
        assertDetail(ConflictException.class, DomainMessages.CPF_TAKEN,
                () -> barbers.createComplete(data("Joao", "222", "outro@email.com"), null, null));
        assertDetail(ConflictException.class, DomainMessages.EMAIL_TAKEN,
                () -> barbers.createComplete(data("Joao", "333", "outro@email.com"), null, null));
        assertEquals(1, people.findAll().size());
        assertTrue(barbers.list().isEmpty());
    }

    @Test
    void createCompleteAllowsManyNullCpfs() {
        barbers.createComplete(data("A", null, null), null, null);
        barbers.createComplete(data("B", null, null), null, null);
        assertEquals(2, barbers.list().size());
    }

    @Test
    void updateCompleteChangesBothPartially() {
        BarberView v = barbers.createComplete(data("Joao", "222", "joao@email.com"), "JJ", Percentage.ofHundredths(3500));
        int id = v.barber().id();
        PersonUpdate pc = new PersonUpdate("Joao Silva", null, false, null, true, null, false, null);
        BarberView u = barbers.updateComplete(id, pc, new BarberUpdate(null, false, Percentage.ofHundredths(4500), false));

        assertEquals("Joao Silva", u.person().name());
        assertEquals("222", u.person().cpf(), "not sent: kept");
        assertNull(u.person().email(), "sent as null: cleared");
        assertEquals(LocalDate.of(1990, 5, 1), u.person().birthDate());
        assertEquals("JJ", u.barber().nickname());
        assertEquals(Percentage.ofHundredths(4500), u.barber().commission());
        assertEquals("Joao Silva", people.findById(id).name());
        assertEquals(Percentage.ofHundredths(4500), barbersRepo.findById(id).commission());
    }

    @Test
    void updateCompleteKeepsOwnCpfAndRejectsSomeoneElsesRollingBack() {
        int id = barbers.createComplete(data("Joao", "222", "joao@email.com"), "JJ", null).barber().id();
        person("Outro", "333", "outro@email.com");

        barbers.updateComplete(id, new PersonUpdate(null, "222", false, null, false, null, false, null), BarberUpdate.none());

        PersonUpdate steal = new PersonUpdate(null, null, false, "outro@email.com", false, null, false, null);
        assertDetail(ConflictException.class, DomainMessages.EMAIL_TAKEN,
                () -> barbers.updateComplete(id, steal, new BarberUpdate("Novo", false, null, false)));
        assertEquals("joao@email.com", people.findById(id).email());
        assertEquals("JJ", barbersRepo.findById(id).nickname(), "the barber change was rolled back too");
    }

    @Test
    void updateCompleteIs404ForUnknownBarber() {
        int plain = person("Sem papel", null, null);
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> barbers.updateComplete(plain, PersonUpdate.none(), BarberUpdate.none()));
    }

    // ---- update and delete (#34, #35) ----

    @Test
    void updateIsPartialAndCanClear() {
        int id = barbers.create(person("Marcos", null, null), "Marcao", Percentage.ofHundredths(4000)).id();
        Barber b = barbers.update(id, new BarberUpdate(null, true, null, false));
        assertNull(b.nickname());
        assertEquals(Percentage.ofHundredths(4000), b.commission());
        Barber unchanged = barbers.update(id, BarberUpdate.none());
        assertNull(unchanged.nickname(), "nothing sent: nothing changes");
        assertEquals(Percentage.ofHundredths(4000), unchanged.commission());
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> barbers.update(99, BarberUpdate.none()));
    }

    @Test
    void deleteRemovesRoleAndAvailabilitiesButKeepsThePerson() {
        int id = barber("Marcos");
        int other = barber("Ana");
        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        availabilities.create(id, DayOfWeekPt.TERCA, t(8), t(12), true);
        Availability kept = availabilities.create(other, DayOfWeekPt.SEGUNDA, t(8), t(12), true);

        barbers.delete(id);
        assertFalse(barbersRepo.exists(id));
        assertTrue(people.exists(id));
        assertTrue(availabilitiesRepo.findByBarber(id).isEmpty());
        assertTrue(availabilitiesRepo.exists(kept.id()));
    }

    @Test
    void deleteIs404Or409WithAppointments() {
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND, () -> barbers.delete(99));
        int id = barber("Marcos");
        Availability a = availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        appointment(id, wed(10, 0));
        assertDetail(ConflictException.class, DomainMessages.BARBER_HAS_APPOINTMENTS, () -> barbers.delete(id));
        assertTrue(barbersRepo.exists(id));
        assertTrue(availabilitiesRepo.exists(a.id()));
    }

    // ---- availabilities (#29, #36–#39) ----

    @Test
    void createRespectsActiveFlag() {
        int id = barber("Marcos");
        assertFalse(availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), false).active(),
                "D5/N8: ativo sent is respected");
        assertTrue(availabilities.create(id, DayOfWeekPt.TERCA, t(8), t(12), true).active());
    }

    @Test
    void createValidatesBarberRangeAndOverlap() {
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> availabilities.create(99, DayOfWeekPt.SEGUNDA, t(8), t(12), true));
        int id = barber("Marcos");
        assertDetail(BusinessRuleException.class, DomainMessages.END_BEFORE_START,
                () -> availabilities.create(id, DayOfWeekPt.SEGUNDA, t(12), t(8), true));

        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), false);
        assertDetail(ConflictException.class, DomainMessages.AVAILABILITY_OVERLAP,
                () -> availabilities.create(id, DayOfWeekPt.SEGUNDA, t(11), t(14), true));
        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(12), t(18), true);
        availabilities.create(id, DayOfWeekPt.TERCA, t(8), t(12), true);
        availabilities.create(barber("Ana"), DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        assertEquals(3, availabilities.listByBarber(id).size());
    }

    @Test
    void listByBarberIsOrderedAnd404ForUnknownBarber() {
        int id = barber("Marcos");
        availabilities.create(id, DayOfWeekPt.QUARTA, t(8), t(12), true);
        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(14), t(18), true);
        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        List<Availability> list = availabilities.listByBarber(id);
        assertEquals(List.of(DayOfWeekPt.SEGUNDA, DayOfWeekPt.SEGUNDA, DayOfWeekPt.QUARTA),
                list.stream().map(Availability::day).toList());
        assertEquals(t(8), list.get(0).start());
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND, () -> availabilities.listByBarber(99));
    }

    @Test
    void updateIsPartialAndIgnoresItselfInTheOverlapCheck() {
        int id = barber("Marcos");
        Availability a = availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        availabilities.create(id, DayOfWeekPt.SEGUNDA, t(14), t(18), true);

        Availability u = availabilities.update(a.id(), new AvailabilityUpdate(null, null, null, t(13), false));
        assertEquals(a.id(), u.id());
        assertEquals(t(8), u.start());
        assertEquals(t(13), u.end());
        assertFalse(u.active());
        assertEquals(t(13), availabilities.get(a.id()).end());

        assertDetail(ConflictException.class, DomainMessages.AVAILABILITY_OVERLAP,
                () -> availabilities.update(a.id(), new AvailabilityUpdate(null, null, null, t(15), null)));
        assertDetail(BusinessRuleException.class, DomainMessages.END_BEFORE_START,
                () -> availabilities.update(a.id(), new AvailabilityUpdate(null, null, t(13), null, null)));
        assertEquals(t(13), availabilities.get(a.id()).end(), "failed updates change nothing");
    }

    @Test
    void updateCanMoveToAnotherBarber() {
        int id = barber("Marcos");
        int other = barber("Ana");
        Availability a = availabilities.create(id, DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        availabilities.create(other, DayOfWeekPt.SEGUNDA, t(10), t(14), true);

        assertDetail(ConflictException.class, DomainMessages.AVAILABILITY_OVERLAP,
                () -> availabilities.update(a.id(), new AvailabilityUpdate(other, null, null, null, null)));
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> availabilities.update(a.id(), new AvailabilityUpdate(99, null, null, null, null)));
        assertEquals(other, availabilities.update(a.id(),
                new AvailabilityUpdate(other, DayOfWeekPt.TERCA, null, null, null)).barberId());
    }

    @Test
    void getUpdateDeleteAre404WhenMissing() {
        assertDetail(NotFoundException.class, DomainMessages.AVAILABILITY_NOT_FOUND, () -> availabilities.get(99));
        assertDetail(NotFoundException.class, DomainMessages.AVAILABILITY_NOT_FOUND,
                () -> availabilities.update(99, new AvailabilityUpdate(null, null, null, null, null)));
        assertDetail(NotFoundException.class, DomainMessages.AVAILABILITY_NOT_FOUND, () -> availabilities.delete(99));

        Availability a = availabilities.create(barber("Marcos"), DayOfWeekPt.SEGUNDA, t(8), t(12), true);
        availabilities.delete(a.id());
        assertFalse(availabilitiesRepo.exists(a.id()));
    }

    // ---- busy slots (#30) ----

    @Test
    void busySlotsIncludeGridStartsCoveredByLongAppointments() {
        int id = barber("Marcos");
        appointment(id, wed(10, 0), 60);
        appointment(id, wed(14, 0));
        Appointment cancelled = appointment(id, wed(16, 0));
        cancelled.changeStatus(AppointmentStatus.CANCELADO);
        appointments.update(cancelled);
        appointment(barber("Ana"), wed(9, 0));

        assertEquals(List.of(wed(10, 0), wed(10, 30), wed(14, 0)),
                availabilities.busySlots(id, wed(0, 0), wed(23, 59)));
    }

    @Test
    void busySlotsSeeAppointmentsStartingBeforeTheWindow() {
        int id = barber("Marcos");
        appointment(id, wed(9, 0), 90);
        assertEquals(List.of(wed(10, 0)), availabilities.busySlots(id, wed(10, 0), wed(12, 0)),
                "9:00 + 90 min covers the 10:00 slot");
    }

    @Test
    void busySlotsHaveNo404() {
        assertTrue(availabilities.busySlots(99, wed(0, 0), wed(23, 59)).isEmpty());
    }
}
