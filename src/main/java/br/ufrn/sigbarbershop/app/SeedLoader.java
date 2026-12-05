package br.ufrn.sigbarbershop.app;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import br.ufrn.sigbarbershop.service.PasswordHasher;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads the data of {@code db/seed.sql} into <b>empty</b> repositories (the in-memory ones at
 * startup, {@code REPOSITORY=memory}): same ids and values, with the three test passwords hashed by
 * the {@link PasswordHasher} (PBKDF2) instead of bcrypt.
 *
 * <p>Rows are inserted in id order through the normal domain API (status transitions, lines added
 * while open), so the auto-increment of the repositories gives the ids of the seed; each id is
 * checked and a mismatch (non-empty repository) aborts with {@link IllegalStateException}. Seed
 * inconsistencies are kept on purpose (MIGRATION_PLAN §2): sale 3 sells product 4 but its points use
 * rule 7 (product 3), and the concluded appointments have no points.
 */
public final class SeedLoader {

    /** Test credentials of the seed: person id → plain password (also in the README). */
    public static final Map<Integer, String> PASSWORDS = seedPasswords();

    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);

    private final PersonRepository people;
    private final PhoneRepository phones;
    private final CustomerRepository customers;
    private final CashierRepository cashiers;
    private final BarberRepository barbers;
    private final AvailabilityRepository availabilities;
    private final ServiceOfferingRepository services;
    private final ProductRepository products;
    private final AppointmentRepository appointments;
    private final SaleRepository sales;
    private final LoyaltyRuleRepository rules;
    private final PointsMovementRepository points;
    private final PasswordHasher hasher;

    public SeedLoader(PersonRepository people, PhoneRepository phones, CustomerRepository customers,
                      CashierRepository cashiers, BarberRepository barbers, AvailabilityRepository availabilities,
                      ServiceOfferingRepository services, ProductRepository products,
                      AppointmentRepository appointments, SaleRepository sales, LoyaltyRuleRepository rules,
                      PointsMovementRepository points, PasswordHasher hasher) {
        this.people = people;
        this.phones = phones;
        this.customers = customers;
        this.cashiers = cashiers;
        this.barbers = barbers;
        this.availabilities = availabilities;
        this.services = services;
        this.products = products;
        this.appointments = appointments;
        this.sales = sales;
        this.rules = rules;
        this.points = points;
        this.hasher = hasher;
    }

    /** Inserts the whole seed. The caller runs it in a transaction (all or nothing). */
    public void load() {
        loadPeople();
        loadRoles();
        loadAvailabilities();
        loadCatalog();
        loadAppointments();
        loadSales();
        loadLoyalty();
    }

    private void loadPeople() {
        person(1, "Carlos Mendes", "11122233344", "carlos@email.com", "1990-03-15", false);
        person(2, "Ana Lima", "22233344455", "ana@email.com", "1985-07-22", false);
        person(3, "Pedro Souza", "33344455566", "pedro@email.com", "1992-11-08", false);
        person(4, "Juliana Costa", "44455566677", "juliana@email.com", "1988-05-30", false);
        person(5, "Roberto Alves", "55566677788", "roberto@email.com", "1995-01-17", true);
        person(6, "Fernanda Nunes", "66677788899", "fernanda@email.com", "1993-09-04", false);
        person(7, "Marcos Oliveira", "77788899900", "marcos@email.com", "1980-12-25", false);
        person(8, "Beatriz Santos", "88899900011", "beatriz@email.com", "1997-06-14", false);
        for (int id = 1; id <= 8; id++) {
            phones.save(new Phone(id, "8499111000" + id));
        }
    }

    private void loadRoles() {
        customers.save(new Customer(1, "Corte baixo", "Cliente mensal"));
        customers.save(new Customer(2, "Barba desenhada", null));
        customers.save(new Customer(3, "Corte social", null));
        customers.save(new Customer(4, null, "Prefere atendimento pela manha"));
        cashiers.save(new Cashier(5));
        barbers.save(new Barber(6, "Nanda", Percentage.ofHundredths(4000)));
        barbers.save(new Barber(7, "Marcos", Percentage.ofHundredths(4500)));
        barbers.save(new Barber(8, "Bia", Percentage.ofHundredths(3500)));
    }

    private void loadAvailabilities() {
        availability(1, 6, DayOfWeekPt.SEGUNDA, 8, 18);
        availability(2, 6, DayOfWeekPt.TERCA, 8, 18);
        availability(3, 6, DayOfWeekPt.QUARTA, 8, 18);
        availability(4, 7, DayOfWeekPt.SEGUNDA, 9, 17);
        availability(5, 7, DayOfWeekPt.SEXTA, 9, 17);
        availability(6, 8, DayOfWeekPt.SABADO, 8, 16);
    }

    private void loadCatalog() {
        service(1, "Corte simples", 2500, 30, 10);
        service(2, "Corte degrade", 4000, 45, 15);
        service(3, "Barba", 2000, 20, 8);
        service(4, "Corte + Barba", 5500, 60, 20);
        service(5, "Hidratacao", 3500, 40, 12);
        service(6, "Corte infantil", 2000, 25, 8);
        product(1, "Pomada modeladora", "Finalizador", 3500, 1800, 5);
        product(2, "Shampoo masculino", "Higiene", 2500, 1200, 3);
        product(3, "Oleo para barba", "Barba", 3000, 1400, 4);
        product(4, "Cera capilar", "Finalizador", 2800, 1300, 4);
    }

    private void loadAppointments() {
        appointment(1, 1, 6, at("2026-06-10T09:00"), at("2026-06-10T09:45"), AppointmentStatus.CONCLUIDO, null, 2, 4000, 45);
        appointment(2, 2, 7, at("2026-06-10T10:00"), at("2026-06-10T11:00"), AppointmentStatus.CONCLUIDO, null, 4, 5500, 60);
        appointment(3, 3, 8, at("2026-06-11T14:00"), at("2026-06-11T14:20"), AppointmentStatus.CONCLUIDO, null, 3, 2000, 20);
        appointment(4, 4, 6, at("2026-06-15T08:00"), null, AppointmentStatus.CANCELADO, "Cliente cancelou", 0, 0, 0);
        appointment(5, 1, 7, at("2026-07-05T09:00"), null, AppointmentStatus.AGENDADO, null, 0, 0, 0);
    }

    private void loadSales() {
        Sale s1 = new Sale(1, 5, at("2026-06-10T09:50"), PaymentMethod.PIX, Money.zero());
        s1.addItem(1, 1, Money.ofCents(3500));
        saveSale(1, s1, SaleStatus.PAGA);
        Sale s2 = new Sale(2, 5, at("2026-06-10T11:05"), PaymentMethod.CARTAO_CREDITO, Money.zero());
        s2.addItem(2, 1, Money.ofCents(2500));
        s2.addItem(3, 1, Money.ofCents(3000));
        saveSale(2, s2, SaleStatus.PAGA);
        Sale s3 = new Sale(3, 5, at("2026-06-11T14:30"), PaymentMethod.DINHEIRO, Money.zero());
        s3.addItem(4, 1, Money.ofCents(2800));
        saveSale(3, s3, SaleStatus.PAGA);
        saveSale(4, new Sale(4, 5, at("2026-07-01T10:00"), PaymentMethod.OUTRO, Money.zero()), SaleStatus.ABERTA);
    }

    private void loadLoyalty() {
        rule(1, LoyaltyRule.forService(1, 10, 100, true));
        rule(2, LoyaltyRule.forService(2, 15, 150, true));
        rule(3, LoyaltyRule.forService(3, 8, 80, true));
        rule(4, LoyaltyRule.forService(4, 20, 200, true));
        rule(5, LoyaltyRule.forProduct(1, 5, 50, true));
        rule(6, LoyaltyRule.forProduct(2, 3, 30, true));
        rule(7, LoyaltyRule.forProduct(3, 4, 40, true));
        movement(1, 1, 5, 5, "2026-06-10T09:50");
        movement(2, 2, 6, 3, "2026-06-10T11:05");
        movement(2, 2, 7, 4, "2026-06-10T11:05");
        movement(3, 3, 7, 4, "2026-06-11T14:30");
    }

    // ---- helpers -----------------------------------------------------------------------------

    private void person(int id, String name, String cpf, String email, String birthDate, boolean admin) {
        Person p = new Person(name, cpf, email, LocalDate.parse(birthDate), admin);
        people.save(p);
        expectId("PESSOA", id, p.id());
        String password = PASSWORDS.get(id);
        if (password != null) {
            people.setPasswordHash(id, hasher.hash(password));
        }
    }

    private void availability(int id, int barberId, DayOfWeekPt day, int startHour, int endHour) {
        Availability a = Availability.of(barberId, day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0), true);
        availabilities.save(a);
        expectId("DISPONIBILIDADE", id, a.id());
    }

    private void service(int id, String name, long priceCents, int minutes, int earned) {
        ServiceOffering s = new ServiceOffering(name, true);
        services.save(s);
        expectId("SERVICO", id, s.id());
        PriceHistory<ServicePriceEntry> history = services.priceHistory(id);
        history.changePrice(ServicePriceEntry.opening(JAN_1, Money.ofCents(priceCents), minutes, earned));
        services.savePriceHistory(id, history);
    }

    private void product(int id, String name, String category, long saleCents, long costCents, int earned) {
        Product p = new Product(name, category, true);
        products.save(p);
        expectId("PRODUTO", id, p.id());
        PriceHistory<ProductPriceEntry> history = products.priceHistory(id);
        history.changePrice(ProductPriceEntry.opening(JAN_1, Money.ofCents(saleCents), Money.ofCents(costCents), earned));
        products.savePriceHistory(id, history);
    }

    /** {@code serviceId == 0}: no line. Status reached through the state machine. */
    private void appointment(int id, int clientId, int barberId, LocalDateTime start, /*@ nullable @*/ LocalDateTime end,
                             AppointmentStatus status, /*@ nullable @*/ String notes,
                             int serviceId, long chargedCents, int minutes) {
        Appointment a = new Appointment(clientId, barberId, start);
        a.setEnd(end);
        a.setNotes(notes);
        if (serviceId > 0) {
            a.addItem(serviceId, Money.ofCents(chargedCents), minutes);
        }
        if (status == AppointmentStatus.CONCLUIDO) {
            a.changeStatus(AppointmentStatus.EM_EXECUCAO);
        }
        if (status != AppointmentStatus.AGENDADO) {
            a.changeStatus(status);
        }
        appointments.save(a);
        expectId("ATENDIMENTO", id, a.id());
    }

    private void saveSale(int id, Sale sale, SaleStatus status) {
        if (status != SaleStatus.ABERTA) {
            sale.changeStatus(status);
        }
        sales.save(sale);
        expectId("VENDA", id, sale.id());
    }

    private void rule(int id, LoyaltyRule rule) {
        rules.save(rule);
        expectId("FIDELIDADE", id, rule.id());
    }

    private void movement(int clientId, int saleId, int ruleId, int amount, String when) {
        points.save(PointsMovement.forSale(clientId, saleId, ruleId, amount, MovementType.ACUMULA, at(when)));
    }

    private static LocalDateTime at(String isoMinutes) {
        return LocalDateTime.parse(isoMinutes);
    }

    private static void expectId(String table, int expected, int actual) {
        if (expected != actual) {
            throw new IllegalStateException("Seed " + table + ": expected id " + expected + " but got " + actual
                    + " (repositories must be empty)");
        }
    }

    private static Map<Integer, String> seedPasswords() {
        Map<Integer, String> m = new LinkedHashMap<>();
        m.put(1, "cliente123"); // carlos@email.com (cliente)
        m.put(5, "admin123"); // roberto@email.com (admin, also cashier)
        m.put(7, "func123"); // marcos@email.com (barber -> funcionario)
        return Map.copyOf(m);
    }
}
