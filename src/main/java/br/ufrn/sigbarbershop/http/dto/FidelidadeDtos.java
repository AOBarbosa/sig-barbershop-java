package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import br.ufrn.sigbarbershop.service.LoyaltyRuleUpdate;
import java.util.Set;

/**
 * Payloads of loyalty rules (original {@code fidelidade_schema}; extra fields ignored, references
 * without a {@code gt} constraint, as in the original) and of the additive redemption route
 * ({@code POST /clientes/{id}/pontos/resgates}, decision D3 = A).
 */
public final class FidelidadeDtos {

    private FidelidadeDtos() {
    }

    /**
     * {@code FidelidadeCreate} ({@code POST /fidelidades}). The XOR between the two references is a
     * business rule (422 from the domain), not a format error.
     */
    public record FidelidadeCreate(/*@ nullable @*/ Integer servicoId, /*@ nullable @*/ Integer produtoId,
                                   int pontosAcumulados, int pontosUso, boolean ativo) {
        public static FidelidadeCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            FidelidadeCreate f = r.isObject()
                    ? new FidelidadeCreate(r.optionalInt("SERVICO_id_servico", Bound.NONE),
                            r.optionalInt("PRODUTO_id_produto", Bound.NONE),
                            r.intOrDefault("pontos_acumulados", Bound.GE0, 0), r.intOrDefault("pontos_uso", Bound.GE0, 0),
                            r.boolOrDefault("ativo", true))
                    : null;
            r.finish();
            return f;
        }
    }

    /** {@code FidelidadeUpdate} ({@code PUT /fidelidades/{id}}, partial; a reference sent as null removes it). */
    public record FidelidadeUpdate(Patch<Integer> servicoId, Patch<Integer> produtoId, Patch<Integer> pontosAcumulados,
                                   Patch<Integer> pontosUso, Patch<Boolean> ativo) {
        public static FidelidadeUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            FidelidadeUpdate f = r.isObject()
                    ? new FidelidadeUpdate(r.patchInt("SERVICO_id_servico", Bound.NONE),
                            r.patchInt("PRODUTO_id_produto", Bound.NONE), r.patchInt("pontos_acumulados", Bound.GE0),
                            r.patchInt("pontos_uso", Bound.GE0), r.patchBool("ativo"))
                    : null;
            r.finish();
            return f;
        }

        /** Service command: the references keep the tri-state; the other NOT NULL fields ignore an explicit null. */
        public LoyaltyRuleUpdate toCommand() {
            return new LoyaltyRuleUpdate(servicoId.isSent(), servicoId.value(), produtoId.isSent(), produtoId.value(),
                    pontosAcumulados.value(), pontosUso.value(), ativo.value());
        }
    }

    /**
     * Redemption ({@code POST /clientes/{id}/pontos/resgates}, new route, D3 = A): the rule and
     * exactly one origin (sale or appointment) of the client; checked by the service (422).
     * Unknown fields are forbidden, as in the other strict payloads.
     */
    public record ResgateCreate(int fidelidadeId, /*@ nullable @*/ Integer vendaId, /*@ nullable @*/ Integer atendimentoId) {
        public static ResgateCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ResgateCreate c = null;
            if (r.isObject()) {
                c = new ResgateCreate(r.requiredInt("FIDELIDADE_id_fidelidade", Bound.GT0),
                        r.optionalInt("VENDA_id_venda", Bound.GT0), r.optionalInt("ATENDIMENTO_id_atendimento", Bound.GT0));
                r.forbidExtra(Set.of("FIDELIDADE_id_fidelidade", "VENDA_id_venda", "ATENDIMENTO_id_atendimento"));
            }
            r.finish();
            return c;
        }
    }
}
