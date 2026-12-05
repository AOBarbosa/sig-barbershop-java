package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.domain.ResponseMasking;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.service.AuthenticatedUser;
import br.ufrn.sigbarbershop.service.CustomerView;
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

    public static BigDecimal money(Money value) {
        return BigDecimal.valueOf(value.cents(), 2);
    }

    /** Commission as a Python float ({@code 40.0}, {@code 33.33}), or {@code null}. */
    public static /*@ nullable @*/ Double percent(/*@ nullable @*/ Percentage value) {
        return value == null ? null : value.hundredths() / 100.0;
    }
}
