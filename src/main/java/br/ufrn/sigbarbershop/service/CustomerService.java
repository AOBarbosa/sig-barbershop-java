package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.AccessPolicy;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.ForbiddenException;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.UnauthorizedException;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.util.ArrayList;
import java.util.List;

/**
 * Customers (routes #16–#20). Listings carry the points balance ({@code saldo_pontos}).
 * {@code POST /clientes/completo} stores {@code preferencias} and {@code observacoes} (finding N4:
 * the original dropped them silently). The points routes (#21, #22) belong to {@code PointsService}
 * (#28).
 */
public final class CustomerService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ PersonRepository people;
    private final /*@ spec_public @*/ AppointmentRepository appointments;
    private final /*@ spec_public @*/ SaleRepository sales;
    private final /*@ spec_public @*/ PointsMovementRepository points;

    public CustomerService(TransactionRunner tx, CustomerRepository customers, PersonRepository people,
                           AppointmentRepository appointments, SaleRepository sales,
                           PointsMovementRepository points) {
        this.tx = tx;
        this.customers = customers;
        this.people = people;
        this.appointments = appointments;
        this.sales = sales;
        this.points = points;
    }

    /** {@code GET /clientes}: ordered by id, with balance. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<CustomerView> list() {
        return tx.inTransaction(() -> {
            List<CustomerView> out = new ArrayList<>();
            for (Customer c : customers.findAll()) {
                out.add(view(c));
            }
            return out;
        });
    }

    /** {@code GET /clientes/{id}}; 404 "Cliente nao encontrado". */
    //@ public normal_behavior
    //@   requires customers.exists(id);
    //@   ensures \result.customer().id() == id && \result.pointsBalance() >= 0;
    //@ also
    //@ public exceptional_behavior
    //@   requires !customers.exists(id);
    //@   signals_only NotFoundException;
    public CustomerView get(int id) {
        return tx.inTransaction(() -> view(require(id)));
    }

    /** {@code POST /clientes}: 404 "Pessoa nao encontrada"; 409 "Pessoa ja esta cadastrada como cliente". */
    //@ public normal_behavior
    //@   requires people.exists(personId) && !customers.exists(personId);
    //@   ensures \result.id() == personId && customers.exists(personId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !people.exists(personId);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires people.exists(personId) && customers.exists(personId);
    //@   signals_only ConflictException;
    public Customer create(int personId, /*@ nullable @*/ String preferences, /*@ nullable @*/ String notes) {
        return tx.inTransaction(() -> {
            if (!people.exists(personId)) {
                throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
            }
            if (customers.exists(personId)) {
                throw new ConflictException(DomainMessages.ALREADY_CLIENT);
            }
            Customer customer = new Customer(personId, preferences, notes);
            customers.save(customer);
            return customer;
        });
    }

    /**
     * {@code POST /clientes/completo}: new person + customer in one transaction; 403 if
     * {@code admin=true} and the actor is not admin (P1); 409 CPF / e-mail. Stores the preferences
     * and notes (N4).
     */
    //@ public behavior
    //@   requires data != null && actor != null;
    //@   ensures \result.person().id() > 0 && \result.customer().id() == \result.person().id();
    //@   ensures customers.exists(\result.customer().id());
    //@   signals_only ForbiddenException, UnauthorizedException, ConflictException;
    public CustomerPersonView createComplete(PersonData data, /*@ nullable @*/ String preferences,
                                             /*@ nullable @*/ String notes, Role actor) {
        return tx.inTransaction(() -> {
            AccessPolicy.requireAdminToTouchAdminFlag(actor, data.admin());
            PersonRules.requireUnique(people, data.cpf(), data.email(), 0);
            Person person = PersonRules.newPerson(data);
            people.save(person);
            Customer customer = new Customer(person.id(), preferences, notes);
            customers.save(customer);
            return new CustomerPersonView(customer, person);
        });
    }

    /**
     * {@code DELETE /clientes/{id}}: 404; 409 "Cliente possui atendimentos, vendas ou historico de
     * pontos"; otherwise removes the customer role (the person stays).
     */
    //@ public normal_behavior
    //@   requires customers.exists(id) && !appointments.existsByClient(id) && !sales.existsByClient(id)
    //@            && !points.existsByClient(id);
    //@   ensures !customers.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !customers.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires customers.exists(id) && (appointments.existsByClient(id) || sales.existsByClient(id)
    //@            || points.existsByClient(id));
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (appointments.existsByClient(id) || sales.existsByClient(id) || points.existsByClient(id)) {
                throw new ConflictException(DomainMessages.CLIENT_HAS_LINKS);
            }
            customers.delete(id);
            return null;
        });
    }

    private CustomerView view(Customer customer) {
        List<PointsMovement> movements = points.findByClient(customer.id());
        long balance = PointsLedger.of(movements.toArray(new PointsMovement[0])).balance();
        return new CustomerView(customer, balance);
    }

    private Customer require(int id) {
        Customer customer = customers.findById(id);
        if (customer == null) {
            throw new NotFoundException(DomainMessages.CLIENT_NOT_FOUND);
        }
        return customer;
    }
}
