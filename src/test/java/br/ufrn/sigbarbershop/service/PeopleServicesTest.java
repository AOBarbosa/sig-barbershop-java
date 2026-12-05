package br.ufrn.sigbarbershop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.app.Pbkdf2PasswordHasher;
import br.ufrn.sigbarbershop.app.SeedLoader;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DomainException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.ForbiddenException;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;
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
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** #23: auth, people, phones, customers and cashiers (routes #2–#26) over the in-memory seed. */
class PeopleServicesTest {

    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);
    private InMemoryPersonRepository people;
    private InMemoryPhoneRepository phonesRepo;
    private InMemoryCustomerRepository customersRepo;
    private InMemoryCashierRepository cashiersRepo;
    private InMemoryBarberRepository barbers;
    private InMemorySaleRepository sales;
    private AuthService auth;
    private PersonService persons;
    private PhoneService phones;
    private CustomerService customers;
    private CashierService cashiers;

    @BeforeEach
    void setUp() {
        people = new InMemoryPersonRepository();
        phonesRepo = new InMemoryPhoneRepository();
        customersRepo = new InMemoryCustomerRepository();
        cashiersRepo = new InMemoryCashierRepository();
        barbers = new InMemoryBarberRepository();
        InMemoryAvailabilityRepository availabilities = new InMemoryAvailabilityRepository();
        InMemoryServiceOfferingRepository services = new InMemoryServiceOfferingRepository();
        InMemoryProductRepository products = new InMemoryProductRepository();
        InMemoryAppointmentRepository appointments = new InMemoryAppointmentRepository();
        sales = new InMemorySaleRepository();
        InMemoryLoyaltyRuleRepository rules = new InMemoryLoyaltyRuleRepository();
        InMemoryPointsMovementRepository points = new InMemoryPointsMovementRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(List.of(people, phonesRepo, customersRepo,
                cashiersRepo, barbers, availabilities, services, products, appointments, sales, rules, points));
        tx.inTransaction(() -> {
            new SeedLoader(people, phonesRepo, customersRepo, cashiersRepo, barbers, availabilities, services,
                    products, appointments, sales, rules, points, hasher).load();
            return null;
        });
        auth = new AuthService(tx, people, customersRepo, barbers, cashiersRepo, hasher);
        persons = new PersonService(tx, people, phonesRepo, customersRepo, barbers, cashiersRepo);
        phones = new PhoneService(tx, phonesRepo, people);
        customers = new CustomerService(tx, customersRepo, people, appointments, sales, points);
        cashiers = new CashierService(tx, cashiersRepo, people, sales);
    }

    private static void assertDetail(Class<? extends DomainException> type, String detail, Executable call) {
        assertEquals(detail, assertThrows(type, call).detail());
    }

    private static PersonData data(String name, String cpf, String email, boolean admin) {
        return new PersonData(name, cpf, email, LocalDate.of(2000, 1, 2), admin);
    }

    private int plainPerson(String name) {
        return persons.create(data(name, null, null, false), Role.STAFF).id();
    }

    // ---- auth (#2, #3, #5) ----

    @Test
    void loginDerivesTheRoleOfEachTestUser() {
        assertEquals(Role.ADMIN, auth.login("roberto@email.com", "admin123").role());
        assertEquals(Role.STAFF, auth.login("marcos@email.com", "func123").role());
        AuthenticatedUser carlos = auth.login("carlos@email.com", "cliente123");
        assertEquals(Role.CLIENT, carlos.role());
        assertEquals(1, carlos.person().id());
    }

    @Test
    void loginFailuresAreAllTheSame401() {
        assertDetail(UnauthorizedException.class, DomainMessages.INVALID_CREDENTIALS,
                () -> auth.login("roberto@email.com", "errada"));
        assertDetail(UnauthorizedException.class, DomainMessages.INVALID_CREDENTIALS,
                () -> auth.login("ninguem@email.com", "admin123"));
        // person without password
        assertDetail(UnauthorizedException.class, DomainMessages.INVALID_CREDENTIALS,
                () -> auth.login("ana@email.com", ""));
    }

    @Test
    void loginWithoutRoleIs403() {
        Person p = persons.create(data("Sem Papel", null, "sem@email.com", false), Role.STAFF);
        people.setPasswordHash(p.id(), hasher.hash("segredo1"));
        assertDetail(ForbiddenException.class, DomainMessages.NO_ROLE, () -> auth.login("sem@email.com", "segredo1"));
    }

    @Test
    void registerClientCreatesALoginWithClientRole() {
        AuthenticatedUser u = auth.registerClient(data("Nova", "999", "nova@email.com", false), "senha123",
                "Corte curto", null);
        assertEquals(Role.CLIENT, u.role());
        assertFalse(u.person().admin());
        assertEquals("Corte curto", customersRepo.findById(u.person().id()).preferences());
        assertEquals(u.person().id(), auth.login("nova@email.com", "senha123").person().id());
    }

    @Test
    void registerClientRejectsTakenCpfOrEmailAndSavesNothing() {
        assertDetail(ConflictException.class, DomainMessages.CPF_TAKEN,
                () -> auth.registerClient(data("X", "11122233344", "x@email.com", false), "senha123", null, null));
        assertDetail(ConflictException.class, DomainMessages.EMAIL_TAKEN,
                () -> auth.registerClient(data("X", null, "carlos@email.com", false), "senha123", null, null));
        assertEquals(8, people.findAll().size());
    }

    @Test
    void currentUserAndRoleLookup() {
        assertEquals(Role.ADMIN, auth.currentUser(5).role());
        assertDetail(UnauthorizedException.class, DomainMessages.USER_NOT_FOUND, () -> auth.currentUser(99));
        assertEquals(Role.STAFF, auth.roleOf(7));
        assertNull(auth.roleOf(99));
        int none = plainPerson("Sem Papel");
        assertDetail(ForbiddenException.class, DomainMessages.NO_ROLE, () -> auth.roleOf(none));
    }

    // ---- people and P1 (#6, #7, #9–#11) ----

    @Test
    void staffSeeEveryoneOrderedByName() {
        List<Person> all = persons.list(Role.STAFF);
        assertEquals(8, all.size());
        assertEquals("Ana Lima", all.get(0).name());
        assertEquals("55566677788", persons.get(5, Role.ADMIN).cpf());
    }

    @Test
    void anonymousAndClientsSeeOnlyMaskedBarbers() {
        for (Role viewer : new Role[] {Role.ANONYMOUS, Role.CLIENT}) {
            List<Person> visible = persons.list(viewer);
            assertEquals(List.of(8, 6, 7), visible.stream().map(Person::id).toList(), "only barbers, by name");
            Person marcos = persons.get(7, viewer);
            assertEquals("Marcos Oliveira", marcos.name());
            assertNull(marcos.cpf());
            assertNull(marcos.email());
            assertNull(marcos.birthDate());
            assertFalse(marcos.admin());
            assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> persons.get(1, viewer));
        }
        assertEquals("marcos@email.com", people.findById(7).email(), "masking does not touch the stored data");
    }

    @Test
    void createChecksUniquenessAndTheAdminFlag() {
        assertDetail(ConflictException.class, DomainMessages.CPF_TAKEN,
                () -> persons.create(data("X", "11122233344", null, false), Role.STAFF));
        assertDetail(ConflictException.class, DomainMessages.EMAIL_TAKEN,
                () -> persons.create(data("X", null, "ana@email.com", false), Role.STAFF));
        assertDetail(ForbiddenException.class, DomainMessages.ADMIN_ONLY,
                () -> persons.create(data("X", null, null, true), Role.STAFF));
        assertTrue(persons.create(data("Chefe", null, null, true), Role.ADMIN).admin());
    }

    @Test
    void updateIsPartialAndGuardsTheAdminFlag() {
        PersonUpdate rename = new PersonUpdate("Ana L.", null, false, null, true, null, false, null);
        Person ana = persons.update(2, rename, Role.STAFF);
        assertEquals("Ana L.", ana.name());
        assertNull(ana.email(), "sent as null: cleared");
        assertEquals("22233344455", ana.cpf());
        assertTrue(auth.login("roberto@email.com", "admin123") != null, "password kept on update");

        PersonUpdate promote = new PersonUpdate(null, null, false, null, false, null, false, true);
        assertDetail(ForbiddenException.class, DomainMessages.ADMIN_ONLY, () -> persons.update(2, promote, Role.STAFF));
        PersonUpdate demote = new PersonUpdate(null, null, false, null, false, null, false, false);
        assertDetail(ForbiddenException.class, DomainMessages.ADMIN_ONLY, () -> persons.update(5, demote, Role.STAFF));
        persons.update(2, demote, Role.STAFF); // admin=false on a non-admin changes nothing: allowed
        assertTrue(persons.update(2, promote, Role.ADMIN).admin());
    }

    @Test
    void updateUniquenessAnd404() {
        PersonUpdate ownCpf = new PersonUpdate(null, "22233344455", false, null, false, null, false, null);
        persons.update(2, ownCpf, Role.STAFF);
        PersonUpdate stolen = new PersonUpdate(null, null, false, "carlos@email.com", false, null, false, null);
        assertDetail(ConflictException.class, DomainMessages.EMAIL_TAKEN, () -> persons.update(2, stolen, Role.STAFF));
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND,
                () -> persons.update(99, PersonUpdate.none(), Role.STAFF));
    }

    @Test
    void deleteIsBlockedByAnyRoleAndCascadesPhones() {
        for (int linked : new int[] {1, 5, 6}) {
            assertDetail(ConflictException.class, DomainMessages.PERSON_HAS_LINKS, () -> persons.delete(linked));
        }
        int id = plainPerson("Avulso");
        phones.create(id, "84990000000");
        persons.delete(id);
        assertFalse(people.exists(id));
        assertTrue(phonesRepo.findByPerson(id).isEmpty());
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> persons.delete(id));
    }

    // ---- phones (#8, #12–#15) ----

    @Test
    void phonesCrud() {
        phones.create(1, "84990000009");
        assertEquals(List.of("84990000009", "84991110001"),
                phones.listByPerson(1).stream().map(Phone::number).toList(), "ordered by number");
        assertEquals(1, phones.get(1, "84991110001").personId());

        assertEquals("84990000010", phones.update(1, "84990000009", "84990000010").number());
        assertFalse(phonesRepo.exists(1, "84990000009"));
        assertEquals("84991110001", phones.update(1, "84991110001", null).number(), "not sent: kept");

        phones.delete(1, "84990000010");
        assertEquals(1, phones.listByPerson(1).size());
    }

    @Test
    void phoneErrors() {
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> phones.listByPerson(99));
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> phones.create(99, "1"));
        assertDetail(ConflictException.class, DomainMessages.PHONE_TAKEN, () -> phones.create(1, "84991110001"));
        assertDetail(NotFoundException.class, DomainMessages.PHONE_NOT_FOUND, () -> phones.get(1, "000"));
        assertDetail(NotFoundException.class, DomainMessages.PHONE_NOT_FOUND, () -> phones.update(1, "000", "111"));
        assertDetail(NotFoundException.class, DomainMessages.PHONE_NOT_FOUND, () -> phones.delete(1, "000"));
        phones.create(1, "84990000009");
        assertDetail(ConflictException.class, DomainMessages.PHONE_TAKEN,
                () -> phones.update(1, "84990000009", "84991110001"));
        assertTrue(phones.create(2, "84991110001").number().equals("84991110001"), "same number, other person");
    }

    // ---- customers (#16–#20) ----

    @Test
    void customersCarryTheirBalance() {
        List<CustomerView> all = customers.list();
        assertEquals(List.of(1, 2, 3, 4), all.stream().map(v -> v.customer().id()).toList());
        assertEquals(List.of(5L, 7L, 4L, 0L), all.stream().map(CustomerView::pointsBalance).toList());
        assertEquals("Cliente mensal", customers.get(1).customer().notes());
        assertDetail(NotFoundException.class, DomainMessages.CLIENT_NOT_FOUND, () -> customers.get(99));
    }

    @Test
    void createCustomer() {
        Customer c = customers.create(6, "Degrade", null);
        assertEquals(6, c.id());
        assertEquals(0, customers.get(6).pointsBalance());
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> customers.create(99, null, null));
        assertDetail(ConflictException.class, DomainMessages.ALREADY_CLIENT, () -> customers.create(1, null, null));
    }

    @Test
    void createCompleteKeepsPreferencesAndNotes() {
        CustomerPersonView v = customers.createComplete(data("Novo", "123", "novo@email.com", false),
                "Barba cheia", "Alergia a talco", Role.STAFF);
        assertEquals(v.person().id(), v.customer().id());
        Customer stored = customersRepo.findById(v.customer().id());
        assertEquals("Barba cheia", stored.preferences(), "N4: no longer dropped");
        assertEquals("Alergia a talco", stored.notes());
        assertDetail(ConflictException.class, DomainMessages.CPF_TAKEN,
                () -> customers.createComplete(data("Y", "123", null, false), null, null, Role.STAFF));
        assertDetail(ForbiddenException.class, DomainMessages.ADMIN_ONLY,
                () -> customers.createComplete(data("Y", null, null, true), null, null, Role.STAFF));
    }

    @Test
    void deleteCustomerOnlyWithoutHistory() {
        for (int linked : new int[] {1, 2, 3, 4}) {
            assertDetail(ConflictException.class, DomainMessages.CLIENT_HAS_LINKS, () -> customers.delete(linked));
        }
        customers.create(8, null, null);
        customers.delete(8);
        assertFalse(customersRepo.exists(8));
        assertTrue(people.exists(8), "the person stays");
        assertDetail(NotFoundException.class, DomainMessages.CLIENT_NOT_FOUND, () -> customers.delete(8));
    }

    // ---- cashiers (#23–#26) ----

    @Test
    void cashiersCrud() {
        assertEquals(List.of(5), cashiers.list().stream().map(Cashier::id).toList());
        assertEquals(5, cashiers.get(5).id());
        assertDetail(NotFoundException.class, DomainMessages.CASHIER_NOT_FOUND, () -> cashiers.get(1));

        assertEquals(2, cashiers.create(2).id());
        assertEquals(Role.STAFF, auth.roleOf(2), "a cashier is staff");
        assertDetail(ConflictException.class, DomainMessages.ALREADY_CASHIER, () -> cashiers.create(2));
        assertDetail(NotFoundException.class, DomainMessages.PERSON_NOT_FOUND, () -> cashiers.create(99));

        cashiers.delete(2);
        assertFalse(cashiersRepo.exists(2));
        assertDetail(ConflictException.class, DomainMessages.CASHIER_HAS_SALES, () -> cashiers.delete(5));
        assertDetail(NotFoundException.class, DomainMessages.CASHIER_NOT_FOUND, () -> cashiers.delete(2));
    }
}
