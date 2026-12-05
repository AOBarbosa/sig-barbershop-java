package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.app.Pbkdf2PasswordHasher;
import br.ufrn.sigbarbershop.app.SeedLoader;
import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAppointmentRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryAvailabilityRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryBarberRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryCashierRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryCustomerRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryLoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPersonRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPhoneRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryPointsMovementRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryProductRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemorySaleRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryServiceOfferingRepository;
import br.ufrn.sigbarbershop.repository.memory.InMemoryTransactionRunner;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * #26: appointments (routes #52–#60) over the in-memory seed. Barber 6 works on Mondays 08–18 and
 * barber 7 09–17; 2026-06-22 is a Monday. Services: 1 = 30 min / 10 pts, 3 = 20 min / 8 pts,
 * 4 = 60 min / 20 pts, 5 = 40 min / no rule.
 */
class AppointmentServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-22T20:00:00Z");

    private InMemoryAppointmentRepository appointmentsRepo;
    private InMemoryServiceOfferingRepository servicesRepo;
    private InMemoryPointsMovementRepository points;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        InMemoryPersonRepository people = new InMemoryPersonRepository();
        InMemoryPhoneRepository phones = new InMemoryPhoneRepository();
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        InMemoryCashierRepository cashiers = new InMemoryCashierRepository();
        InMemoryBarberRepository barbers = new InMemoryBarberRepository();
        InMemoryAvailabilityRepository availabilities = new InMemoryAvailabilityRepository();
        servicesRepo = new InMemoryServiceOfferingRepository();
        InMemoryProductRepository products = new InMemoryProductRepository();
        appointmentsRepo = new InMemoryAppointmentRepository();
        InMemorySaleRepository sales = new InMemorySaleRepository();
        InMemoryLoyaltyRuleRepository rules = new InMemoryLoyaltyRuleRepository();
        points = new InMemoryPointsMovementRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(List.of(people, phones, customers, cashiers,
                barbers, availabilities, servicesRepo, products, appointmentsRepo, sales, rules, points));
        tx.inTransaction(() -> {
            new SeedLoader(people, phones, customers, cashiers, barbers, availabilities, servicesRepo, products,
                    appointmentsRepo, sales, rules, points, new Pbkdf2PasswordHasher(1_000)).load();
            return null;
        });
        service = new AppointmentService(tx, appointmentsRepo, customers, barbers, availabilities, servicesRepo,
                rules, points, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static void assertDetail(Class<? extends DomainException> type, String detail, Executable call) {
        assertEquals(detail, assertThrows(type, call).detail());
    }

    private static void assertDetail(Class<? extends DomainException> type, String detail, Executable call,
                                     String why) {
        assertEquals(detail, assertThrows(type, call, why).detail(), why);
    }

    /** Monday 2026-06-22. */
    private static LocalDateTime mon(int h, int m) {
        return LocalDateTime.of(2026, 6, 22, h, m);
    }

    private Appointment book(int barberId, LocalDateTime start, int... serviceIds) {
        Appointment a = service.create(1, barberId, start, null, null);
        for (int s : serviceIds) {
            a = service.addService(a.id(), s);
        }
        return a;
    }

    private long balance(int clientId) {
        return PointsLedger.of(points.findByClient(clientId).toArray(new PointsMovement[0])).balance();
    }

    // ---- reading (#52–#54) ----

    @Test
    void listsAreNewestFirst() {
        assertEquals(List.of(5, 4, 3, 2, 1), service.list().stream().map(Appointment::id).toList());
        assertEquals(List.of(5, 1), service.listByClient(1).stream().map(Appointment::id).toList());
        assertEquals("Cliente cancelou", service.get(4).notes());
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND, () -> service.get(99));
    }

    @Test
    void itemsAreOrderedByServiceId() {
        Appointment a = book(6, mon(10, 0), 3, 1);
        assertEquals(List.of(1, 3), service.items(a.id()).stream().map(AppointmentItem::serviceId).toList());
        assertEquals(Money.ofCents(2500), service.items(a.id()).get(0).charged());
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND, () -> service.items(99));
    }

    // ---- create (#57) ----

    @Test
    void createIsAlwaysScheduled() {
        Appointment a = service.create(1, 6, mon(10, 0), mon(10, 30), "Primeira vez");
        assertTrue(a.id() > 5);
        assertEquals(AppointmentStatus.AGENDADO, a.status());
        assertEquals(mon(10, 30), service.get(a.id()).end());
        assertEquals("Primeira vez", service.get(a.id()).notes());
    }

    @Test
    void createRequiresClientAndBarber() {
        assertDetail(NotFoundException.class, DomainMessages.CLIENT_NOT_FOUND,
                () -> service.create(6, 6, mon(10, 0), null, null));
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> service.create(1, 1, mon(10, 0), null, null));
    }

    @Test
    void createRequiresAvailability() {
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.create(1, 6, mon(7, 30), null, null));
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.create(1, 6, mon(10, 0).plusDays(3), null, null), "barber 6 does not work on Thursdays");
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.create(1, 6, mon(17, 45), null, null), "D4.2: 30 min from 17:45 end after 18:00");
        assertEquals(AppointmentStatus.AGENDADO, service.create(1, 6, mon(17, 30), null, null).status());
    }

    @Test
    void createDetectsConflictsByInterval() {
        book(6, mon(10, 0), 4);
        assertDetail(ConflictException.class, DomainMessages.SLOT_UNAVAILABLE,
                () -> service.create(1, 6, mon(10, 0), null, null), "same start, as in the original");
        assertDetail(ConflictException.class, DomainMessages.SLOT_UNAVAILABLE,
                () -> service.create(1, 6, mon(10, 30), null, null), "P3: 60 min at 10:00 blocks 10:30");
        assertDetail(ConflictException.class, DomainMessages.SLOT_UNAVAILABLE,
                () -> service.create(1, 6, mon(9, 45), null, null), "9:45 + 30 min runs into 10:00");
        service.create(1, 6, mon(11, 0), null, null);
        service.create(1, 6, mon(9, 30), null, null);
        service.create(1, 7, mon(10, 0), null, null);
    }

    @Test
    void cancelledAppointmentsFreeTheSlot() {
        assertEquals(AppointmentStatus.CANCELADO, service.get(4).status());
        service.create(2, 6, LocalDateTime.of(2026, 6, 15, 8, 0), null, null);
        Appointment a = book(6, mon(10, 0));
        service.changeStatus(a.id(), AppointmentStatus.CANCELADO);
        service.create(2, 6, mon(10, 0), null, null);
    }

    // ---- services of an appointment (#55, #56) ----

    @Test
    void addServiceCopiesCurrentPriceAndDuration() {
        Appointment a = book(6, mon(10, 0), 4, 3);
        assertEquals(Money.ofCents(7500), a.total());
        assertEquals(80, a.effectiveMinutes());
        assertEquals(Money.ofCents(7500), service.get(a.id()).total());
    }

    @Test
    void addServiceErrors() {
        Appointment a = book(6, mon(10, 0), 1);
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND, () -> service.addService(99, 1));
        assertDetail(NotFoundException.class, DomainMessages.SERVICE_NOT_FOUND, () -> service.addService(a.id(), 99));
        assertDetail(ConflictException.class, DomainMessages.SERVICE_ALREADY_LINKED, () -> service.addService(a.id(), 1));

        ServiceOffering noPrice = new ServiceOffering("Sem preco", true);
        servicesRepo.save(noPrice);
        assertDetail(BusinessRuleException.class, DomainMessages.SERVICE_WITHOUT_PRICE,
                () -> service.addService(a.id(), noPrice.id()));

        service.changeStatus(a.id(), AppointmentStatus.CANCELADO);
        assertDetail(ConflictException.class, DomainMessages.APPOINTMENT_NOT_OPEN, () -> service.addService(a.id(), 3));
    }

    @Test
    void addingAServiceThatRunsIntoAnotherAppointmentIs409AndChangesNothing() {
        Appointment first = book(6, mon(10, 0));
        book(6, mon(10, 30));
        assertDetail(ConflictException.class, DomainMessages.SLOT_UNAVAILABLE, () -> service.addService(first.id(), 4));
        assertEquals(0, service.get(first.id()).itemCount(), "D4.3: the appointment stays without the service");
        service.addService(first.id(), 1); // 30 min still fits
    }

    @Test
    void addingAServiceBeyondTheAvailabilityIs422() {
        Appointment late = book(6, mon(17, 30));
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.addService(late.id(), 4));
        assertEquals(0, service.get(late.id()).itemCount());
    }

    @Test
    void removeService() {
        Appointment a = book(6, mon(10, 0), 1, 3);
        assertFalse(service.removeService(a.id(), 1).hasService(1));
        assertEquals(1, service.get(a.id()).itemCount());
        assertDetail(NotFoundException.class, DomainMessages.SERVICE_NOT_LINKED, () -> service.removeService(a.id(), 1));
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND, () -> service.removeService(99, 3));
        assertDetail(ConflictException.class, DomainMessages.APPOINTMENT_NOT_OPEN, () -> service.removeService(1, 2),
                "P7a: appointment 1 is CONCLUIDO");
    }

    // ---- status and points (#59) ----

    @Test
    void concludingCreditsPointsOncePerServiceWithActiveRule() {
        Appointment a = book(6, mon(10, 0), 1, 3, 5);
        long before = balance(1);
        service.changeStatus(a.id(), AppointmentStatus.EM_EXECUCAO);
        assertEquals(before, balance(1), "no points before concluding");
        service.changeStatus(a.id(), AppointmentStatus.CONCLUIDO);
        assertEquals(before + 18, balance(1), "10 (service 1) + 8 (service 3); service 5 has no rule");

        List<PointsMovement> credited = points.findByClient(1).stream().filter(m -> m.appointmentId() == a.id()).toList();
        assertEquals(2, credited.size());
        assertTrue(credited.stream().allMatch(m -> m.saleId() == 0 && m.type() == MovementType.ACUMULA),
                "D1: the origin is the appointment, no fictitious sale");
        assertEquals(LocalDateTime.of(2026, 6, 22, 20, 0), credited.get(0).dateTime());
    }

    @Test
    void concludingTwiceDoesNotCreditTwice() {
        Appointment a = book(6, mon(10, 0), 1);
        service.changeStatus(a.id(), AppointmentStatus.EM_EXECUCAO);
        service.changeStatus(a.id(), AppointmentStatus.CONCLUIDO);
        long after = balance(1);
        assertDetail(ConflictException.class, DomainMessages.INVALID_STATUS_TRANSITION,
                () -> service.changeStatus(a.id(), AppointmentStatus.CONCLUIDO));
        assertDetail(ConflictException.class, DomainMessages.INVALID_STATUS_TRANSITION,
                () -> service.update(a.id(), new AppointmentUpdate(null, null, null, null, false,
                        AppointmentStatus.CONCLUIDO, null, false)));
        assertEquals(after, balance(1));
    }

    @Test
    void invalidTransitionsAre409() {
        Appointment a = book(6, mon(10, 0));
        assertDetail(ConflictException.class, DomainMessages.INVALID_STATUS_TRANSITION,
                () -> service.changeStatus(a.id(), AppointmentStatus.CONCLUIDO), "AGENDADO cannot jump to CONCLUIDO");
        assertDetail(ConflictException.class, DomainMessages.INVALID_STATUS_TRANSITION,
                () -> service.changeStatus(a.id(), AppointmentStatus.AGENDADO));
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND,
                () -> service.changeStatus(99, AppointmentStatus.CANCELADO));
    }

    // ---- update (#58) ----

    @Test
    void updateStatusAlsoCreditsPoints() {
        Appointment a = book(6, mon(10, 0), 4);
        service.changeStatus(a.id(), AppointmentStatus.EM_EXECUCAO);
        long before = balance(1);
        service.update(a.id(), new AppointmentUpdate(null, null, null, null, false, AppointmentStatus.CONCLUIDO, null, false));
        assertEquals(before + 20, balance(1), "P2: PUT goes through the same rule as PATCH");
    }

    @Test
    void updateMovesAndRechecksTheSchedule() {
        Appointment a = book(6, mon(10, 0), 1);
        book(6, mon(14, 0));
        Appointment moved = service.update(a.id(), new AppointmentUpdate(null, null, mon(11, 0), null, false, null, null, false));
        assertEquals(mon(11, 0), moved.start());
        assertTrue(moved.hasService(1), "lines kept");
        service.update(a.id(), new AppointmentUpdate(null, null, mon(11, 15), null, false, null, null, false));

        assertDetail(ConflictException.class, DomainMessages.SLOT_UNAVAILABLE,
                () -> service.update(a.id(), new AppointmentUpdate(null, null, mon(13, 45), null, false, null, null, false)));
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.update(a.id(), new AppointmentUpdate(null, null, mon(7, 0), null, false, null, null, false)));
        assertDetail(BusinessRuleException.class, DomainMessages.OUTSIDE_AVAILABILITY,
                () -> service.update(a.id(), new AppointmentUpdate(null, 7, mon(8, 0), null, false, null, null, false)),
                "barber 7 starts at 09:00");
        assertEquals(mon(11, 15), service.get(a.id()).start(), "failed updates change nothing");

        assertEquals(7, service.update(a.id(), new AppointmentUpdate(null, 7, mon(9, 0), null, false, null, null, false))
                .barberId());
    }

    @Test
    void updateFieldsAndLookups() {
        Appointment a = service.create(1, 6, mon(10, 0), mon(10, 30), "obs");
        Appointment u = service.update(a.id(), new AppointmentUpdate(2, null, null, null, true, null, null, true));
        assertEquals(2, u.clientId());
        assertNull(u.end());
        assertNull(u.notes());
        assertEquals("nova", service.update(a.id(),
                new AppointmentUpdate(null, null, null, null, false, null, "nova", false)).notes());
        assertDetail(NotFoundException.class, DomainMessages.CLIENT_NOT_FOUND,
                () -> service.update(a.id(), new AppointmentUpdate(6, null, null, null, false, null, null, false)));
        assertDetail(NotFoundException.class, DomainMessages.BARBER_NOT_FOUND,
                () -> service.update(a.id(), new AppointmentUpdate(null, 1, null, null, false, null, null, false)));
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND,
                () -> service.update(99, AppointmentUpdate.none()));
    }

    @Test
    void cancellingWhileMovingSkipsTheScheduleCheck() {
        Appointment a = book(6, mon(10, 0));
        book(6, mon(14, 0));
        Appointment u = service.update(a.id(),
                new AppointmentUpdate(null, null, mon(14, 0), null, false, AppointmentStatus.CANCELADO, null, false));
        assertEquals(AppointmentStatus.CANCELADO, u.status());
        assertEquals(mon(14, 0), u.start());
    }

    // ---- delete (#60) ----

    @Test
    void deleteIs404Or409WithPoints() {
        assertDetail(NotFoundException.class, DomainMessages.APPOINTMENT_NOT_FOUND, () -> service.delete(99));
        Appointment free = book(6, mon(10, 0), 1);
        service.delete(free.id());
        assertFalse(appointmentsRepo.exists(free.id()));

        Appointment done = book(6, mon(11, 0), 1);
        service.changeStatus(done.id(), AppointmentStatus.EM_EXECUCAO);
        service.changeStatus(done.id(), AppointmentStatus.CONCLUIDO);
        assertDetail(ConflictException.class, DomainMessages.APPOINTMENT_HAS_POINTS, () -> service.delete(done.id()));
        assertTrue(appointmentsRepo.exists(done.id()));
        service.delete(1); // seed appointment 1: concluded in the seed, but without points
    }
}
