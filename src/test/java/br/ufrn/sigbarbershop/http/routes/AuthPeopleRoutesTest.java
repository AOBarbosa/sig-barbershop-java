package br.ufrn.sigbarbershop.http.routes;

import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ADMIN;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ANONYMOUS;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.CLIENT;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.STAFF;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.http.routes.ApiHarness.Reply;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** #50, routes #1–#20 and #23–#26: health, authentication, people, phones, customers and cashiers. */
class AuthPeopleRoutesTest {

    private static ApiHarness api;

    @BeforeAll
    static void start() {
        api = new ApiHarness();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    // ---- health and auth (#1–#5) ----

    @Test
    void health() {
        assertEquals(Map.of("status", "ok"), api.get(ANONYMOUS, "/health").expect(200).map());
    }

    @Test
    void loginAndMe() throws Exception {
        api.post(ANONYMOUS, "/auth/login", "{\"email\": \"carlos@email.com\", \"senha\": \"errada\"}")
                .expect(401, "Email ou senha invalidos");
        api.post(ANONYMOUS, "/auth/login", "{\"email\": \"ana@email.com\", \"senha\": \"qualquer\"}")
                .expect(401, "Email ou senha invalidos");
        assertEquals("missing", api.post(ANONYMOUS, "/auth/login", "{}").expect(422).errorType());

        Map<String, Object> me = api.get(STAFF, "/auth/me").expect(200).map();
        assertEquals(List.of("id_pessoa", "nome", "email", "role"), List.copyOf(me.keySet()));
        assertEquals("funcionario", me.get("role"));
        assertEquals("admin", api.get(ADMIN, "/auth/me").map().get("role"));
        assertEquals("cliente", api.get(CLIENT, "/auth/me").map().get("role"));
        api.get(ANONYMOUS, "/auth/me").expect(401, "Nao autenticado");

        HttpResponse<String> bad = api.raw("GET", "/auth/me", "access_token=nao-e-um-jwt", null);
        assertEquals(401, bad.statusCode());
        assertTrue(bad.body().contains("Token invalido ou expirado"), bad.body());
    }

    @Test
    void registerClientLogsInAndLogoutClearsTheCookie() throws Exception {
        String body = "{\"nome\": \"Novo Cliente\", \"email\": \"novo@email.com\", \"senha\": \"segredo1\","
                + " \"preferencias\": \"degrade\"}";
        HttpResponse<String> r = api.raw("POST", "/auth/registrar-cliente", null, body);
        assertEquals(201, r.statusCode(), r.body());
        assertTrue(r.headers().firstValue("Set-Cookie").orElseThrow().startsWith("access_token="));
        assertTrue(r.body().contains("\"role\":\"cliente\""), r.body());

        api.post(ANONYMOUS, "/auth/registrar-cliente", body).expect(409, "Email ja cadastrado");
        assertEquals("string_too_short", api.post(ANONYMOUS, "/auth/registrar-cliente",
                "{\"nome\": \"X\", \"email\": \"x@email.com\", \"senha\": \"123\"}").expect(422).errorType());

        String cookie = api.login("novo@email.com", "segredo1");
        assertEquals(200, api.raw("GET", "/auth/me", cookie, null).statusCode());

        HttpResponse<String> out = api.raw("POST", "/auth/logout", cookie, null);
        assertEquals(204, out.statusCode());
        assertTrue(out.headers().firstValue("Set-Cookie").orElseThrow().contains("access_token=\"\""),
                out.headers().map().toString());
    }

    // ---- people (#6–#11, fix P1) ----

    @Test
    void anonymousAndClientsSeeOnlyMaskedBarbers() {
        for (ApiHarness.As who : List.of(ANONYMOUS, CLIENT)) {
            Reply r = api.get(who, "/pessoas").expect(200);
            assertEquals(3, r.list().size(), who.name());
            for (Object o : r.list()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> p = (Map<String, Object>) o;
                assertNull(p.get("cpf"), who.name());
                assertNull(p.get("email"), who.name());
            }
            api.get(who, "/pessoas/1").expect(404, "Pessoa nao encontrada");
        }
        Reply all = api.get(STAFF, "/pessoas").expect(200);
        assertTrue(all.list().size() >= 8);
        assertEquals(List.of("nome", "cpf", "email", "data_nascimento", "admin", "id_pessoa"),
                List.copyOf(all.item(0).keySet()));
        assertEquals("11122233344", api.get(STAFF, "/pessoas/1").expect(200).map().get("cpf"));
        api.get(STAFF, "/pessoas/999").expect(404, "Pessoa nao encontrada");
    }

    @Test
    void writePeople() {
        String body = "{\"nome\": \"Paula\", \"cpf\": \"99988877766\", \"email\": \"paula@email.com\"}";
        api.post(CLIENT, "/pessoas", body).expect(403, "Acesso restrito a funcionarios");
        api.post(STAFF, "/pessoas", body.replace("}", ", \"admin\": true}"))
                .expect(403, "Acesso restrito a administradores");
        int id = ApiHarness.id(api.post(STAFF, "/pessoas", body).expect(201), "id_pessoa");
        api.post(STAFF, "/pessoas", body.replace("paula@", "outra@")).expect(409, "CPF ja cadastrado");
        api.post(STAFF, "/pessoas", body.replace("99988877766", "12312312312")).expect(409, "Email ja cadastrado");

        Map<String, Object> u = api.put(STAFF, "/pessoas/" + id, "{\"email\": null, \"nome\": \"Paula R.\"}")
                .expect(200).map();
        assertNull(u.get("email"));
        assertEquals("Paula R.", u.get("nome"));
        api.put(STAFF, "/pessoas/" + id, "{\"admin\": true}").expect(403, "Acesso restrito a administradores");
        assertEquals(true, api.put(ADMIN, "/pessoas/" + id, "{\"admin\": true}").expect(200).map().get("admin"));
        api.put(STAFF, "/pessoas/999", "{}").expect(404, "Pessoa nao encontrada");

        api.delete(STAFF, "/pessoas/1").expect(409, "Pessoa possui vinculos (cliente, barbeiro ou caixa)");
        api.delete(STAFF, "/pessoas/" + id).expect(204);
        api.delete(STAFF, "/pessoas/" + id).expect(404, "Pessoa nao encontrada");
    }

    // ---- phones (#8, #12–#15) ----

    @Test
    void phones() {
        Reply list = api.get(STAFF, "/pessoas/1/telefones").expect(200);
        assertEquals(List.of(Map.of("telefone", "84991110001", "PESSOA_id_pessoa", 1L)), list.json());
        api.get(STAFF, "/pessoas/999/telefones").expect(404, "Pessoa nao encontrada");

        api.post(STAFF, "/telefones", "{\"PESSOA_id_pessoa\": 2, \"telefone\": \"84990000002\"}").expect(201);
        api.post(STAFF, "/telefones", "{\"PESSOA_id_pessoa\": 2, \"telefone\": \"84990000002\"}")
                .expect(409, "Telefone ja cadastrado para esta pessoa");
        api.post(STAFF, "/telefones", "{\"PESSOA_id_pessoa\": 999, \"telefone\": \"1\"}").expect(404, "Pessoa nao encontrada");
        assertEquals("84990000002", api.get(STAFF, "/telefones/2/84990000002").expect(200).map().get("telefone"));
        api.get(STAFF, "/telefones/2/000").expect(404, "Telefone nao encontrado");

        api.put(STAFF, "/telefones/2/84990000002", "{\"telefone\": \"84990000003\"}").expect(200);
        api.get(STAFF, "/telefones/2/84990000002").expect(404);
        api.delete(STAFF, "/telefones/2/84990000003").expect(204);
        api.delete(STAFF, "/telefones/2/84990000003").expect(404, "Telefone nao encontrado");
    }

    // ---- customers (#16–#20) ----

    @Test
    void customers() {
        Reply list = api.get(STAFF, "/clientes").expect(200);
        assertEquals(List.of("PESSOA_id_pessoa", "preferencias", "observacoes", "saldo_pontos"),
                List.copyOf(list.item(0).keySet()));
        assertEquals(5L, api.get(STAFF, "/clientes/1").expect(200).map().get("saldo_pontos"));
        api.get(STAFF, "/clientes/999").expect(404, "Cliente nao encontrado");

        api.post(STAFF, "/clientes", "{\"PESSOA_id_pessoa\": 1}").expect(409, "Pessoa ja esta cadastrada como cliente");
        api.post(STAFF, "/clientes", "{\"PESSOA_id_pessoa\": 999}").expect(404, "Pessoa nao encontrada");
        assertEquals(8L, api.post(STAFF, "/clientes", "{\"PESSOA_id_pessoa\": 8, \"preferencias\": \"curto\"}")
                .expect(201).map().get("PESSOA_id_pessoa"));

        Map<String, Object> full = api.post(STAFF, "/clientes/completo",
                "{\"nome\": \"Rui\", \"email\": \"rui@email.com\", \"preferencias\": \"tesoura\"}").expect(201).map();
        @SuppressWarnings("unchecked")
        Map<String, Object> cliente = (Map<String, Object>) full.get("cliente");
        assertEquals("tesoura", cliente.get("preferencias"), "kept (finding N4)");
        api.post(STAFF, "/clientes/completo", "{\"nome\": \"Rui 2\", \"email\": \"rui@email.com\"}")
                .expect(409, "Email ja cadastrado");

        api.delete(STAFF, "/clientes/1").expect(409, "Cliente possui atendimentos, vendas ou historico de pontos");
        api.delete(STAFF, "/clientes/8").expect(204);
        api.delete(STAFF, "/clientes/8").expect(404, "Cliente nao encontrado");
    }

    // ---- cashiers (#23–#26, finding N1) ----

    @Test
    void cashiers() {
        assertEquals(List.of(Map.of("PESSOA_id_pessoa", 5L)), api.get(STAFF, "/caixas").expect(200).json(),
                "staff may list cashiers (N1)");
        api.get(STAFF, "/caixas/5").expect(200);
        api.get(STAFF, "/caixas/1").expect(404, "Caixa nao encontrado");

        api.post(STAFF, "/caixas", "{\"PESSOA_id_pessoa\": 6}").expect(403, "Acesso restrito a administradores");
        api.post(ADMIN, "/caixas", "{\"PESSOA_id_pessoa\": 5}").expect(409, "Pessoa ja esta cadastrada como caixa");
        api.post(ADMIN, "/caixas", "{\"PESSOA_id_pessoa\": 999}").expect(404, "Pessoa nao encontrada");
        api.post(ADMIN, "/caixas", "{\"PESSOA_id_pessoa\": 6}").expect(201);

        api.delete(ADMIN, "/caixas/5").expect(409, "Caixa possui vendas vinculadas");
        api.delete(ADMIN, "/caixas/6").expect(204);
        api.delete(ADMIN, "/caixas/6").expect(404, "Caixa nao encontrado");
    }
}
