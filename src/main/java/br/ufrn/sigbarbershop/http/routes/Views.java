package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.ResponseMasking;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.service.AuthenticatedUser;
import br.ufrn.sigbarbershop.service.CustomerView;
import br.ufrn.sigbarbershop.service.PointsStatementEntry;
import br.ufrn.sigbarbershop.service.ProductView;
import br.ufrn.sigbarbershop.service.ServiceOfferingView;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * JSON bodies with the field names and key order of the original Pydantic response models
 * ({@code api/app/schemas}): base class fields first, then the subclass ones. Money is a
 * {@link BigDecimal} (serialized as {@code "35.00"}), the commission a Python float ({@code 40.0}).
 */
public final class Views {

    private Views() {
    }

    public static <T> List<Object> list(List<T> items, Function<T, Object> view) {
        List<Object> out = new ArrayList<>(items.size());
        for (T item : items) {
            out.add(view.apply(item));
        }
        return out;
    }

    /** {@code PessoaResponse}: nome, cpf, email, data_nascimento, admin, id_pessoa. */
    public static Map<String, Object> person(Person p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", p.name());
        m.put("cpf", p.cpf());
        m.put("email", p.email());
        m.put("data_nascimento", p.birthDate());
        m.put("admin", p.admin());
        m.put("id_pessoa", p.id());
        return m;
    }

    /** {@code UsuarioAtual}: id_pessoa, nome, email, role. */
    public static Map<String, Object> user(AuthenticatedUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_pessoa", u.person().id());
        m.put("nome", u.person().name());
        m.put("email", u.person().email());
        m.put("role", u.role().claim());
        return m;
    }

    /** {@code TelefoneResponse}: telefone, PESSOA_id_pessoa. */
    public static Map<String, Object> phone(Phone p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("telefone", p.number());
        m.put("PESSOA_id_pessoa", p.personId());
        return m;
    }

    /** {@code ClienteResponse}: PESSOA_id_pessoa, preferencias, observacoes, saldo_pontos. */
    public static Map<String, Object> customer(CustomerView v) {
        return customer(v.customer(), v.pointsBalance());
    }

    public static Map<String, Object> customer(Customer c, long balance) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("PESSOA_id_pessoa", c.id());
        m.put("preferencias", c.preferences());
        m.put("observacoes", c.notes());
        m.put("saldo_pontos", balance);
        return m;
    }

    /** {@code CaixaResponse}: PESSOA_id_pessoa. */
    public static Map<String, Object> cashier(Cashier c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("PESSOA_id_pessoa", c.id());
        return m;
    }

    /** {@code BarbeiroResponse}: PESSOA_id_pessoa, apelido, comissao_percentual (only for admins). */
    public static Map<String, Object> barber(Barber b, Role viewer) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("PESSOA_id_pessoa", b.id());
        m.put("apelido", b.nickname());
        m.put("comissao_percentual", ResponseMasking.adminOnly(viewer, percent(b.commission())));
        return m;
    }

    /** {@code {"barbeiro": ..., "pessoa": ...}} / {@code {"cliente": ..., "pessoa": ...}}. */
    public static Map<String, Object> pair(String key, Map<String, Object> first, Person person) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, first);
        m.put("pessoa", person(person));
        return m;
    }

    /**
     * {@code DisponibilidadeResponse}: dia_semana, hora_inicio, hora_fim, ativo, id_disponibilidade,
     * BARBEIRO_PESSOA_id_pessoa.
     */
    public static Map<String, Object> availability(Availability a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dia_semana", a.day());
        m.put("hora_inicio", a.start());
        m.put("hora_fim", a.end());
        m.put("ativo", a.active());
        m.put("id_disponibilidade", a.id());
        m.put("BARBEIRO_PESSOA_id_pessoa", a.barberId());
        return m;
    }

    /**
     * {@code AtendimentoResponse}: id_atendimento, CLIENTE_PESSOA_id_pessoa, BARBEIRO_PESSOA_id_pessoa,
     * data_hora_inicio, data_hora_fim, status, valor_total, observacoes.
     */
    public static Map<String, Object> appointment(Appointment a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_atendimento", a.id());
        m.put("CLIENTE_PESSOA_id_pessoa", a.clientId());
        m.put("BARBEIRO_PESSOA_id_pessoa", a.barberId());
        m.put("data_hora_inicio", a.start());
        m.put("data_hora_fim", a.end());
        m.put("status", a.status());
        m.put("valor_total", money(a.total()));
        m.put("observacoes", a.notes());
        return m;
    }

    /** {@code AtendimentoServicoResponse}: ATENDIMENTO_id_atendimento, SERVICO_id_servico, preco_cobrado. */
    public static Map<String, Object> appointmentItem(int appointmentId, AppointmentItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ATENDIMENTO_id_atendimento", appointmentId);
        m.put("SERVICO_id_servico", item.serviceId());
        m.put("preco_cobrado", money(item.charged()));
        return m;
    }

    /** One element of {@code GET /barbeiros/{id}/horarios-ocupados}. */
    public static Map<String, Object> busySlot(LocalDateTime start) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("data_hora_inicio", start);
        return m;
    }

    // ---- catalog, sales, loyalty and points (Fernando's half of #34) ----

    /**
     * {@code ServicoResponse}: nome, ativo, preco, duracao_em_minutos, pontos_gerados, id_servico.
     * Price, duration and points come from the current history entry ({@code null} without one).
     */
    public static Map<String, Object> service(ServiceOfferingView v) {
        ServicePriceEntry c = v.current();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", v.service().name());
        m.put("ativo", v.service().active());
        m.put("preco", c == null ? null : money(c.price()));
        m.put("duracao_em_minutos", c == null ? null : c.durationMinutes());
        m.put("pontos_gerados", c == null ? null : c.points());
        m.put("id_servico", v.service().id());
        return m;
    }

    /**
     * {@code HistoricoServicoResponse}: id_historico, SERVICO_id_servico, preco, duracao_em_minutos,
     * pontos_gerados, data_inicio, data_fim, ativo.
     */
    public static Map<String, Object> serviceHistory(int serviceId, ServicePriceEntry e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_historico", e.id());
        m.put("SERVICO_id_servico", serviceId);
        m.put("preco", money(e.price()));
        m.put("duracao_em_minutos", e.durationMinutes());
        m.put("pontos_gerados", e.points());
        m.put("data_inicio", e.startDate());
        m.put("data_fim", e.endDate());
        m.put("ativo", e.active());
        return m;
    }

    /**
     * {@code ProdutoResponse}: nome, categoria, ativo, preco_venda, preco_custo, pontos_gerados,
     * id_produto. {@code preco_custo} only for admins on reads ({@code showCost} is true on the
     * create/update answers, as in the original).
     */
    public static Map<String, Object> product(ProductView v, boolean showCost) {
        ProductPriceEntry c = v.current();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", v.product().name());
        m.put("categoria", v.product().category());
        m.put("ativo", v.product().active());
        m.put("preco_venda", c == null ? null : money(c.salePrice()));
        m.put("preco_custo", c == null || !showCost ? null : money(c.costPrice()));
        m.put("pontos_gerados", c == null ? null : c.points());
        m.put("id_produto", v.product().id());
        return m;
    }

    /**
     * {@code HistoricoProdutoResponse}: id_historico, PRODUTO_id_produto, preco_venda, preco_custo,
     * pontos_gerados, data_inicio, data_fim, ativo.
     */
    public static Map<String, Object> productHistory(int productId, ProductPriceEntry e, boolean showCost) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_historico", e.id());
        m.put("PRODUTO_id_produto", productId);
        m.put("preco_venda", money(e.salePrice()));
        m.put("preco_custo", showCost ? money(e.costPrice()) : null);
        m.put("pontos_gerados", e.points());
        m.put("data_inicio", e.startDate());
        m.put("data_fim", e.endDate());
        m.put("ativo", e.active());
        return m;
    }

    /**
     * {@code VendaResponse}: id_venda, CLIENTE_PESSOA_id_pessoa, CAIXA_PESSOA_id_pessoa, data_hora,
     * valor_total, status, forma_pagamento, desconto.
     */
    public static Map<String, Object> sale(Sale s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_venda", s.id());
        m.put("CLIENTE_PESSOA_id_pessoa", s.clientId());
        m.put("CAIXA_PESSOA_id_pessoa", s.cashierId());
        m.put("data_hora", s.dateTime());
        m.put("valor_total", money(s.total()));
        m.put("status", s.status());
        m.put("forma_pagamento", s.paymentMethod());
        m.put("desconto", money(s.discount()));
        return m;
    }

    /** {@code VendaProdutoResponse}: VENDA_id_venda, PRODUTO_id_produto, quantidade, preco_unitario. */
    public static Map<String, Object> saleItem(int saleId, SaleItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("VENDA_id_venda", saleId);
        m.put("PRODUTO_id_produto", item.productId());
        m.put("quantidade", item.quantity());
        m.put("preco_unitario", money(item.unitPrice()));
        return m;
    }

    /**
     * {@code FidelidadeResponse}: SERVICO_id_servico, PRODUTO_id_produto, pontos_acumulados,
     * pontos_uso, ativo, id_fidelidade (the absent reference is {@code null}).
     */
    public static Map<String, Object> loyaltyRule(LoyaltyRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("SERVICO_id_servico", r.serviceId() > 0 ? r.serviceId() : null);
        m.put("PRODUTO_id_produto", r.productId() > 0 ? r.productId() : null);
        m.put("pontos_acumulados", r.pointsEarned());
        m.put("pontos_uso", r.pointsToRedeem());
        m.put("ativo", r.active());
        m.put("id_fidelidade", r.id());
        return m;
    }

    /** {@code SaldoPontosResponse}: CLIENTE_PESSOA_id_pessoa, saldo. */
    public static Map<String, Object> balance(int clientId, long balance) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("CLIENTE_PESSOA_id_pessoa", clientId);
        m.put("saldo", balance);
        return m;
    }

    /**
     * One line of the points statement. The original {@code HistoricoPontosResponse} fields
     * (id_movimentacao, CLIENTE_PESSOA_id_pessoa, VENDA_id_venda, FIDELIDADE_id_fidelidade, pontos,
     * tipo_movimentacao, data_movimentacao) plus what the original frontend reads (decision
     * D5/N2 = c): {@code id_historico}, {@code descricao} and {@code tipo_movimentacao} in lower case
     * ({@code "acumulo"} / {@code "resgate"}). {@code ATENDIMENTO_id_atendimento} is the new origin
     * column (decision D1); the absent origin is {@code null}.
     */
    public static Map<String, Object> pointsEntry(PointsStatementEntry e) {
        return pointsEntry(e.movement(), e.kind(), e.description());
    }

    public static Map<String, Object> pointsEntry(PointsMovement mv, String kind, String description) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id_movimentacao", mv.id());
        m.put("id_historico", mv.id());
        m.put("CLIENTE_PESSOA_id_pessoa", mv.clientId());
        m.put("VENDA_id_venda", mv.saleId() > 0 ? mv.saleId() : null);
        m.put("ATENDIMENTO_id_atendimento", mv.appointmentId() > 0 ? mv.appointmentId() : null);
        m.put("FIDELIDADE_id_fidelidade", mv.ruleId());
        m.put("pontos", mv.points());
        m.put("tipo_movimentacao", kind);
        m.put("descricao", description);
        m.put("data_movimentacao", mv.dateTime());
        return m;
    }

    public static BigDecimal money(Money value) {
        return BigDecimal.valueOf(value.cents(), 2);
    }

    /** Commission as a Python float ({@code 40.0}, {@code 33.33}), or {@code null}. */
    public static /*@ nullable @*/ Double percent(/*@ nullable @*/ Percentage value) {
        return value == null ? null : value.hundredths() / 100.0;
    }
}
