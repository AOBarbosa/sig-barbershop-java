package br.ufrn.sigbarbershop.http.routes;

import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ADMIN;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ANONYMOUS;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.CLIENT;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.STAFF;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.ufrn.sigbarbershop.http.routes.ApiHarness.Reply;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Routes #40–#51: services and products with their price histories. */
class CatalogRoutesTest {

    private static ApiHarness api;

    @BeforeAll
    static void start() {
        api = new ApiHarness();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    // ---- services ----

    @Test
    void listServicesIsPublicOrderedByNameWithCurrentPrice() {
        Reply r = api.get(ANONYMOUS, "/servicos").expect(200);
        assertEquals("Barba", r.item(0).get("nome"));
        assertEquals(List.of("nome", "ativo", "preco", "duracao_em_minutos", "pontos_gerados", "id_servico"),
                List.copyOf(r.item(0).keySet()));
        Map<String, Object> barba = r.item(0);
        assertEquals("20.00", barba.get("preco"));
        assertEquals(20L, barba.get("duracao_em_minutos"));
        assertEquals(8L, barba.get("pontos_gerados"));
        assertEquals(3L, barba.get("id_servico"));
    }

    @Test
    void getServiceAndHistory() {
        assertEquals("Corte simples", api.get(ANONYMOUS, "/servicos/1").expect(200).map().get("nome"));
        api.get(ANONYMOUS, "/servicos/999").expect(404, "Servico nao encontrado");

        Reply h = api.get(ANONYMOUS, "/servicos/1/historico").expect(200);
        assertEquals(List.of("id_historico", "SERVICO_id_servico", "preco", "duracao_em_minutos", "pontos_gerados",
                "data_inicio", "data_fim", "ativo"), List.copyOf(h.item(0).keySet()));
        assertEquals("2026-01-01", h.item(0).get("data_inicio"));
        assertNull(h.item(0).get("data_fim"));
        api.get(ANONYMOUS, "/servicos/999/historico").expect(404, "Servico nao encontrado");
    }

    @Test
    void createServiceNeedsStaffAndValidates() {
        String body = "{\"nome\": \"Sobrancelha\", \"preco\": \"15.5\", \"duracao_em_minutos\": 15}";
        api.post(ANONYMOUS, "/servicos", body).expect(401, "Nao autenticado");
        api.post(CLIENT, "/servicos", body).expect(403, "Acesso restrito a funcionarios");

        Map<String, Object> s = api.post(STAFF, "/servicos", body).expect(201).map();
        assertEquals("15.50", s.get("preco"));
        assertEquals(0L, s.get("pontos_gerados"));
        assertEquals(true, s.get("ativo"));

        Reply bad = api.post(STAFF, "/servicos", "{\"nome\": \"\", \"preco\": -1, \"duracao_em_minutos\": 0}").expect(422);
        assertEquals(3, ((List<?>) bad.detail()).size(), "every error is reported");
    }

    @Test
    void updateServiceChangesThePriceHistory() {
        int id = ApiHarness.id(api.post(STAFF, "/servicos",
                "{\"nome\": \"Pigmentacao\", \"preco\": 30, \"duracao_em_minutos\": 30}").expect(201), "id_servico");
        api.put(CLIENT, "/servicos/" + id, "{\"preco\": 35}").expect(403);
        Map<String, Object> s = api.put(STAFF, "/servicos/" + id, "{\"preco\": 35, \"nome\": \"Pigmentacao barba\"}")
                .expect(200).map();
        assertEquals("35.00", s.get("preco"));
        assertEquals("Pigmentacao barba", s.get("nome"));

        Reply h = api.get(ANONYMOUS, "/servicos/" + id + "/historico").expect(200);
        assertEquals(2, h.list().size());
        assertEquals("35.00", h.item(0).get("preco"), "newest first");
        assertEquals(false, h.item(1).get("ativo"));
        api.put(STAFF, "/servicos/999", "{\"preco\": 1}").expect(404, "Servico nao encontrado");
        assertEquals("int_parsing", api.put(STAFF, "/servicos/" + id, "{\"duracao_em_minutos\": \"x\"}")
                .expect(422).errorType());
    }

    @Test
    void deleteService() {
        int id = ApiHarness.id(api.post(STAFF, "/servicos",
                "{\"nome\": \"Temporario\", \"preco\": 10, \"duracao_em_minutos\": 10}").expect(201), "id_servico");
        api.delete(CLIENT, "/servicos/" + id).expect(403);
        assertEquals(204, api.delete(STAFF, "/servicos/" + id).status());
        api.get(ANONYMOUS, "/servicos/" + id).expect(404);
        api.delete(STAFF, "/servicos/" + id).expect(404, "Servico nao encontrado");
        api.delete(STAFF, "/servicos/2").expect(409, "Servico possui atendimentos vinculados");
        api.delete(STAFF, "/servicos/6").expect(204);
        api.delete(STAFF, "/servicos/1").expect(409, "Servico possui regra de fidelidade vinculada");
    }

    // ---- products ----

    @Test
    void costPriceOnlyForAdmins() {
        for (ApiHarness.As who : List.of(ANONYMOUS, CLIENT, STAFF)) {
            assertNull(api.get(who, "/produtos/1").expect(200).map().get("preco_custo"), who.name());
            assertNull(api.get(who, "/produtos").expect(200).item(0).get("preco_custo"), who.name());
            assertNull(api.get(who, "/produtos/1/historico").expect(200).item(0).get("preco_custo"), who.name());
        }
        Map<String, Object> p = api.get(ADMIN, "/produtos/1").expect(200).map();
        assertEquals("18.00", p.get("preco_custo"));
        assertEquals(List.of("nome", "categoria", "ativo", "preco_venda", "preco_custo", "pontos_gerados", "id_produto"),
                List.copyOf(p.keySet()));
        assertEquals("18.00", api.get(ADMIN, "/produtos/1/historico").expect(200).item(0).get("preco_custo"));
    }

    @Test
    void productsOrderedByNameAnd404() {
        assertEquals("Cera capilar", api.get(ANONYMOUS, "/produtos").expect(200).item(0).get("nome"));
        api.get(ANONYMOUS, "/produtos/999").expect(404, "Produto nao encontrado");
        api.get(ANONYMOUS, "/produtos/999/historico").expect(404, "Produto nao encontrado");
    }

    @Test
    void createAndUpdateProductShowTheCostToStaff() {
        String body = "{\"nome\": \"Gel\", \"categoria\": \"Finalizador\", \"preco_venda\": 22, \"preco_custo\": 9.5}";
        api.post(CLIENT, "/produtos", body).expect(403);
        Map<String, Object> p = api.post(STAFF, "/produtos", body).expect(201).map();
        assertEquals("9.50", p.get("preco_custo"), "not masked on the write answer, as in the original");
        int id = ((Number) p.get("id_produto")).intValue();

        Map<String, Object> u = api.put(STAFF, "/produtos/" + id, "{\"categoria\": null, \"preco_venda\": 24}")
                .expect(200).map();
        assertNull(u.get("categoria"), "null clears the nullable category");
        assertEquals("24.00", u.get("preco_venda"));
        assertEquals(2, api.get(ADMIN, "/produtos/" + id + "/historico").list().size());

        assertEquals("missing", api.post(STAFF, "/produtos", "{\"nome\": \"X\"}").expect(422).errorType());
        api.put(STAFF, "/produtos/999", "{}").expect(404, "Produto nao encontrado");
    }

    @Test
    void deleteProduct() {
        int id = ApiHarness.id(api.post(STAFF, "/produtos",
                "{\"nome\": \"Lixa\", \"preco_venda\": 5, \"preco_custo\": 2}").expect(201), "id_produto");
        api.delete(ANONYMOUS, "/produtos/" + id).expect(401);
        api.delete(STAFF, "/produtos/" + id).expect(204);
        api.delete(STAFF, "/produtos/" + id).expect(404, "Produto nao encontrado");
        api.delete(STAFF, "/produtos/4").expect(409, "Produto possui movimentacoes vinculadas");
    }
}
