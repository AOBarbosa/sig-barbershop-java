package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.AccessPolicy;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.http.Authenticator.CurrentUser;
import br.ufrn.sigbarbershop.http.Request;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.FidelidadeCreate;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.FidelidadeUpdate;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.ResgateCreate;
import br.ufrn.sigbarbershop.service.LoyaltyRuleService;
import br.ufrn.sigbarbershop.service.PointsService;

/**
 * Loyalty rules (routes #69–#73, staff only, as {@code fidelidade_router.py}) and the points of a
 * client (routes #21–#22: the client themself or staff, 403 "Acesso restrito ao proprio cliente ou
 * a funcionarios", checked before the 404, as {@code historico_pontos_router.py}).
 *
 * <p>New route (decision D3 = A): {@code POST /clientes/{id}/pontos/resgates} redeems the
 * {@code pontos_uso} of a rule on a sale or appointment of the client. Staff only: the redemption
 * is applied at the counter, like the sale it refers to.
 */
public final class LoyaltyRoutes {

    private final LoyaltyRuleService rules;
    private final PointsService points;
    private final Access access;

    public LoyaltyRoutes(LoyaltyRuleService rules, PointsService points, Access access) {
        this.rules = rules;
        this.points = points;
        this.access = access;
    }

    public void register(Router router) {
        registerRules(router);
        registerPoints(router);
    }

    private void registerRules(Router router) {
        router.add("GET", "/fidelidades", req -> {
            access.staff(req);
            return Response.ok(Views.list(rules.list(), Views::loyaltyRule));
        });
        router.add("GET", "/fidelidades/{id}", req -> {
            access.staff(req);
            return Response.ok(Views.loyaltyRule(rules.get(req.intParam("id"))));
        });
        router.add("POST", "/fidelidades", req -> {
            access.staff(req);
            FidelidadeCreate f = FidelidadeCreate.from(req.jsonBody());
            return Response.created(Views.loyaltyRule(
                    rules.create(f.servicoId(), f.produtoId(), f.pontosAcumulados(), f.pontosUso(), f.ativo())));
        });
        router.add("PUT", "/fidelidades/{id}", req -> {
            access.staff(req);
            int id = req.intParam("id");
            FidelidadeUpdate f = FidelidadeUpdate.from(req.jsonBody());
            return Response.ok(Views.loyaltyRule(rules.update(id, f.toCommand())));
        });
        router.add("DELETE", "/fidelidades/{id}", req -> {
            access.staff(req);
            rules.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerPoints(Router router) {
        router.add("GET", "/clientes/{id}/pontos", req -> {
            int id = ownClient(req);
            return Response.ok(Views.balance(id, points.balance(id)));
        });
        router.add("GET", "/clientes/{id}/pontos/historico", req -> {
            int id = ownClient(req);
            return Response.ok(Views.list(points.statement(id), Views::pointsEntry));
        });
        router.add("POST", "/clientes/{id}/pontos/resgates", req -> {
            access.staff(req);
            int id = req.intParam("id");
            ResgateCreate r = ResgateCreate.from(req.jsonBody());
            PointsMovement m = points.redeem(id, r.fidelidadeId(), r.vendaId(), r.atendimentoId());
            String origin = m.saleId() > 0 ? "Venda #" + m.saleId() : "Atendimento #" + m.appointmentId();
            return Response.created(Views.pointsEntry(m, "resgate", origin));
        });
    }

    /** The client id of the path, after checking the caller is that client or staff. */
    private int ownClient(Request req) {
        CurrentUser user = access.user(req);
        int id = req.intParam("id");
        AccessPolicy.requireOwnerOrStaff(user.role(), user.personId(), id);
        return id;
    }
}
