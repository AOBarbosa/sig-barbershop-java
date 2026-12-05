package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import java.time.LocalDate;

/**
 * Payloads of people, auth, phones, customers and cashiers (original {@code pessoa_schema},
 * {@code auth_schema}, {@code telefone_schema}, {@code cliente_schema}, {@code caixa_schema}).
 * Field names and constraints are the original Pydantic ones; extra fields are ignored.
 */
public final class PessoaDtos {

    private PessoaDtos() {
    }

    /** Fields of {@code PessoaBase}, shared by every "pessoa + ..." payload. */
    public record PessoaFields(String nome, /*@ nullable @*/ String cpf, /*@ nullable @*/ String email,
                               /*@ nullable @*/ LocalDate dataNascimento, boolean admin) {

        static PessoaFields read(BodyReader r) {
            return new PessoaFields(
                    r.requiredString("nome", 1, 100),
                    r.optionalString("cpf", 0, 14),
                    r.optionalString("email", 0, 100),
                    r.optionalDate("data_nascimento"),
                    r.boolOrDefault("admin", false));
        }
    }

    /** {@code PessoaCreate} ({@code POST /pessoas}). */
    public record PessoaCreate(PessoaFields pessoa) {
        public static PessoaCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            PessoaFields p = r.isObject() ? PessoaFields.read(r) : null;
            r.finish();
            return new PessoaCreate(p);
        }
    }

    /** {@code PessoaUpdate} ({@code PUT /pessoas/{id}}, partial: absent ≠ null). */
    public record PessoaUpdate(Patch<String> nome, Patch<String> cpf, Patch<String> email,
                               Patch<LocalDate> dataNascimento, Patch<Boolean> admin) {

        static PessoaUpdate read(BodyReader r) {
            return new PessoaUpdate(
                    r.patchString("nome", 1, 100),
                    r.patchString("cpf", 0, 14),
                    r.patchString("email", 0, 100),
                    r.patchDate("data_nascimento"),
                    r.patchBool("admin"));
        }

        public static PessoaUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            PessoaUpdate u = r.isObject() ? read(r) : null;
            r.finish();
            return u;
        }
    }

    /** {@code LoginRequest} ({@code POST /auth/login}). */
    public record LoginRequest(String email, String senha) {
        public static LoginRequest from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            LoginRequest l = r.isObject()
                    ? new LoginRequest(r.requiredString("email", 1, 100), r.requiredString("senha", 1, 72))
                    : null;
            r.finish();
            return l;
        }
    }

    /** {@code RegistroClienteRequest} ({@code POST /auth/registrar-cliente}): e-mail required, password 6..72. */
    public record RegistroClienteRequest(String nome, /*@ nullable @*/ String cpf, String email,
                                         /*@ nullable @*/ LocalDate dataNascimento, String senha,
                                         /*@ nullable @*/ String preferencias, /*@ nullable @*/ String observacoes) {
        public static RegistroClienteRequest from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            RegistroClienteRequest q = r.isObject()
                    ? new RegistroClienteRequest(
                            r.requiredString("nome", 1, 100),
                            r.optionalString("cpf", 0, 14),
                            r.requiredString("email", 1, 100),
                            r.optionalDate("data_nascimento"),
                            r.requiredString("senha", 6, 72),
                            r.optionalString("preferencias", 0, Integer.MAX_VALUE),
                            r.optionalString("observacoes", 0, Integer.MAX_VALUE))
                    : null;
            r.finish();
            return q;
        }
    }

    /** {@code TelefoneCreate} ({@code POST /telefones}). */
    public record TelefoneCreate(int pessoaId, String telefone) {
        public static TelefoneCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            TelefoneCreate t = r.isObject()
                    ? new TelefoneCreate(r.requiredInt("PESSOA_id_pessoa", Bound.GT0), r.requiredString("telefone", 1, 20))
                    : null;
            r.finish();
            return t;
        }
    }

    /** {@code TelefoneUpdate} ({@code PUT /telefones/{pessoa_id}/{telefone}}). */
    public record TelefoneUpdate(Patch<String> telefone) {
        public static TelefoneUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            TelefoneUpdate t = r.isObject() ? new TelefoneUpdate(r.patchString("telefone", 1, 20)) : null;
            r.finish();
            return t;
        }
    }

    /** {@code ClienteCreate} ({@code POST /clientes}). */
    public record ClienteCreate(int pessoaId, /*@ nullable @*/ String preferencias, /*@ nullable @*/ String observacoes) {
        public static ClienteCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ClienteCreate c = r.isObject()
                    ? new ClienteCreate(r.requiredInt("PESSOA_id_pessoa", Bound.GT0),
                            r.optionalString("preferencias", 0, Integer.MAX_VALUE),
                            r.optionalString("observacoes", 0, Integer.MAX_VALUE))
                    : null;
            r.finish();
            return c;
        }
    }

    /** {@code ClienteCompletoCreate} ({@code POST /clientes/completo}): person fields + customer fields, flat. */
    public record ClienteCompletoCreate(PessoaFields pessoa, /*@ nullable @*/ String preferencias,
                                        /*@ nullable @*/ String observacoes) {
        public static ClienteCompletoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ClienteCompletoCreate c = r.isObject()
                    ? new ClienteCompletoCreate(PessoaFields.read(r),
                            r.optionalString("preferencias", 0, Integer.MAX_VALUE),
                            r.optionalString("observacoes", 0, Integer.MAX_VALUE))
                    : null;
            r.finish();
            return c;
        }
    }

    /** {@code CaixaCreate} ({@code POST /caixas}). */
    public record CaixaCreate(int pessoaId) {
        public static CaixaCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            CaixaCreate c = r.isObject() ? new CaixaCreate(r.requiredInt("PESSOA_id_pessoa", Bound.GT0)) : null;
            r.finish();
            return c;
        }
    }
}
