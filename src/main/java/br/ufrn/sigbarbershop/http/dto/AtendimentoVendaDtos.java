package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Payloads of appointments and sales (original {@code atendimento_schema} and
 * {@code venda_schema}). All of them have {@code extra="forbid"}: an unknown field gives 422
 * {@code extra_forbidden}.
 */
public final class AtendimentoVendaDtos {

    private AtendimentoVendaDtos() {
    }

    /** {@code AtendimentoCreate} ({@code POST /atendimentos}). */
    public record AtendimentoCreate(int clienteId, int barbeiroId, LocalDateTime inicio, /*@ nullable @*/ LocalDateTime fim,
                                    AppointmentStatus status, /*@ nullable @*/ String observacoes) {
        private static final Set<String> FIELDS = Set.of("CLIENTE_PESSOA_id_pessoa", "BARBEIRO_PESSOA_id_pessoa",
                "data_hora_inicio", "data_hora_fim", "status", "observacoes");

        public static AtendimentoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            AtendimentoCreate a = null;
            if (r.isObject()) {
                a = new AtendimentoCreate(r.requiredInt("CLIENTE_PESSOA_id_pessoa", Bound.GT0),
                        r.requiredInt("BARBEIRO_PESSOA_id_pessoa", Bound.GT0), r.requiredDateTime("data_hora_inicio"),
                        r.optionalDateTime("data_hora_fim"),
                        r.enumOrDefault("status", AppointmentStatus.class, AppointmentStatus.AGENDADO),
                        r.optionalString("observacoes", 0, Integer.MAX_VALUE));
                r.forbidExtra(FIELDS);
            }
            r.finish();
            return a;
        }
    }

    /** {@code AtendimentoUpdate} ({@code PUT /atendimentos/{id}}, partial). */
    public record AtendimentoUpdate(Patch<Integer> clienteId, Patch<Integer> barbeiroId, Patch<LocalDateTime> inicio,
                                    Patch<LocalDateTime> fim, Patch<AppointmentStatus> status, Patch<String> observacoes) {
        public static AtendimentoUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            AtendimentoUpdate a = null;
            if (r.isObject()) {
                a = new AtendimentoUpdate(r.patchInt("CLIENTE_PESSOA_id_pessoa", Bound.GT0),
                        r.patchInt("BARBEIRO_PESSOA_id_pessoa", Bound.GT0), r.patchDateTime("data_hora_inicio"),
                        r.patchDateTime("data_hora_fim"), r.patchEnum("status", AppointmentStatus.class),
                        r.patchString("observacoes", 0, Integer.MAX_VALUE));
                r.forbidExtra(AtendimentoCreate.FIELDS);
            }
            r.finish();
            return a;
        }
    }

    /** {@code AtendimentoStatusUpdate} ({@code PATCH /atendimentos/{id}/status}). */
    public record AtendimentoStatusUpdate(AppointmentStatus status) {
        public static AtendimentoStatusUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            AtendimentoStatusUpdate a = null;
            if (r.isObject()) {
                a = new AtendimentoStatusUpdate(r.requiredEnum("status", AppointmentStatus.class));
                r.forbidExtra(Set.of("status"));
            }
            r.finish();
            return a;
        }
    }

    /** {@code AtendimentoServicoCreate} ({@code POST /atendimentos/{id}/servicos}). */
    public record AtendimentoServicoCreate(int servicoId) {
        public static AtendimentoServicoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            AtendimentoServicoCreate a = null;
            if (r.isObject()) {
                a = new AtendimentoServicoCreate(r.requiredInt("SERVICO_id_servico", Bound.GT0));
                r.forbidExtra(Set.of("SERVICO_id_servico"));
            }
            r.finish();
            return a;
        }
    }

    /** {@code VendaCreate} ({@code POST /vendas}); {@code desconto}: {@code ge=0, max_digits=10, decimal_places=2}. */
    public record VendaCreate(int clienteId, int caixaId, LocalDateTime dataHora, PaymentMethod formaPagamento,
                              Money desconto) {
        public static VendaCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            VendaCreate v = null;
            if (r.isObject()) {
                v = new VendaCreate(r.requiredInt("CLIENTE_PESSOA_id_pessoa", Bound.GT0),
                        r.requiredInt("CAIXA_PESSOA_id_pessoa", Bound.GT0), r.requiredDateTime("data_hora"),
                        r.requiredEnum("forma_pagamento", PaymentMethod.class), r.strictMoneyOrZero("desconto"));
                r.forbidExtra(Set.of("CLIENTE_PESSOA_id_pessoa", "CAIXA_PESSOA_id_pessoa", "data_hora",
                        "forma_pagamento", "desconto"));
            }
            r.finish();
            return v;
        }
    }

    /** {@code VendaStatusUpdate} ({@code PATCH /vendas/{id}/status}). */
    public record VendaStatusUpdate(SaleStatus status) {
        public static VendaStatusUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            VendaStatusUpdate v = null;
            if (r.isObject()) {
                v = new VendaStatusUpdate(r.requiredEnum("status", SaleStatus.class));
                r.forbidExtra(Set.of("status"));
            }
            r.finish();
            return v;
        }
    }

    /** {@code VendaProdutoCreate} ({@code POST /vendas/{id}/produtos}). */
    public record VendaProdutoCreate(int produtoId, int quantidade) {
        public static VendaProdutoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            VendaProdutoCreate v = null;
            if (r.isObject()) {
                v = new VendaProdutoCreate(r.requiredInt("PRODUTO_id_produto", Bound.GT0),
                        r.requiredInt("quantidade", Bound.GT0));
                r.forbidExtra(Set.of("PRODUTO_id_produto", "quantidade"));
            }
            r.finish();
            return v;
        }
    }
}
