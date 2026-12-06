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

/**
 * Routes #69–#73 (loyalty rules), #21–#22 (balance and statement) and the new redemption route
 * {@code POST /clientes/{id}/pontos/resgates} (decision D3 = A).
 */
class LoyaltyRoutesTest {

    private static ApiHarness api;

    @BeforeAll
    static void start() {
        api = new ApiHarness();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    // ---- rules ----

    @Test
    void rulesNeedStaff() {
        api.get(ANONYMOUS, "/fidelidades").expect(401);
        api.get(CLIENT, "/fidelidades").expect(403, "Acesso restrito a funcionarios");
        api.get(CLIENT, "/fidelidades/1").expect(403);
        api.post(CLIENT, "/fidelidades", "{}").expect(403);
        api.put(CLIENT, "/fidelidades/1", "{}").expect(403);
        api.delete(CLIENT, "/fidelidades/1").expect(403);
    }

    @Test
    void listAndGet() {
        Reply r = api.get(STAFF, "/fidelidades").expect(200);
        assertEquals(List.of("SERVICO_id_servico", "PRODUTO_id_produto", "pontos_acumulados", "pontos_uso", "ativo",
                "id_fidelidade"), List.copyOf(r.item(0).keySet()));
        assertEquals(1L, r.item(0).get("id_fidelidade"), "ordered by id");
        Map<String, Object> five = api.get(STAFF, "/fidelidades/5").expect(200).map();
        assertNull(five.get("SERVICO_id_servico"));
        assertEquals(1L, five.get("PRODUTO_id_produto"));
        api.get(STAFF, "/fidelidades/999").expect(404, "Fidelidade nao encontrada");
    }

    @Test
    void createUpdateDelete() {
        String xor = "Fidelidade deve referenciar exatamente um de SERVICO ou PRODUTO";
        api.post(STAFF, "/fidelidades", "{\"pontos_acumulados\": 1}").expect(422, xor);
        api.post(STAFF, "/fidelidades", "{\"SERVICO_id_servico\": 5, \"PRODUTO_id_produto\": 4}").expect(422, xor);
        api.post(STAFF, "/fidelidades", "{\"SERVICO_id_servico\": 999}").expect(404, "Servico nao encontrado");
        api.post(STAFF, "/fidelidades", "{\"SERVICO_id_servico\": 1}").expect(409, "Item ja possui regra de fidelidade ativa");
        assertEquals("greater_than_equal", api.post(STAFF, "/fidelidades", "{\"SERVICO_id_servico\": 5, \"pontos_uso\": -1}")
                .expect(422).errorType());

        Map<String, Object> created = api.post(STAFF, "/fidelidades",
                "{\"SERVICO_id_servico\": 5, \"pontos_acumulados\": 12}").expect(201).map();
        assertEquals(0L, created.get("pontos_uso"));
        assertEquals(true, created.get("ativo"));
        int id = ((Number) created.get("id_fidelidade")).intValue();

        Map<String, Object> moved = api.put(STAFF, "/fidelidades/" + id,
                "{\"SERVICO_id_servico\": null, \"PRODUTO_id_produto\": 4}").expect(200).map();
        assertNull(moved.get("SERVICO_id_servico"), "null removes the reference");
        assertEquals(4L, moved.get("PRODUTO_id_produto"));
        api.put(STAFF, "/fidelidades/" + id, "{\"PRODUTO_id_produto\": null}").expect(422, xor);
        api.put(STAFF, "/fidelidades/999", "{}").expect(404, "Fidelidade nao encontrada");

        api.delete(STAFF, "/fidelidades/" + id).expect(204);
        api.delete(STAFF, "/fidelidades/" + id).expect(404);
        api.delete(STAFF, "/fidelidades/5").expect(409, "Fidelidade possui historico de pontos");
    }

    // ---- balance and statement ----

    @Test
    void balanceAndStatementOfTheClientThemself() {
        Map<String, Object> b = api.get(CLIENT, "/clientes/1/pontos").expect(200).map();
        assertEquals(List.of("CLIENTE_PESSOA_id_pessoa", "saldo"), List.copyOf(b.keySet()));
        assertEquals(1L, b.get("CLIENTE_PESSOA_id_pessoa"));

        Reply h = api.get(CLIENT, "/clientes/1/pontos/historico").expect(200);
        Map<String, Object> first = h.item(h.list().size() - 1);
        assertEquals(List.of("id_movimentacao", "id_historico", "CLIENTE_PESSOA_id_pessoa", "VENDA_id_venda",
                "ATENDIMENTO_id_atendimento", "FIDELIDADE_id_fidelidade", "pontos", "tipo_movimentacao", "descricao",
                "data_movimentacao"), List.copyOf(first.keySet()));
        assertEquals("acumulo", first.get("tipo_movimentacao"), "frontend format (N2 = c)");
        assertEquals("Venda #1", first.get("descricao"));
        assertEquals(first.get("id_movimentacao"), first.get("id_historico"));
    }

    @Test
    void pointsOfAnotherClientOnlyForStaff() {
        String forbidden = "Acesso restrito ao proprio cliente ou a funcionarios";
        api.get(CLIENT, "/clientes/2/pontos").expect(403, forbidden);
        api.get(CLIENT, "/clientes/2/pontos/historico").expect(403, forbidden);
        api.get(ANONYMOUS, "/clientes/1/pontos").expect(401);
        assertEquals(7L, api.get(STAFF, "/clientes/2/pontos").expect(200).map().get("saldo"));
        assertEquals(2, api.get(ADMIN, "/clientes/2/pontos/historico").expect(200).list().size());
        api.get(STAFF, "/clientes/999/pontos").expect(404, "Cliente nao encontrado");
        api.get(STAFF, "/clientes/999/pontos/historico").expect(404, "Cliente nao encontrado");
    }

    // ---- redemption (new route) ----

    @Test
    void redemption() {
        String path = "/clientes/3/pontos/resgates";
        api.post(CLIENT, "/clientes/1/pontos/resgates", "{\"FIDELIDADE_id_fidelidade\": 7, \"VENDA_id_venda\": 1}")
                .expect(403, "Acesso restrito a funcionarios");
        api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 3, \"VENDA_id_venda\": 3}")
                .expect(422, "Saldo de pontos insuficiente");

        api.put(STAFF, "/fidelidades/7", "{\"pontos_uso\": 3}").expect(200);
        api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 7, \"VENDA_id_venda\": 1}")
                .expect(422, "Origem do resgate deve ser uma venda ou um atendimento do cliente");
        api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 7, \"VENDA_id_venda\": 3, \"ATENDIMENTO_id_atendimento\": 3}")
                .expect(422, "Origem do resgate deve ser uma venda ou um atendimento do cliente");

        Map<String, Object> m = api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 7, \"ATENDIMENTO_id_atendimento\": 3}")
                .expect(201).map();
        assertEquals("resgate", m.get("tipo_movimentacao"));
        assertEquals("Atendimento #3", m.get("descricao"));
        assertEquals(3L, m.get("pontos"));
        assertEquals(1L, api.get(STAFF, "/clientes/3/pontos").map().get("saldo"), "4 - 3");

        api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 999, \"VENDA_id_venda\": 3}")
                .expect(404, "Fidelidade nao encontrada");
        api.post(STAFF, "/clientes/999/pontos/resgates", "{\"FIDELIDADE_id_fidelidade\": 7, \"VENDA_id_venda\": 3}")
                .expect(404, "Cliente nao encontrado");
        assertEquals("extra_forbidden", api.post(STAFF, path, "{\"FIDELIDADE_id_fidelidade\": 7, \"pontos\": 1}")
                .expect(422).errorType());
    }
}
