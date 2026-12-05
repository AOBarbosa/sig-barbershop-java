package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.http.Authenticator.CurrentUser;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.CaixaCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.ClienteCompletoCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.ClienteCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaUpdate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.TelefoneCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.TelefoneUpdate;
import br.ufrn.sigbarbershop.service.CashierService;
import br.ufrn.sigbarbershop.service.CustomerPersonView;
import br.ufrn.sigbarbershop.service.CustomerService;
import br.ufrn.sigbarbershop.service.PersonService;
import br.ufrn.sigbarbershop.service.PersonUpdate;
import br.ufrn.sigbarbershop.service.PhoneService;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * People, phones, customers and cashiers (routes #6–#20, #23–#26). Access as in MIGRATION_PLAN §4.2:
 * <ul>
 *   <li>{@code GET /pessoas*}: open, filtered and masked by role (fix P1, in {@code PersonService});</li>
 *   <li>writing people and listing a person's phones: staff (P1); {@code admin} only by admins;</li>
 *   <li>phones and customers: staff; cashiers: reading by staff (finding N1, so the staff's sale
 *       form works), writing by admins.</li>
 * </ul>
 * The points routes of customers (#21, #22) belong to the loyalty module.
 */
public final class PeopleRoutes {

    private final PersonService people;
    private final PhoneService phones;
    private final CustomerService customers;
    private final CashierService cashiers;
    private final Access access;

    public PeopleRoutes(PersonService people, PhoneService phones, CustomerService customers,
                        CashierService cashiers, Access access) {
        this.people = people;
        this.phones = phones;
        this.customers = customers;
        this.cashiers = cashiers;
        this.access = access;
    }

    public void register(Router router) {
        registerPeople(router);
        registerPhones(router);
        registerCustomers(router);
        registerCashiers(router);
    }

    private void registerPeople(Router router) {
        router.add("GET", "/pessoas", req ->
                Response.ok(Views.list(people.list(access.optionalRole(req)), Views::person)));
        router.add("GET", "/pessoas/{id}", req ->
                Response.ok(Views.person(people.get(req.intParam("id"), access.optionalRole(req)))));
        router.add("GET", "/pessoas/{id}/telefones", req -> {
            access.staff(req);
            return Response.ok(Views.list(phones.listByPerson(req.intParam("id")), Views::phone));
        });
        router.add("POST", "/pessoas", req -> {
            CurrentUser user = access.staff(req);
            PessoaCreate body = PessoaCreate.from(req.jsonBody());
            return Response.created(Views.person(people.create(Params.person(body.pessoa()), user.role())));
        });
        router.add("PUT", "/pessoas/{id}", req -> {
            CurrentUser user = access.staff(req);
            int id = req.intParam("id");
            PessoaUpdate body = PessoaUpdate.from(req.jsonBody());
            return Response.ok(Views.person(people.update(id, personUpdate(body), user.role())));
        });
        router.add("DELETE", "/pessoas/{id}", req -> {
            access.staff(req);
            people.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerPhones(Router router) {
        router.add("GET", "/telefones/{pessoa_id}/{telefone}", req -> {
            access.staff(req);
            return Response.ok(Views.phone(phones.get(req.intParam("pessoa_id"), number(req.path()))));
        });
        router.add("POST", "/telefones", req -> {
            access.staff(req);
            TelefoneCreate body = TelefoneCreate.from(req.jsonBody());
            return Response.created(Views.phone(phones.create(body.pessoaId(), body.telefone())));
        });
        router.add("PUT", "/telefones/{pessoa_id}/{telefone}", req -> {
            access.staff(req);
            int personId = req.intParam("pessoa_id");
            TelefoneUpdate body = TelefoneUpdate.from(req.jsonBody());
            Phone phone = phones.update(personId, number(req.path()), body.telefone().value());
            return Response.ok(Views.phone(phone));
        });
        router.add("DELETE", "/telefones/{pessoa_id}/{telefone}", req -> {
            access.staff(req);
            phones.delete(req.intParam("pessoa_id"), number(req.path()));
            return Response.noContent();
        });
    }

    private void registerCustomers(Router router) {
        router.add("GET", "/clientes", req -> {
            access.staff(req);
            return Response.ok(Views.list(customers.list(), Views::customer));
        });
        router.add("GET", "/clientes/{id}", req -> {
            access.staff(req);
            return Response.ok(Views.customer(customers.get(req.intParam("id"))));
        });
        router.add("POST", "/clientes", req -> {
            access.staff(req);
            ClienteCreate body = ClienteCreate.from(req.jsonBody());
            Customer c = customers.create(body.pessoaId(), body.preferencias(), body.observacoes());
            return Response.created(Views.customer(c, 0));
        });
        router.add("POST", "/clientes/completo", req -> {
            CurrentUser user = access.staff(req);
            ClienteCompletoCreate body = ClienteCompletoCreate.from(req.jsonBody());
            CustomerPersonView v = customers.createComplete(Params.person(body.pessoa()), body.preferencias(),
                    body.observacoes(), user.role());
            return Response.created(Views.pair("cliente", Views.customer(v.customer(), 0), v.person()));
        });
        router.add("DELETE", "/clientes/{id}", req -> {
            access.staff(req);
            customers.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerCashiers(Router router) {
        router.add("GET", "/caixas", req -> {
            access.staff(req);
            return Response.ok(Views.list(cashiers.list(), Views::cashier));
        });
        router.add("GET", "/caixas/{id}", req -> {
            access.staff(req);
            return Response.ok(Views.cashier(cashiers.get(req.intParam("id"))));
        });
        router.add("POST", "/caixas", req -> {
            access.admin(req);
            CaixaCreate body = CaixaCreate.from(req.jsonBody());
            return Response.created(Views.cashier(cashiers.create(body.pessoaId())));
        });
        router.add("DELETE", "/caixas/{id}", req -> {
            access.admin(req);
            cashiers.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    /** {@code PessoaUpdate} (tri-state) → service command. */
    static PersonUpdate personUpdate(PessoaUpdate b) {
        return new PersonUpdate(
                b.nome().value(),
                b.cpf().value(), b.cpf().isNull(),
                b.email().value(), b.email().isNull(),
                b.dataNascimento().value(), b.dataNascimento().isNull(),
                b.admin().value());
    }

    /** The phone number of {@code /telefones/{pessoa_id}/{telefone}}, URL-decoded (it may have "+" or spaces). */
    private static String number(String path) {
        String trimmed = path.replaceAll("/+$", "");
        String raw = trimmed.substring(trimmed.lastIndexOf('/') + 1);
        return URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
