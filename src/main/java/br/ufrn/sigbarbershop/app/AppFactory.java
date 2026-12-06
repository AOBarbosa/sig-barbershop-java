package br.ufrn.sigbarbershop.app;

import br.ufrn.sigbarbershop.http.ApiServer;
import br.ufrn.sigbarbershop.http.Authenticator;
import br.ufrn.sigbarbershop.http.JwtCodec;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.routes.Access;
import br.ufrn.sigbarbershop.http.routes.AuthRoutes;
import br.ufrn.sigbarbershop.http.routes.CatalogRoutes;
import br.ufrn.sigbarbershop.http.routes.LoyaltyRoutes;
import br.ufrn.sigbarbershop.http.routes.PeopleRoutes;
import br.ufrn.sigbarbershop.http.routes.SalesRoutes;
import br.ufrn.sigbarbershop.http.routes.ScheduleRoutes;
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
import br.ufrn.sigbarbershop.repository.jdbc.JdbcAggregateRepositories;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcAvailabilityRepository;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcCatalogRepositories;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcLoyaltyRepositories;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcPersonRepository;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcPhoneRepository;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcRoleRepositories;
import br.ufrn.sigbarbershop.repository.jdbc.JdbcTransactionRunner;
import br.ufrn.sigbarbershop.repository.jdbc.SimpleConnectionPool;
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
import br.ufrn.sigbarbershop.service.AppointmentService;
import br.ufrn.sigbarbershop.service.AuthService;
import br.ufrn.sigbarbershop.service.AvailabilityService;
import br.ufrn.sigbarbershop.service.BarberService;
import br.ufrn.sigbarbershop.service.CashierService;
import br.ufrn.sigbarbershop.service.CustomerService;
import br.ufrn.sigbarbershop.service.LoyaltyRuleService;
import br.ufrn.sigbarbershop.service.PasswordHasher;
import br.ufrn.sigbarbershop.service.PersonService;
import br.ufrn.sigbarbershop.service.PhoneService;
import br.ufrn.sigbarbershop.service.PointsService;
import br.ufrn.sigbarbershop.service.ProductService;
import br.ufrn.sigbarbershop.service.SaleService;
import br.ufrn.sigbarbershop.service.TransactionRunner;
import br.ufrn.sigbarbershop.service.ServiceOfferingService;
import java.io.IOException;
import java.sql.DriverManager;
import java.time.Clock;
import java.util.List;

/**
 * Builds the whole application by hand (constructors only, no reflection): repositories selected by
 * {@code REPOSITORY}, the transaction runner, the services, authentication and the routes.
 *
 * <p>{@code REPOSITORY=memory} loads the data of {@code db/seed.sql} with {@link SeedLoader};
 * {@code REPOSITORY=mysql} uses the JDBC repositories over a {@link SimpleConnectionPool} of
 * {@code DB_*} (the database is created by {@code db/schema.sql} and {@code db/seed.sql}).
 */
public final class AppFactory {

    /** Worker threads of the HTTP server. */
    static final int HTTP_THREADS = 16;

    /** Every service of the application (also used by tests and by the route modules). */
    public record Services(AuthService auth, PersonService people, PhoneService phones, CustomerService customers,
                           CashierService cashiers, BarberService barbers, AvailabilityService availabilities,
                           AppointmentService appointments, ServiceOfferingService serviceOfferings,
                           ProductService products, SaleService sales, LoyaltyRuleService loyaltyRules,
                           PointsService points) {
    }

    /** The assembled application: the server (not started) and its services. */
    public record App(ApiServer server, Services services, Router router) {
    }

    private AppFactory() {
    }

    /** Builds the application for {@code config}, with the clock in {@code APP_TIMEZONE}. */
    public static App create(Config config) throws IOException {
        return create(config, Clock.system(config.timezone()), config.apiPort());
    }

    /** {@code port == 0} picks a free port (tests). */
    public static App create(Config config, Clock clock, int port) throws IOException {
        PasswordHasher hasher = new Pbkdf2PasswordHasher(config.pbkdf2Iterations());
        Services services = config.repository() == Config.RepositoryType.MYSQL
                ? mysql(config, hasher, clock)
                : inMemory(hasher, clock);

        JwtCodec jwt = new JwtCodec(config.jwtSecret(), config.jwtExpireMinutes(), clock);
        Access access = new Access(new Authenticator(jwt, services.auth()::roleOf));
        Router router = new Router();
        new AuthRoutes(services.auth(), jwt, access).register(router);
        new PeopleRoutes(services.people(), services.phones(), services.customers(), services.cashiers(), access)
                .register(router);
        new ScheduleRoutes(services.barbers(), services.availabilities(), services.appointments(), access)
                .register(router);
        new CatalogRoutes(services.serviceOfferings(), services.products(), access).register(router);
        new SalesRoutes(services.sales(), access).register(router);
        new LoyaltyRoutes(services.loyaltyRules(), services.points(), access).register(router);

        ApiServer server = new ApiServer(port, config.frontendUrl(), router, HTTP_THREADS);
        return new App(server, services, router);
    }

    /** In-memory repositories with the seed loaded, and every service over them. */
    static Services inMemory(PasswordHasher hasher, Clock clock) {
        InMemoryPersonRepository people = new InMemoryPersonRepository();
        InMemoryPhoneRepository phones = new InMemoryPhoneRepository();
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        InMemoryCashierRepository cashiers = new InMemoryCashierRepository();
        InMemoryBarberRepository barbers = new InMemoryBarberRepository();
        InMemoryAvailabilityRepository availabilities = new InMemoryAvailabilityRepository();
        InMemoryServiceOfferingRepository services = new InMemoryServiceOfferingRepository();
        InMemoryProductRepository products = new InMemoryProductRepository();
        InMemoryAppointmentRepository appointments = new InMemoryAppointmentRepository();
        InMemorySaleRepository sales = new InMemorySaleRepository();
        InMemoryLoyaltyRuleRepository rules = new InMemoryLoyaltyRuleRepository();
        InMemoryPointsMovementRepository points = new InMemoryPointsMovementRepository();
        InMemoryTransactionRunner tx = new InMemoryTransactionRunner(List.of(people, phones, customers, cashiers,
                barbers, availabilities, services, products, appointments, sales, rules, points));

        tx.<Void>inTransaction(() -> {
            new SeedLoader(people, phones, customers, cashiers, barbers, availabilities, services, products,
                    appointments, sales, rules, points, hasher).load();
            return null;
        });

        return services(tx, people, phones, customers, cashiers, barbers, availabilities, services, products,
                appointments, sales, rules, points, hasher, clock);
    }

    /** JDBC repositories over MySQL ({@code DB_HOST}, {@code DB_PORT}, {@code DB_NAME}, {@code DB_USER}, {@code DB_PASSWORD}). */
    static Services mysql(Config config, PasswordHasher hasher, Clock clock) {
        String url = "jdbc:mysql://" + config.dbHost() + ":" + config.dbPort() + "/" + config.dbName()
                + "?useUnicode=true&characterEncoding=UTF-8&allowPublicKeyRetrieval=true&useSSL=false";
        SimpleConnectionPool pool = new SimpleConnectionPool(
                () -> DriverManager.getConnection(url, config.dbUser(), config.dbPassword()));
        JdbcTransactionRunner tx = new JdbcTransactionRunner(pool);
        return services(tx, new JdbcPersonRepository(tx), new JdbcPhoneRepository(tx),
                new JdbcRoleRepositories.Customers(tx), new JdbcRoleRepositories.Cashiers(tx),
                new JdbcRoleRepositories.Barbers(tx), new JdbcAvailabilityRepository(tx),
                new JdbcCatalogRepositories.Services(tx), new JdbcCatalogRepositories.Products(tx),
                new JdbcAggregateRepositories.Appointments(tx), new JdbcAggregateRepositories.Sales(tx),
                new JdbcLoyaltyRepositories.Rules(tx), new JdbcLoyaltyRepositories.Movements(tx), hasher, clock);
    }

    /** Every service over the given repositories (the same wiring for memory and MySQL). */
    private static Services services(TransactionRunner tx, PersonRepository people, PhoneRepository phones,
                                     CustomerRepository customers, CashierRepository cashiers,
                                     BarberRepository barbers, AvailabilityRepository availabilities,
                                     ServiceOfferingRepository services, ProductRepository products,
                                     AppointmentRepository appointments, SaleRepository sales,
                                     LoyaltyRuleRepository rules, PointsMovementRepository points,
                                     PasswordHasher hasher, Clock clock) {
        return new Services(
                new AuthService(tx, people, customers, barbers, cashiers, hasher),
                new PersonService(tx, people, phones, customers, barbers, cashiers),
                new PhoneService(tx, phones, people),
                new CustomerService(tx, customers, people, appointments, sales, points),
                new CashierService(tx, cashiers, people, sales),
                new BarberService(tx, barbers, people, availabilities, appointments),
                new AvailabilityService(tx, availabilities, barbers, appointments),
                new AppointmentService(tx, appointments, customers, barbers, availabilities, services, rules, points,
                        clock),
                new ServiceOfferingService(tx, services, appointments, rules, clock),
                new ProductService(tx, products, sales, rules, clock),
                new SaleService(tx, sales, customers, cashiers, products, rules, points, clock),
                new LoyaltyRuleService(tx, rules, services, products, points),
                new PointsService(tx, customers, points, rules, sales, appointments, clock));
    }
}
