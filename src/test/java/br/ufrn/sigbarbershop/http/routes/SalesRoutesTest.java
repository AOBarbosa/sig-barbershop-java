package br.ufrn.sigbarbershop.http.routes;

import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ADMIN;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ANONYMOUS;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.CLIENT;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.STAFF;
import static org.junit.jupiter.api.Assertions.assertEquals;

import br.ufrn.sigbarbershop.http.routes.ApiHarness.Reply;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Routes #61–#68: counter sales, their products, payment (points) and refund. */
class SalesRoutesTest {

    private static ApiHarness api;

    @BeforeAll
    static void start() {
        api = new ApiHarness();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    /** A new open sale of client {@code client} (cashier 5); returns its id. */
    private static int newSale(int client, String discount) {
        return ApiHarness.id(api.post(STAFF, "/vendas", "{\"CLIENTE_PESSOA_id_pessoa\": " + client
                + ", \"CAIXA_PESSOA_id_pessoa\": 5, \"data_hora\": \"2026-06-20T10:00\", \"forma_pagamento\": \"PIX\","
                + " \"desconto\": " + discount + "}").expect(201), "id_venda");
    }

    @Test
    void everySaleRouteNeedsStaff() {
        for (String path : List.of("/vendas", "/vendas/1", "/vendas/1/produtos")) {
            api.get(ANONYMOUS, path).expect(401, "Nao autenticado");
            api.get(CLIENT, path).expect(403, "Acesso restrito a funcionarios");
        }
        api.post(CLIENT, "/vendas", "{}").expect(403);
        api.patch(CLIENT, "/vendas/4/status", "{\"status\": \"PAGA\"}").expect(403);
        api.delete(CLIENT, "/vendas/4").expect(403);
        api.post(CLIENT, "/vendas/4/produtos", "{}").expect(403);
        api.delete(CLIENT, "/vendas/4/produtos/1").expect(403);
    }

    @Test
    void listAndGet() {
        Reply r = api.get(ADMIN, "/vendas").expect(200);
        assertEquals(List.of("id_venda", "CLIENTE_PESSOA_id_pessoa", "CAIXA_PESSOA_id_pessoa", "data_hora", "valor_total",
                "status", "forma_pagamento", "desconto"), List.copyOf(r.item(0).keySet()));
        Map<String, Object> v1 = api.get(STAFF, "/vendas/1").expect(200).map();
        assertEquals("35.00", v1.get("valor_total"));
        assertEquals("PAGA", v1.get("status"));
        assertEquals("2026-06-10T09:50:00", v1.get("data_hora"));
        api.get(STAFF, "/vendas/999").expect(404, "Venda nao encontrada");

        Reply items = api.get(STAFF, "/vendas/2/produtos").expect(200);
        assertEquals(2, items.list().size());
        assertEquals(List.of("VENDA_id_venda", "PRODUTO_id_produto", "quantidade", "preco_unitario"),
                List.copyOf(items.item(0).keySet()));
        api.get(STAFF, "/vendas/999/produtos").expect(404, "Venda nao encontrada");
    }

    @Test
    void createValidates() {
        Map<String, Object> v = api.get(STAFF, "/vendas/" + newSale(1, "\"2.50\"")).expect(200).map();
        assertEquals("ABERTA", v.get("status"));
        assertEquals("0.00", v.get("valor_total"));
        assertEquals("2.50", v.get("desconto"));

        String base = "{\"CLIENTE_PESSOA_id_pessoa\": %d, \"CAIXA_PESSOA_id_pessoa\": %d, \"data_hora\": \"2026-06-20T10:00\","
                + " \"forma_pagamento\": \"PIX\"%s}";
        api.post(STAFF, "/vendas", String.format(base, 999, 5, "")).expect(404, "Cliente nao encontrado");
        api.post(STAFF, "/vendas", String.format(base, 1, 999, "")).expect(404, "Caixa nao encontrado");
        assertEquals("extra_forbidden", api.post(STAFF, "/vendas", String.format(base, 1, 5, ", \"status\": \"PAGA\""))
                .expect(422).errorType());
        assertEquals("decimal_max_places", api.post(STAFF, "/vendas", String.format(base, 1, 5, ", \"desconto\": 1.001"))
                .expect(422).errorType());
        assertEquals("literal_error", api.post(STAFF, "/vendas",
                String.format(base, 1, 5, "").replace("PIX", "BOLETO")).expect(422).errorType());
    }

    @Test
    void itemsPaymentPointsAndRefund() {
        int id = newSale(2, "5");
        Map<String, Object> line = api.post(STAFF, "/vendas/" + id + "/produtos",
                "{\"PRODUTO_id_produto\": 1, \"quantidade\": 2}").expect(201).map();
        assertEquals("35.00", line.get("preco_unitario"), "price copied from the current history entry");
        api.post(STAFF, "/vendas/" + id + "/produtos", "{\"PRODUTO_id_produto\": 1, \"quantidade\": 1}")
                .expect(409, "Produto ja vinculado a venda");
        api.post(STAFF, "/vendas/" + id + "/produtos", "{\"PRODUTO_id_produto\": 999, \"quantidade\": 1}")
                .expect(404, "Produto nao encontrado");
        assertEquals("greater_than", api.post(STAFF, "/vendas/" + id + "/produtos",
                "{\"PRODUTO_id_produto\": 2, \"quantidade\": 0}").expect(422).errorType());
        assertEquals("65.00", api.get(STAFF, "/vendas/" + id).map().get("valor_total"), "2 x 35 - 5");

        long before = balance(2);
        Map<String, Object> paid = api.patch(STAFF, "/vendas/" + id + "/status", "{\"status\": \"PAGA\"}")
                .expect(200).map();
        assertEquals("PAGA", paid.get("status"));
        assertEquals(before + 10, balance(2), "rule 5: 5 points x 2 units");

        api.post(STAFF, "/vendas/" + id + "/produtos", "{\"PRODUTO_id_produto\": 2, \"quantidade\": 1}")
                .expect(409, "Venda nao esta aberta");
        api.delete(STAFF, "/vendas/" + id + "/produtos/1").expect(409, "Venda nao esta aberta");
        api.patch(STAFF, "/vendas/" + id + "/status", "{\"status\": \"ABERTA\"}").expect(409, "Transicao de status invalida");

        api.patch(STAFF, "/vendas/" + id + "/status", "{\"status\": \"ESTORNADA\"}").expect(200);
        assertEquals(before, balance(2), "refund debits the points of the sale");
        api.delete(STAFF, "/vendas/" + id).expect(409, "Venda possui historico de pontos");
    }

    @Test
    void removeItemAndDelete() {
        int id = newSale(3, "0");
        api.post(STAFF, "/vendas/" + id + "/produtos", "{\"PRODUTO_id_produto\": 3, \"quantidade\": 1}").expect(201);
        api.delete(STAFF, "/vendas/" + id + "/produtos/2").expect(404, "Produto nao vinculado a venda");
        api.delete(STAFF, "/vendas/" + id + "/produtos/3").expect(204);
        assertEquals(0, api.get(STAFF, "/vendas/" + id + "/produtos").list().size());
        api.delete(STAFF, "/vendas/999/produtos/3").expect(404, "Venda nao encontrada");

        api.delete(STAFF, "/vendas/" + id).expect(204);
        api.get(STAFF, "/vendas/" + id).expect(404);
        api.delete(STAFF, "/vendas/" + id).expect(404, "Venda nao encontrada");
        api.patch(STAFF, "/vendas/999/status", "{\"status\": \"PAGA\"}").expect(404, "Venda nao encontrada");
    }

    private static long balance(int client) {
        return ((Number) api.get(ADMIN, "/clientes/" + client + "/pontos").expect(200).map().get("saldo")).longValue();
    }
}
