package br.ufrn.sigbarbershop.http.routes;

import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ADMIN;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.ANONYMOUS;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.CLIENT;
import static br.ufrn.sigbarbershop.http.routes.ApiHarness.As.STAFF;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.http.routes.ApiHarness.Reply;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * #50, routes #27–#39 and #52–#60: barbers, availabilities and appointments. Barber 6 (Nanda) works
 * Monday to Wednesday 08:00–18:00; 2026-06-22 is a Monday and 2026-06-21 a Sunday.
 */
class ScheduleRoutesTest {

    private static ApiHarness api;

    @BeforeAll
    static void start() {
        api = new ApiHarness();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    private static String booking(int client, int barber, String start) {
        return "{\"CLIENTE_PESSOA_id_pessoa\": " + client + ", \"BARBEIRO_PESSOA_id_pessoa\": " + barber
                + ", \"data_hora_inicio\": \"" + start + "\"}";
    }

    // ---- barbers (#27–#35) ----

    @Test
    void commissionOnlyForAdmins() {
        for (ApiHarness.As who : List.of(ANONYMOUS, CLIENT, STAFF)) {
            assertNull(api.get(who, "/barbeiros/6").expect(200).map().get("comissao_percentual"), who.name());
        }
        Map<String, Object> b = api.get(ADMIN, "/barbeiros/6").expect(200).map();
        assertEquals(List.of("PESSOA_id_pessoa", "apelido", "comissao_percentual"), List.copyOf(b.keySet()));
        assertEquals(new BigDecimal("40.0"), b.get("comissao_percentual"));
        List<Object> ids = api.get(ANONYMOUS, "/barbeiros").expect(200).list().stream()
                .map(o -> ((Map<?, ?>) o).get("PESSOA_id_pessoa")).map(Object.class::cast).toList();
        assertEquals(ids.stream().sorted((x, y) -> Long.compare((Long) x, (Long) y)).toList(), ids, "ordered by id");
        assertTrue(ids.containsAll(List.of(6L, 7L, 8L)));
        api.get(ANONYMOUS, "/barbeiros/999").expect(404, "Barbeiro nao encontrado");
    }

    @Test
    void writeBarbers() {
        api.post(STAFF, "/barbeiros", "{\"PESSOA_id_pessoa\": 2}").expect(403, "Acesso restrito a administradores");
        api.post(ADMIN, "/barbeiros", "{\"PESSOA_id_pessoa\": 6}").expect(409, "Pessoa ja esta cadastrada como barbeiro");
        api.post(ADMIN, "/barbeiros", "{\"PESSOA_id_pessoa\": 999}").expect(404, "Pessoa nao encontrada");
        assertEquals(new BigDecimal("33.5"), api.post(ADMIN, "/barbeiros", "{\"PESSOA_id_pessoa\": 2, \"comissao_percentual\": 33.5}")
                .expect(201).map().get("comissao_percentual"));

        Map<String, Object> full = api.post(ADMIN, "/barbeiros/completo",
                "{\"nome\": \"Ze\", \"email\": \"ze@email.com\", \"apelido\": \"Zezinho\"}").expect(201).map();
        @SuppressWarnings("unchecked")
        int id = ((Number) ((Map<String, Object>) full.get("barbeiro")).get("PESSOA_id_pessoa")).intValue();
        Map<String, Object> upd = api.put(ADMIN, "/barbeiros/" + id + "/completo",
                "{\"nome\": \"Jose\", \"comissao_percentual\": 30}").expect(200).map();
        @SuppressWarnings("unchecked")
        Map<String, Object> pessoa = (Map<String, Object>) upd.get("pessoa");
        assertEquals("Jose", pessoa.get("nome"));
        assertEquals("Ze", api.put(ADMIN, "/barbeiros/" + id, "{\"apelido\": \"Ze\"}").expect(200).map().get("apelido"));
        api.put(ADMIN, "/barbeiros/999", "{}").expect(404, "Barbeiro nao encontrado");

        api.delete(ADMIN, "/barbeiros/6").expect(409, "Barbeiro possui atendimentos vinculados");
        api.delete(ADMIN, "/barbeiros/" + id).expect(204);
        api.delete(ADMIN, "/barbeiros/" + id).expect(404, "Barbeiro nao encontrado");
    }

    // ---- availabilities (#29, #30, #36–#39) ----

    @Test
    void availabilities() {
        Reply list = api.get(ANONYMOUS, "/barbeiros/6/disponibilidades").expect(200);
        assertEquals("SEGUNDA", list.item(0).get("dia_semana"));
        assertEquals(List.of("dia_semana", "hora_inicio", "hora_fim", "ativo", "id_disponibilidade",
                "BARBEIRO_PESSOA_id_pessoa"), List.copyOf(list.item(0).keySet()));
        assertEquals("08:00:00", list.item(0).get("hora_inicio"));
        api.get(ANONYMOUS, "/barbeiros/999/disponibilidades").expect(404, "Barbeiro nao encontrado");

        String body = "{\"BARBEIRO_PESSOA_id_pessoa\": 6, \"dia_semana\": \"%s\", \"hora_inicio\": \"%s\", \"hora_fim\": \"%s\"}";
        api.post(CLIENT, "/disponibilidades", String.format(body, "QUINTA", "08:00", "12:00")).expect(403);
        api.post(STAFF, "/disponibilidades", String.format(body, "SEGUNDA", "17:00", "19:00"))
                .expect(409, "Barbeiro ja possui disponibilidade sobreposta neste dia");
        assertEquals("value_error", api.post(STAFF, "/disponibilidades", String.format(body, "QUINTA", "12:00", "08:00"))
                .expect(422).errorType());
        int id = ApiHarness.id(api.post(STAFF, "/disponibilidades", String.format(body, "QUINTA", "08:00", "12:00"))
                .expect(201), "id_disponibilidade");

        assertEquals("QUINTA", api.get(ANONYMOUS, "/disponibilidades/" + id).expect(200).map().get("dia_semana"));
        assertEquals("13:00:00", api.put(STAFF, "/disponibilidades/" + id, "{\"hora_fim\": \"13:00\"}")
                .expect(200).map().get("hora_fim"));
        api.put(STAFF, "/disponibilidades/" + id, "{\"hora_fim\": \"07:00\"}")
                .expect(422, "hora_fim deve ser posterior a hora_inicio");
        api.delete(STAFF, "/disponibilidades/" + id).expect(204);
        api.get(ANONYMOUS, "/disponibilidades/" + id).expect(404, "Disponibilidade nao encontrada");
    }

    @Test
    void busySlots() {
        Reply r = api.get(ANONYMOUS, "/barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00&fim=2026-06-10T23:59")
                .expect(200);
        assertTrue(r.list().contains(Map.of("data_hora_inicio", "2026-06-10T09:00:00")), r.body());
        assertTrue(r.list().contains(Map.of("data_hora_inicio", "2026-06-10T09:30:00")),
                "a 45-minute appointment also occupies the 09:30 slot: " + r.body());
        assertEquals("missing", api.get(ANONYMOUS, "/barbeiros/6/horarios-ocupados?inicio=2026-06-10T00:00")
                .expect(422).errorType());
    }

    // ---- appointments (#52–#60, fixes P2 and P3) ----

    @Test
    void bookingRules() {
        api.post(ANONYMOUS, "/atendimentos", booking(1, 6, "2026-06-22T10:00")).expect(401);
        api.post(CLIENT, "/atendimentos", booking(2, 6, "2026-06-22T10:00"))
                .expect(403, "Cliente so pode agendar atendimento para si mesmo");
        api.post(CLIENT, "/atendimentos", booking(1, 6, "2026-06-21T10:00"))
                .expect(422, "Horario fora da disponibilidade do barbeiro");
        assertEquals("literal_error", api.post(STAFF, "/atendimentos",
                booking(1, 6, "2026-06-22T10:00").replace("}", ", \"status\": \"CONCLUIDO\"}")).expect(422).errorType());
        assertEquals("extra_forbidden", api.post(STAFF, "/atendimentos",
                booking(1, 6, "2026-06-22T10:00").replace("}", ", \"servicos\": [1]}")).expect(422).errorType());

        Map<String, Object> a = api.post(CLIENT, "/atendimentos", booking(1, 6, "2026-06-22T10:00")).expect(201).map();
        assertEquals("AGENDADO", a.get("status"));
        assertEquals("0.00", a.get("valor_total"));
        api.post(STAFF, "/atendimentos", booking(2, 6, "2026-06-22T10:15"))
                .expect(409, "Horario indisponivel para este barbeiro");
        api.post(STAFF, "/atendimentos", booking(999, 6, "2026-06-22T11:00")).expect(404, "Cliente nao encontrado");
    }

    @Test
    void ownershipOfAppointments() {
        assertTrue(api.get(CLIENT, "/atendimentos").expect(200).list().stream()
                .allMatch(o -> ((Map<?, ?>) o).get("CLIENTE_PESSOA_id_pessoa").equals(1L)), "a client sees only theirs");
        assertTrue(api.get(STAFF, "/atendimentos").expect(200).list().size() >= 5);
        api.get(CLIENT, "/atendimentos/2").expect(403, "Acesso restrito ao proprio cliente ou a funcionarios");
        api.get(CLIENT, "/atendimentos/1").expect(200);
        api.get(CLIENT, "/atendimentos/999").expect(404, "Atendimento nao encontrado");
        api.get(CLIENT, "/atendimentos/2/servicos").expect(403);
        assertEquals(List.of("ATENDIMENTO_id_atendimento", "SERVICO_id_servico", "preco_cobrado"),
                List.copyOf(api.get(CLIENT, "/atendimentos/1/servicos").expect(200).item(0).keySet()));

        api.put(CLIENT, "/atendimentos/1", "{}").expect(403, "Acesso restrito a funcionarios");
        api.patch(CLIENT, "/atendimentos/1/status", "{\"status\": \"CANCELADO\"}").expect(403);
        api.delete(CLIENT, "/atendimentos/1").expect(403);
        api.delete(CLIENT, "/atendimentos/1/servicos/2").expect(403);
    }

    @Test
    void servicesStatusAndPoints() {
        int id = ApiHarness.id(api.post(STAFF, "/atendimentos", booking(1, 6, "2026-06-23T14:00")).expect(201),
                "id_atendimento");
        Map<String, Object> line = api.post(CLIENT, "/atendimentos/" + id + "/servicos", "{\"SERVICO_id_servico\": 1}")
                .expect(201).map();
        assertEquals("25.00", line.get("preco_cobrado"));
        api.post(STAFF, "/atendimentos/" + id + "/servicos", "{\"SERVICO_id_servico\": 1}")
                .expect(409, "Servico ja vinculado ao atendimento");
        api.post(STAFF, "/atendimentos/" + id + "/servicos", "{\"SERVICO_id_servico\": 999}")
                .expect(404, "Servico nao encontrado");
        assertEquals("25.00", api.get(STAFF, "/atendimentos/" + id).map().get("valor_total"));

        long before = balance(1);
        api.patch(STAFF, "/atendimentos/" + id + "/status", "{\"status\": \"CONCLUIDO\"}")
                .expect(409, "Transicao de status invalida");
        api.patch(STAFF, "/atendimentos/" + id + "/status", "{\"status\": \"EM_EXECUCAO\"}").expect(200);
        assertEquals("CONCLUIDO", api.patch(STAFF, "/atendimentos/" + id + "/status", "{\"status\": \"CONCLUIDO\"}")
                .expect(200).map().get("status"));
        assertEquals(before + 10, balance(1), "rule 1: 10 points for service 1, only on the transition (P2)");
        api.patch(STAFF, "/atendimentos/" + id + "/status", "{\"status\": \"CONCLUIDO\"}")
                .expect(409, "Transicao de status invalida");
        assertEquals(before + 10, balance(1), "no double credit");

        api.post(STAFF, "/atendimentos/" + id + "/servicos", "{\"SERVICO_id_servico\": 3}")
                .expect(409, "Atendimento nao esta aberto");
        api.delete(STAFF, "/atendimentos/" + id).expect(409, "Atendimento possui historico de pontos");
    }

    @Test
    void updateRemoveServiceAndDelete() {
        int id = ApiHarness.id(api.post(STAFF, "/atendimentos", booking(2, 6, "2026-06-24T09:00")).expect(201),
                "id_atendimento");
        api.post(STAFF, "/atendimentos/" + id + "/servicos", "{\"SERVICO_id_servico\": 3}").expect(201);
        api.delete(STAFF, "/atendimentos/" + id + "/servicos/1").expect(404, "Servico nao vinculado ao atendimento");
        api.delete(STAFF, "/atendimentos/" + id + "/servicos/3").expect(204);

        Map<String, Object> u = api.put(STAFF, "/atendimentos/" + id, "{\"observacoes\": \"trazer foto\"}").expect(200).map();
        assertEquals("trazer foto", u.get("observacoes"));
        api.put(STAFF, "/atendimentos/" + id, "{\"status\": \"CONCLUIDO\"}").expect(409, "Transicao de status invalida");
        api.put(STAFF, "/atendimentos/999", "{}").expect(404, "Atendimento nao encontrado");

        api.delete(STAFF, "/atendimentos/" + id).expect(204);
        api.delete(STAFF, "/atendimentos/" + id).expect(404, "Atendimento nao encontrado");
    }

    private static long balance(int client) {
        return ((Number) api.get(ADMIN, "/clientes/" + client + "/pontos").expect(200).map().get("saldo")).longValue();
    }
}
