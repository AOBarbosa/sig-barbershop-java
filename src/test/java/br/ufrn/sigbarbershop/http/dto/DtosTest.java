package br.ufrn.sigbarbershop.http.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.http.ValidationException;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoServicoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoStatusUpdate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoUpdate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaProdutoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.VendaStatusUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCompletoCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCompletoUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.DisponibilidadeCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.DisponibilidadeUpdate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ProdutoCreate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ProdutoUpdate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ServicoCreate;
import br.ufrn.sigbarbershop.http.dto.CatalogoDtos.ServicoUpdate;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.FidelidadeCreate;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.FidelidadeUpdate;
import br.ufrn.sigbarbershop.http.dto.FidelidadeDtos.ResgateCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.CaixaCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.ClienteCompletoCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.ClienteCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.LoginRequest;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaUpdate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.RegistroClienteRequest;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.TelefoneCreate;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.TelefoneUpdate;
import br.ufrn.sigbarbershop.http.json.JsonParser;
import br.ufrn.sigbarbershop.service.LoyaltyRuleUpdate;
import br.ufrn.sigbarbershop.service.ProductUpdate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** #31: one block per payload — valid, each violation, extra fields, absent vs null. */
class DtosTest {

    private static Object json(String text) {
        return JsonParser.parse(text);
    }

    /** Types of the errors of an invalid payload, in order. */
    private static List<Object> errorTypes(Function<Object, ?> from, String text) {
        ValidationException e = assertThrows(ValidationException.class, () -> from.apply(json(text)));
        return e.errors().stream().map(m -> m.get("type")).toList();
    }

    private static List<Object> errorFields(Function<Object, ?> from, String text) {
        ValidationException e = assertThrows(ValidationException.class, () -> from.apply(json(text)));
        return e.errors().stream().map(m -> {
            List<?> loc = (List<?>) m.get("loc");
            return (Object) loc.get(loc.size() - 1);
        }).toList();
    }

    // ---- auth / people ----

    @Test
    void login() {
        LoginRequest l = LoginRequest.from(json("{\"email\": \"a@b.com\", \"senha\": \"x\"}"));
        assertEquals("a@b.com", l.email());
        assertEquals(List.of("missing", "missing"), errorTypes(LoginRequest::from, "{}"));
        assertEquals(List.of("string_too_long"), errorTypes(LoginRequest::from,
                "{\"email\": \"a@b.com\", \"senha\": \"" + "x".repeat(73) + "\"}"));
    }

    @Test
    void registerCustomer() {
        RegistroClienteRequest r = RegistroClienteRequest.from(json(
                "{\"nome\": \"Ana\", \"email\": \"a@b.com\", \"senha\": \"123456\", \"data_nascimento\": \"1990-03-15\","
                        + " \"preferencias\": \"degradê\", \"extra\": 1}"));
        assertEquals(LocalDate.of(1990, 3, 15), r.dataNascimento());
        assertEquals("degradê", r.preferencias());
        assertNull(r.cpf());
        assertEquals(List.of("string_too_short"), errorTypes(RegistroClienteRequest::from,
                "{\"nome\": \"Ana\", \"email\": \"a@b.com\", \"senha\": \"12345\"}"), "password 6..72");
        assertEquals(List.of("email"), errorFields(RegistroClienteRequest::from,
                "{\"nome\": \"Ana\", \"senha\": \"123456\"}"), "e-mail required here");
    }

    @Test
    void personCreateAndPartialUpdate() {
        PessoaCreate c = PessoaCreate.from(json("{\"nome\": \"Ana\", \"cpf\": \"111.111.111-11\", \"admin\": \"true\"}"));
        assertEquals("Ana", c.pessoa().nome());
        assertTrue(c.pessoa().admin());
        assertNull(c.pessoa().email());
        assertEquals(List.of("nome", "cpf"), errorFields(PessoaCreate::from,
                "{\"nome\": \"\", \"cpf\": \"123456789012345\"}"));

        PessoaUpdate u = PessoaUpdate.from(json("{\"email\": null, \"nome\": \"Ana Maria\"}"));
        assertTrue(u.email().isNull(), "explicit null writes NULL");
        assertEquals("Ana Maria", u.nome().value());
        assertFalse(u.cpf().isSent());
        assertFalse(u.admin().isSent());
        assertEquals(List.of("string_too_short"), errorTypes(PessoaUpdate::from, "{\"nome\": \"\"}"));
    }

    @Test
    void phones() {
        TelefoneCreate t = TelefoneCreate.from(json("{\"PESSOA_id_pessoa\": \"3\", \"telefone\": \"84999990000\"}"));
        assertEquals(3, t.pessoaId());
        assertEquals(List.of("greater_than", "string_too_long"), errorTypes(TelefoneCreate::from,
                "{\"PESSOA_id_pessoa\": 0, \"telefone\": \"" + "9".repeat(21) + "\"}"));
        assertFalse(TelefoneUpdate.from(json("{}")).telefone().isSent());
        assertEquals("1", TelefoneUpdate.from(json("{\"telefone\": \"1\"}")).telefone().value());
    }

    @Test
    void customersAndCashiers() {
        ClienteCreate c = ClienteCreate.from(json("{\"PESSOA_id_pessoa\": 1, \"observacoes\": \"alergia\"}"));
        assertEquals(1, c.pessoaId());
        assertEquals("alergia", c.observacoes());
        ClienteCompletoCreate cc = ClienteCompletoCreate.from(json(
                "{\"nome\": \"Ana\", \"email\": \"a@b.com\", \"preferencias\": \"baixo\"}"));
        assertEquals("Ana", cc.pessoa().nome());
        assertEquals("baixo", cc.preferencias(), "kept (finding N4: the original dropped it)");
        assertEquals(5, CaixaCreate.from(json("{\"PESSOA_id_pessoa\": 5}")).pessoaId());
        assertEquals(List.of("missing"), errorTypes(CaixaCreate::from, "{}"));
    }

    // ---- barbers and availabilities ----

    @Test
    void barbers() {
        BarbeiroCreate b = BarbeiroCreate.from(json("{\"PESSOA_id_pessoa\": 6, \"apelido\": \"Marcao\", \"comissao_percentual\": 40}"));
        assertEquals(Percentage.ofHundredths(4000), b.comissao());
        assertNull(BarbeiroCreate.from(json("{\"PESSOA_id_pessoa\": 6}")).comissao());

        BarbeiroUpdate u = BarbeiroUpdate.from(json("{\"comissao_percentual\": null}"));
        assertTrue(u.comissao().isNull());
        assertFalse(u.apelido().isSent());

        BarbeiroCompletoCreate cc = BarbeiroCompletoCreate.from(json("{\"nome\": \"Ze\", \"apelido\": \"Zezinho\"}"));
        assertEquals("Ze", cc.pessoa().nome());
        BarbeiroCompletoUpdate cu = BarbeiroCompletoUpdate.from(json("{\"nome\": \"Jose\", \"comissao_percentual\": 35}"));
        assertEquals("Jose", cu.pessoa().nome().value());
        assertEquals(Percentage.ofHundredths(3500), cu.barbeiro().comissao().value());
        assertEquals(List.of("string_too_long"), errorTypes(BarbeiroCreate::from,
                "{\"PESSOA_id_pessoa\": 6, \"apelido\": \"" + "a".repeat(61) + "\"}"));
    }

    @Test
    void availabilities() {
        DisponibilidadeCreate d = DisponibilidadeCreate.from(json(
                "{\"BARBEIRO_PESSOA_id_pessoa\": 6, \"dia_semana\": \"SEGUNDA\", \"hora_inicio\": \"08:00\", \"hora_fim\": \"12:00:00\"}"));
        assertEquals(DayOfWeekPt.SEGUNDA, d.dia());
        assertEquals(LocalTime.of(12, 0), d.fim());
        assertTrue(d.ativo(), "default true");

        ValidationException e = assertThrows(ValidationException.class, () -> DisponibilidadeCreate.from(json(
                "{\"BARBEIRO_PESSOA_id_pessoa\": 6, \"dia_semana\": \"SEGUNDA\", \"hora_inicio\": \"12:00\", \"hora_fim\": \"08:00\"}")));
        assertEquals("value_error", e.errors().get(0).get("type"));
        assertEquals(List.of("body"), e.errors().get(0).get("loc"));
        assertEquals("Value error, hora_fim deve ser posterior a hora_inicio", e.errors().get(0).get("msg"));

        assertEquals(List.of("literal_error"), errorTypes(DisponibilidadeCreate::from,
                "{\"BARBEIRO_PESSOA_id_pessoa\": 6, \"dia_semana\": \"segunda\", \"hora_inicio\": \"08:00\", \"hora_fim\": \"12:00\"}"));

        assertEquals(List.of("value_error"), errorTypes(DisponibilidadeUpdate::from,
                "{\"hora_inicio\": \"12:00\", \"hora_fim\": \"08:00\"}"));
        DisponibilidadeUpdate onlyEnd = DisponibilidadeUpdate.from(json("{\"hora_fim\": \"08:00\"}"));
        assertFalse(onlyEnd.inicio().isSent(), "checked by the service against the stored start");
    }

    // ---- catalog ----

    @Test
    void services() {
        ServicoCreate s = ServicoCreate.from(json(
                "{\"nome\": \"Corte\", \"preco\": \"35.00\", \"duracao_em_minutos\": 30, \"desconhecido\": 1}"));
        assertEquals(Money.ofCents(3500), s.preco());
        assertEquals(0, s.pontosGerados(), "default 0");
        assertTrue(s.ativo());
        assertEquals(List.of("greater_than_equal", "greater_than", "greater_than_equal"), errorTypes(ServicoCreate::from,
                "{\"nome\": \"Corte\", \"preco\": -1, \"duracao_em_minutos\": 0, \"pontos_gerados\": -1}"));

        ServicoUpdate u = ServicoUpdate.from(json("{\"preco\": 40, \"nome\": null}"));
        assertEquals(Money.ofCents(4000), u.toCommand().price());
        assertNull(u.toCommand().name(), "null on a NOT NULL column is ignored");
        assertTrue(u.toCommand().changesPrice());
    }

    @Test
    void products() {
        ProdutoCreate p = ProdutoCreate.from(json(
                "{\"nome\": \"Pomada\", \"preco_venda\": 45, \"preco_custo\": 20.5, \"categoria\": \"Finalizadores\"}"));
        assertEquals(Money.ofCents(2050), p.precoCusto());
        assertEquals("Finalizadores", p.categoria());
        assertEquals(List.of("preco_venda", "preco_custo"), errorFields(ProdutoCreate::from, "{\"nome\": \"Pomada\"}"));

        ProductUpdate clear = ProdutoUpdate.from(json("{\"categoria\": null}")).toCommand();
        assertTrue(clear.clearCategory());
        ProductUpdate keep = ProdutoUpdate.from(json("{\"preco_custo\": 25}")).toCommand();
        assertFalse(keep.clearCategory());
        assertEquals(Money.ofCents(2500), keep.costPrice());
    }

    // ---- appointments and sales (extra = forbid) ----

    @Test
    void appointmentCreate() {
        AtendimentoCreate a = AtendimentoCreate.from(json(
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"BARBEIRO_PESSOA_id_pessoa\": 6, \"data_hora_inicio\": \"2026-06-10T09:00\"}"));
        assertEquals(LocalDateTime.of(2026, 6, 10, 9, 0), a.inicio());
        assertEquals(AppointmentStatus.AGENDADO, a.status(), "default");
        assertNull(a.fim());
        assertEquals(List.of("extra_forbidden"), errorTypes(AtendimentoCreate::from,
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"BARBEIRO_PESSOA_id_pessoa\": 6, \"data_hora_inicio\": \"2026-06-10T09:00\","
                        + " \"servicos\": [1]}"));
        assertEquals(List.of("literal_error"), errorTypes(AtendimentoCreate::from,
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"BARBEIRO_PESSOA_id_pessoa\": 6, \"data_hora_inicio\": \"2026-06-10T09:00\","
                        + " \"status\": \"FEITO\"}"));
    }

    @Test
    void appointmentUpdatesAndLines() {
        AtendimentoUpdate u = AtendimentoUpdate.from(json("{\"observacoes\": null, \"status\": \"CANCELADO\"}"));
        assertTrue(u.observacoes().isNull());
        assertEquals(AppointmentStatus.CANCELADO, u.status().value());
        assertFalse(u.inicio().isSent());
        assertEquals(List.of("extra_forbidden"), errorTypes(AtendimentoUpdate::from, "{\"valor_total\": 10}"));

        assertEquals(AppointmentStatus.CONCLUIDO, AtendimentoStatusUpdate.from(json("{\"status\": \"CONCLUIDO\"}")).status());
        assertEquals(List.of("extra_forbidden"), errorTypes(AtendimentoStatusUpdate::from,
                "{\"status\": \"CONCLUIDO\", \"x\": 1}"));
        assertEquals(2, AtendimentoServicoCreate.from(json("{\"SERVICO_id_servico\": 2}")).servicoId());
        assertEquals(List.of("greater_than"), errorTypes(AtendimentoServicoCreate::from, "{\"SERVICO_id_servico\": 0}"));
    }

    @Test
    void sales() {
        VendaCreate v = VendaCreate.from(json(
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"CAIXA_PESSOA_id_pessoa\": 5, \"data_hora\": \"2026-06-10T09:00\","
                        + " \"forma_pagamento\": \"PIX\"}"));
        assertEquals(PaymentMethod.PIX, v.formaPagamento());
        assertEquals(Money.zero(), v.desconto(), "default 0.00");
        assertEquals(List.of("decimal_max_places"), errorTypes(VendaCreate::from,
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"CAIXA_PESSOA_id_pessoa\": 5, \"data_hora\": \"2026-06-10T09:00\","
                        + " \"forma_pagamento\": \"PIX\", \"desconto\": 1.005}"));
        assertEquals(List.of("extra_forbidden"), errorTypes(VendaCreate::from,
                "{\"CLIENTE_PESSOA_id_pessoa\": 1, \"CAIXA_PESSOA_id_pessoa\": 5, \"data_hora\": \"2026-06-10T09:00\","
                        + " \"forma_pagamento\": \"PIX\", \"status\": \"PAGA\"}"));

        assertEquals(SaleStatus.ESTORNADA, VendaStatusUpdate.from(json("{\"status\": \"ESTORNADA\"}")).status());
        VendaProdutoCreate l = VendaProdutoCreate.from(json("{\"PRODUTO_id_produto\": 3, \"quantidade\": \"2\"}"));
        assertEquals(2, l.quantidade());
        assertEquals(List.of("greater_than"), errorTypes(VendaProdutoCreate::from,
                "{\"PRODUTO_id_produto\": 3, \"quantidade\": 0}"));
    }

    // ---- loyalty and redemption ----

    @Test
    void loyaltyRules() {
        FidelidadeCreate f = FidelidadeCreate.from(json("{\"SERVICO_id_servico\": 1, \"pontos_acumulados\": 10}"));
        assertEquals(1, f.servicoId());
        assertNull(f.produtoId());
        assertEquals(0, f.pontosUso(), "default 0");
        assertTrue(f.ativo());
        assertEquals(List.of("greater_than_equal"), errorTypes(FidelidadeCreate::from,
                "{\"SERVICO_id_servico\": 1, \"pontos_uso\": -1}"));

        LoyaltyRuleUpdate move = FidelidadeUpdate.from(json("{\"SERVICO_id_servico\": null, \"PRODUTO_id_produto\": 4}")).toCommand();
        assertTrue(move.setService());
        assertNull(move.serviceId(), "null removes the service reference");
        assertTrue(move.setProduct());
        assertEquals(4, move.productId());
        LoyaltyRuleUpdate points = FidelidadeUpdate.from(json("{\"pontos_acumulados\": 3}")).toCommand();
        assertFalse(points.setService(), "absent keeps the reference");
        assertEquals(3, points.pointsEarned());
    }

    @Test
    void redemption() {
        ResgateCreate r = ResgateCreate.from(json("{\"FIDELIDADE_id_fidelidade\": 2, \"VENDA_id_venda\": 7}"));
        assertEquals(2, r.fidelidadeId());
        assertEquals(7, r.vendaId());
        assertNull(r.atendimentoId());
        assertEquals(List.of("missing"), errorTypes(ResgateCreate::from, "{\"VENDA_id_venda\": 7}"));
        assertEquals(List.of("extra_forbidden"), errorTypes(ResgateCreate::from,
                "{\"FIDELIDADE_id_fidelidade\": 2, \"pontos\": 999}"));
    }
}
