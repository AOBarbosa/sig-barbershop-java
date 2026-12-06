package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ProdutoCreate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ProdutoUpdate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ServicoCreate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ServicoUpdate;
import br.ufrn.sigbarbershop.service.ProductService;
import br.ufrn.sigbarbershop.service.ServiceOfferingService;

/**
 * Services and products with their price histories (routes #40–#51). As in the original
 * ({@code servico_router.py}, {@code produto_router.py}): reads are public, writes need staff
 * (403 "Acesso restrito a funcionarios"); the product cost price is shown only to admins on reads
 * and always on the create/update answers.
 */
public final class CatalogRoutes {

    private final ServiceOfferingService services;
    private final ProductService products;
    private final Access access;

    public CatalogRoutes(ServiceOfferingService services, ProductService products, Access access) {
        this.services = services;
        this.products = products;
        this.access = access;
    }

    public void register(Router router) {
        registerServices(router);
        registerProducts(router);
    }

    private void registerServices(Router router) {
        router.add("GET", "/servicos", req -> Response.ok(Views.list(services.list(), Views::service)));
        router.add("GET", "/servicos/{id}", req -> Response.ok(Views.service(services.get(req.intParam("id")))));
        router.add("GET", "/servicos/{id}/historico", req -> {
            int id = req.intParam("id");
            return Response.ok(Views.list(services.history(id), e -> Views.serviceHistory(id, e)));
        });
        router.add("POST", "/servicos", req -> {
            access.staff(req);
            ServicoCreate s = ServicoCreate.from(req.jsonBody());
            return Response.created(Views.service(
                    services.create(s.nome(), s.ativo(), s.preco(), s.duracaoEmMinutos(), s.pontosGerados())));
        });
        router.add("PUT", "/servicos/{id}", req -> {
            access.staff(req);
            int id = req.intParam("id");
            ServicoUpdate s = ServicoUpdate.from(req.jsonBody());
            return Response.ok(Views.service(services.update(id, s.toCommand())));
        });
        router.add("DELETE", "/servicos/{id}", req -> {
            access.staff(req);
            services.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerProducts(Router router) {
        router.add("GET", "/produtos", req -> {
            boolean admin = access.optionalRole(req) == Role.ADMIN;
            return Response.ok(Views.list(products.list(), p -> Views.product(p, admin)));
        });
        router.add("GET", "/produtos/{id}", req -> {
            boolean admin = access.optionalRole(req) == Role.ADMIN;
            return Response.ok(Views.product(products.get(req.intParam("id")), admin));
        });
        router.add("GET", "/produtos/{id}/historico", req -> {
            boolean admin = access.optionalRole(req) == Role.ADMIN;
            int id = req.intParam("id");
            return Response.ok(Views.list(products.history(id), e -> Views.productHistory(id, e, admin)));
        });
        router.add("POST", "/produtos", req -> {
            access.staff(req);
            ProdutoCreate p = ProdutoCreate.from(req.jsonBody());
            return Response.created(Views.product(products.create(p.nome(), p.categoria(), p.ativo(),
                    p.precoVenda(), p.precoCusto(), p.pontosGerados()), true));
        });
        router.add("PUT", "/produtos/{id}", req -> {
            access.staff(req);
            int id = req.intParam("id");
            ProdutoUpdate p = ProdutoUpdate.from(req.jsonBody());
            return Response.ok(Views.product(products.update(id, p.toCommand()), true));
        });
        router.add("DELETE", "/produtos/{id}", req -> {
            access.staff(req);
            products.delete(req.intParam("id"));
            return Response.noContent();
        });
    }
}
