package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaProdutoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaStatusUpdate;
import br.ufrn.sigbarbershop.service.SaleService;

/**
 * Counter sales and their products (routes #61–#68). Every route needs staff, as the original
 * {@code venda_router.py} ({@code dependencies=[Depends(require_funcionario)]} on the router).
 */
public final class SalesRoutes {

    private final SaleService sales;
    private final Access access;

    public SalesRoutes(SaleService sales, Access access) {
        this.sales = sales;
        this.access = access;
    }

    public void register(Router router) {
        router.add("GET", "/vendas", req -> {
            access.staff(req);
            return Response.ok(Views.list(sales.list(), Views::sale));
        });
        router.add("GET", "/vendas/{id}", req -> {
            access.staff(req);
            return Response.ok(Views.sale(sales.get(req.intParam("id"))));
        });
        router.add("POST", "/vendas", req -> {
            access.staff(req);
            VendaCreate v = VendaCreate.from(req.jsonBody());
            return Response.created(Views.sale(
                    sales.create(v.clienteId(), v.caixaId(), v.dataHora(), v.formaPagamento(), v.desconto())));
        });
        router.add("PATCH", "/vendas/{id}/status", req -> {
            access.staff(req);
            int id = req.intParam("id");
            VendaStatusUpdate v = VendaStatusUpdate.from(req.jsonBody());
            return Response.ok(Views.sale(sales.changeStatus(id, v.status())));
        });
        router.add("DELETE", "/vendas/{id}", req -> {
            access.staff(req);
            sales.delete(req.intParam("id"));
            return Response.noContent();
        });
        router.add("GET", "/vendas/{id}/produtos", req -> {
            access.staff(req);
            int id = req.intParam("id");
            return Response.ok(Views.list(sales.items(id), item -> Views.saleItem(id, item)));
        });
        router.add("POST", "/vendas/{id}/produtos", req -> {
            access.staff(req);
            int id = req.intParam("id");
            VendaProdutoCreate v = VendaProdutoCreate.from(req.jsonBody());
            Sale updated = sales.addItem(id, v.produtoId(), v.quantidade());
            return Response.created(Views.saleItem(id, line(updated, v.produtoId())));
        });
        router.add("DELETE", "/vendas/{id}/produtos/{pid}", req -> {
            access.staff(req);
            sales.removeItem(req.intParam("id"), req.intParam("pid"));
            return Response.noContent();
        });
    }

    private static SaleItem line(Sale sale, int productId) {
        for (SaleItem item : sale.items()) {
            if (item.productId() == productId) {
                return item;
            }
        }
        throw new IllegalStateException("added product not found");
    }
}
