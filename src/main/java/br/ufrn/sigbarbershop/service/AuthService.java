package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.ForbiddenException;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.RoleResolver;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;

/**
 * Login, client registration and the current user (routes #2, #3, #5; MIGRATION_PLAN §7). The role
 * is derived from the database on every call (admin &gt; barber or cashier &gt; client; none: 403
 * "Pessoa sem papel de acesso definido"). Issuing the token and the cookie is the HTTP layer's job
 * ({@code JwtCodec}, {@code SessionCookie}); {@link #roleOf} is the {@code Authenticator.RoleLookup}.
 */
public final class AuthService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ PersonRepository people;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ BarberRepository barbers;
    private final /*@ spec_public @*/ CashierRepository cashiers;
    private final /*@ spec_public @*/ PasswordHasher hasher;

    public AuthService(TransactionRunner tx, PersonRepository people, CustomerRepository customers,
                       BarberRepository barbers, CashierRepository cashiers, PasswordHasher hasher) {
        this.tx = tx;
        this.people = people;
        this.customers = customers;
        this.barbers = barbers;
        this.cashiers = cashiers;
        this.hasher = hasher;
    }

    /**
     * {@code POST /auth/login}. Unknown e-mail, person without password or wrong password: the same
     * 401 "Email ou senha invalidos" (no hint of which). Valid credentials without a role: 403.
     */
    //@ public behavior
    //@   requires email != null && password != null;
    //@   ensures \result.person().email().equals(email);
    //@   signals_only UnauthorizedException, ForbiddenException;
    public AuthenticatedUser login(String email, String password) {
        return tx.inTransaction(() -> {
            Person person = people.findByEmail(email);
            String hash = person == null ? null : people.passwordHash(person.id());
            if (person == null || !hasher.verify(hash, password)) {
                throw new UnauthorizedException(DomainMessages.INVALID_CREDENTIALS);
            }
            return new AuthenticatedUser(person, derive(person));
        });
    }

    /**
     * {@code POST /auth/registrar-cliente}: new person (never admin) with password and the client
     * role, in one transaction. 409 "CPF ja cadastrado" / "Email ja cadastrado".
     */
    //@ public behavior
    //@   requires data != null && password != null;
    //@   ensures \result.role() == Role.CLIENT && \result.person().id() > 0 && !\result.person().admin();
    //@   ensures customers.exists(\result.person().id());
    //@   signals_only ConflictException;
    public AuthenticatedUser registerClient(PersonData data, String password, /*@ nullable @*/ String preferences,
                                            /*@ nullable @*/ String notes) {
        return tx.inTransaction(() -> {
            PersonRules.requireUnique(people, data.cpf(), data.email(), 0);
            Person person = new Person(data.name(), data.cpf(), data.email(), data.birthDate(), false);
            people.save(person);
            people.setPasswordHash(person.id(), hasher.hash(password));
            customers.save(new Customer(person.id(), preferences, notes));
            return new AuthenticatedUser(person, Role.CLIENT);
        });
    }

    /** {@code GET /auth/me}: 401 "Usuario nao encontrado" when the person was deleted; 403 without role. */
    //@ public behavior
    //@   ensures \result.person().id() == personId;
    //@   signals_only UnauthorizedException, ForbiddenException;
    //@   signals (UnauthorizedException e) !people.exists(personId);
    public AuthenticatedUser currentUser(int personId) {
        return tx.inTransaction(() -> {
            Person person = people.findById(personId);
            if (person == null) {
                throw new UnauthorizedException(DomainMessages.USER_NOT_FOUND);
            }
            return new AuthenticatedUser(person, derive(person));
        });
    }

    /**
     * Current role of {@code personId}, or {@code null} when the person does not exist; 403 when it
     * exists without any role. Contract of {@code Authenticator.RoleLookup}.
     */
    //@ public behavior
    //@   ensures \result == null <==> !people.exists(personId);
    //@   signals_only ForbiddenException;
    public /*@ nullable @*/ Role roleOf(int personId) {
        return tx.<Role>inTransaction(() -> {
            Person person = people.findById(personId);
            return person == null ? null : derive(person);
        });
    }

    private Role derive(Person person) {
        int id = person.id();
        return RoleResolver.resolve(person.admin(), barbers.exists(id), cashiers.exists(id), customers.exists(id));
    }
}
