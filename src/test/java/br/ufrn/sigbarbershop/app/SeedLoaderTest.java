package br.ufrn.sigbarbershop.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.RoleResolver;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** #21: the in-memory seed matches db/seed.sql (counts, ids and values). */
class SeedLoaderTest {

    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);
    private final InMemoryPersonRepository people = new InMemoryPersonRepository();
    private final InMemoryPhoneRepository phones = new InMemoryPhoneRepository();
    private final InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
    private final InMemoryCashierRepository cashiers = new InMemoryCashierRepository();
    private final InMemoryBarberRepository barbers = new InMemoryBarberRepository();
    private final InMemoryAvailabilityRepository availabilities = new InMemoryAvailabilityRepository();
    private final InMemoryServiceOfferingRepository services = new InMemoryServiceOfferingRepository();
    private final InMemoryProductRepository products = new InMemoryProductRepository();
    private final InMemoryAppointmentRepository appointments = new InMemoryAppointmentRepository();
    private final InMemorySaleRepository sales = new InMemorySaleRepository();
    private final InMemoryLoyaltyRuleRepository rules = new InMemoryLoyaltyRuleRepository();
    private final InMemoryPointsMovementRepository points = new InMemoryPointsMovementRepository();
    private SeedLoader loader;

    @BeforeEach
    void load() {
        loader = new SeedLoader(people, phones, customers, cashiers, barbers, availabilities, services,
                products, appointments, sales, rules, points, hasher);
        loader.load();
    }

    @Test
    void peopleAndPhones() {
        assertEquals(8, people.findAll().size());
        Person roberto = people.findById(5);
        assertEquals("Roberto Alves", roberto.name());
        assertEquals("55566677788", roberto.cpf());
        assertEquals("roberto@email.com", roberto.email());
        assertEquals(LocalDate.of(1995, 1, 17), roberto.birthDate());
        assertTrue(roberto.admin());
        assertFalse(people.findById(1).admin());
        assertEquals("Beatriz Santos", people.findById(8).name());
        for (int id = 1; id <= 8; id++) {
            assertEquals(List.of("8499111000" + id),
                    phones.findByPerson(id).stream().map(p -> p.number()).toList());
        }
    }

    @Test
    void onlyTheThreeTestUsersHavePasswords() {
        assertTrue(hasher.verify(people.passwordHash(5), "admin123"));
        assertTrue(hasher.verify(people.passwordHash(7), "func123"));
        assertTrue(hasher.verify(people.passwordHash(1), "cliente123"));
        assertFalse(hasher.verify(people.passwordHash(1), "admin123"));
        for (int id : new int[] {2, 3, 4, 6, 8}) {
            assertNull(people.passwordHash(id), "person " + id + " has no login");
        }
    }

    @Test
    void rolesOfTheTestUsers() {
        assertEquals(Role.ADMIN, role(5));
        assertEquals(Role.STAFF, role(7));
        assertEquals(Role.CLIENT, role(1));
        assertEquals(4, customers.findAll().size());
        assertEquals("Corte baixo", customers.findById(1).preferences());
        assertEquals("Cliente mensal", customers.findById(1).notes());
        assertNull(customers.findById(4).preferences());
        assertEquals("Prefere atendimento pela manha", customers.findById(4).notes());
        assertEquals(List.of(5), cashiers.findAll().stream().map(c -> c.id()).toList());
        assertEquals(List.of(6, 7, 8), barbers.findAll().stream().map(b -> b.id()).toList());
        assertEquals("Nanda", barbers.findById(6).nickname());
        assertEquals(Percentage.ofHundredths(4500), barbers.findById(7).commission());
        assertEquals(Percentage.ofHundredths(3500), barbers.findById(8).commission());
    }

    private Role role(int id) {
        return RoleResolver.resolve(people.findById(id).admin(), barbers.exists(id), cashiers.exists(id),
                customers.exists(id));
    }

    @Test
    void availabilities() {
        assertEquals(3, availabilities.findByBarber(6).size());
        assertEquals(2, availabilities.findByBarber(7).size());
        Availability first = availabilities.findById(1);
        assertEquals(6, first.barberId());
        assertEquals(DayOfWeekPt.SEGUNDA, first.day());
        assertEquals(LocalTime.of(8, 0), first.start());
        assertEquals(LocalTime.of(18, 0), first.end());
        assertTrue(first.active());
        Availability bia = availabilities.findById(6);
        assertEquals(8, bia.barberId());
        assertEquals(DayOfWeekPt.SABADO, bia.day());
        assertEquals(LocalTime.of(16, 0), bia.end());
        assertEquals(DayOfWeekPt.SEXTA, availabilities.findById(5).day());
    }

    @Test
    void catalogWithCurrentPrices() {
        assertEquals(6, services.findAll().size());
        assertEquals("Corte + Barba", services.findById(4).name());
        ServicePriceEntry corte = services.priceHistory(4).current();
        assertEquals(Money.ofCents(5500), corte.price());
        assertEquals(60, corte.durationMinutes());
        assertEquals(20, corte.points());
        assertEquals(LocalDate.of(2026, 1, 1), corte.startDate());
        assertEquals(25, services.priceHistory(6).current().durationMinutes());

        assertEquals(4, products.findAll().size());
        assertEquals("Finalizador", products.findById(4).category());
        ProductPriceEntry cera = products.priceHistory(4).current();
        assertEquals(Money.ofCents(2800), cera.salePrice());
        assertEquals(Money.ofCents(1300), cera.costPrice());
        assertEquals(4, cera.points());
    }

    @Test
    void appointments() {
        assertEquals(5, appointments.findAll().size());
        Appointment a1 = appointments.findById(1);
        assertEquals(1, a1.clientId());
        assertEquals(6, a1.barberId());
        assertEquals(LocalDateTime.of(2026, 6, 10, 9, 0), a1.start());
        assertEquals(AppointmentStatus.CONCLUIDO, a1.status());
        assertEquals(Money.ofCents(4000), a1.total());
        assertEquals(LocalDateTime.of(2026, 6, 10, 9, 45), a1.effectiveInterval().end(),
                "same end as data_hora_fim (45 min of 'Corte degrade')");
        assertEquals(Money.ofCents(5500), appointments.findById(2).total());
        assertEquals(Money.ofCents(2000), appointments.findById(3).total());
        assertEquals(LocalDateTime.of(2026, 6, 10, 9, 45), a1.end(), "data_hora_fim");
        assertNull(a1.notes());
        assertEquals(AppointmentStatus.CANCELADO, appointments.findById(4).status());
        assertEquals("Cliente cancelou", appointments.findById(4).notes());
        assertNull(appointments.findById(4).end());
        assertEquals(Money.zero(), appointments.findById(4).total());
        assertEquals(AppointmentStatus.AGENDADO, appointments.findById(5).status());
        assertEquals(LocalDateTime.of(2026, 7, 5, 9, 0), appointments.findById(5).start());
    }

    @Test
    void sales() {
        assertEquals(4, sales.findAll().size());
        Sale s2 = sales.findById(2);
        assertEquals(SaleStatus.PAGA, s2.status());
        assertEquals(PaymentMethod.CARTAO_CREDITO, s2.paymentMethod());
        assertEquals(Money.ofCents(5500), s2.total());
        assertEquals(2, s2.itemCount());
        assertEquals(Money.ofCents(3500), sales.findById(1).total());
        assertEquals(Money.ofCents(2800), sales.findById(3).total());
        Sale open = sales.findById(4);
        assertEquals(SaleStatus.ABERTA, open.status());
        assertEquals(PaymentMethod.OUTRO, open.paymentMethod());
        assertEquals(Money.zero(), open.total());
    }

    @Test
    void loyaltyRulesAndBalances() {
        assertEquals(7, rules.findAll().size());
        assertEquals(4, rules.findById(4).serviceId());
        assertEquals(200, rules.findById(4).pointsToRedeem());
        assertEquals(3, rules.findById(7).productId());
        assertEquals(5, balance(1));
        assertEquals(7, balance(2));
        assertEquals(4, balance(3));
        assertEquals(0, balance(4));
        PointsMovement inconsistent = points.findByClient(3).get(0);
        assertEquals(3, inconsistent.saleId());
        assertEquals(7, inconsistent.ruleId(), "kept as in seed.sql: sale 3 sold product 4 but uses rule 7");
    }

    private long balance(int clientId) {
        return PointsLedger.of(points.findByClient(clientId).toArray(new PointsMovement[0])).balance();
    }

    @Test
    void loadingTwiceFailsInsteadOfShiftingIds() {
        assertThrows(IllegalStateException.class, loader::load);
    }
}
