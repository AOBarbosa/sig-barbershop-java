package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaFields;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaUpdate;
import java.time.LocalTime;

/**
 * Payloads of barbers and availabilities (original {@code barbeiro_schema} and
 * {@code disponibilidade_schema}). Extra fields are ignored.
 */
public final class BarbeiroDtos {

    private static final String END_BEFORE_START = "hora_fim deve ser posterior a hora_inicio";

    private BarbeiroDtos() {
    }

    /** {@code BarbeiroCreate} ({@code POST /barbeiros}). */
    public record BarbeiroCreate(int pessoaId, /*@ nullable @*/ String apelido, /*@ nullable @*/ Percentage comissao) {
        public static BarbeiroCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            BarbeiroCreate b = r.isObject()
                    ? new BarbeiroCreate(r.requiredInt("PESSOA_id_pessoa", Bound.GT0),
                            r.optionalString("apelido", 0, 60), r.optionalPercentage("comissao_percentual"))
                    : null;
            r.finish();
            return b;
        }
    }

    /** {@code BarbeiroUpdate} ({@code PUT /barbeiros/{id}}, partial). */
    public record BarbeiroUpdate(Patch<String> apelido, Patch<Percentage> comissao) {
        static BarbeiroUpdate read(BodyReader r) {
            return new BarbeiroUpdate(r.patchString("apelido", 0, 60), r.patchPercentage("comissao_percentual"));
        }

        public static BarbeiroUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            BarbeiroUpdate b = r.isObject() ? read(r) : null;
            r.finish();
            return b;
        }
    }

    /** {@code BarbeiroCompletoCreate} ({@code POST /barbeiros/completo}): person + barber fields, flat. */
    public record BarbeiroCompletoCreate(PessoaFields pessoa, /*@ nullable @*/ String apelido,
                                         /*@ nullable @*/ Percentage comissao) {
        public static BarbeiroCompletoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            BarbeiroCompletoCreate b = r.isObject()
                    ? new BarbeiroCompletoCreate(PessoaFields.read(r), r.optionalString("apelido", 0, 60),
                            r.optionalPercentage("comissao_percentual"))
                    : null;
            r.finish();
            return b;
        }
    }

    /** {@code BarbeiroCompletoUpdate} ({@code PUT /barbeiros/{id}/completo}, partial). */
    public record BarbeiroCompletoUpdate(PessoaUpdate pessoa, BarbeiroUpdate barbeiro) {
        public static BarbeiroCompletoUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            BarbeiroCompletoUpdate b = r.isObject()
                    ? new BarbeiroCompletoUpdate(PessoaUpdate.read(r), BarbeiroUpdate.read(r))
                    : null;
            r.finish();
            return b;
        }
    }

    /** {@code DisponibilidadeCreate} ({@code POST /disponibilidades}); {@code hora_fim > hora_inicio}. */
    public record DisponibilidadeCreate(int barbeiroId, DayOfWeekPt dia, LocalTime inicio, LocalTime fim, boolean ativo) {
        public static DisponibilidadeCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            DisponibilidadeCreate d = null;
            if (r.isObject()) {
                DayOfWeekPt dia = r.requiredEnum("dia_semana", DayOfWeekPt.class);
                LocalTime inicio = r.requiredTime("hora_inicio");
                LocalTime fim = r.requiredTime("hora_fim");
                boolean ativo = r.boolOrDefault("ativo", true);
                int barbeiro = r.requiredInt("BARBEIRO_PESSOA_id_pessoa", Bound.GT0);
                r.finish();
                if (!fim.isAfter(inicio)) {
                    r.modelError(END_BEFORE_START);
                }
                d = new DisponibilidadeCreate(barbeiro, dia, inicio, fim, ativo);
            }
            r.finish();
            return d;
        }
    }

    /** {@code DisponibilidadeUpdate} ({@code PUT /disponibilidades/{id}}, partial); checks the times only when both are sent. */
    public record DisponibilidadeUpdate(Patch<DayOfWeekPt> dia, Patch<LocalTime> inicio, Patch<LocalTime> fim,
                                        Patch<Boolean> ativo) {
        public static DisponibilidadeUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            DisponibilidadeUpdate d = null;
            if (r.isObject()) {
                d = new DisponibilidadeUpdate(r.patchEnum("dia_semana", DayOfWeekPt.class),
                        r.patchTime("hora_inicio"), r.patchTime("hora_fim"), r.patchBool("ativo"));
                r.finish();
                if (d.inicio().hasValue() && d.fim().hasValue() && !d.fim().value().isAfter(d.inicio().value())) {
                    r.modelError(END_BEFORE_START);
                }
            }
            r.finish();
            return d;
        }
    }
}
