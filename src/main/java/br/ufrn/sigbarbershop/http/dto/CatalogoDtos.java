package br.ufrn.sigbarbershop.http.dto;

import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import br.ufrn.sigbarbershop.service.ProductUpdate;
import br.ufrn.sigbarbershop.service.ServiceOfferingUpdate;

/**
 * Payloads of services and products (original {@code servico_schema} and {@code produto_schema}).
 * Extra fields are ignored (these models do not forbid them).
 */
public final class CatalogoDtos {

    private CatalogoDtos() {
    }

    /** {@code ServicoCreate} ({@code POST /servicos}). */
    public record ServicoCreate(String nome, boolean ativo, Money preco, int duracaoEmMinutos, int pontosGerados) {
        public static ServicoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ServicoCreate s = r.isObject()
                    ? new ServicoCreate(r.requiredString("nome", 1, 80), r.boolOrDefault("ativo", true),
                            r.requiredMoney("preco"), r.requiredInt("duracao_em_minutos", Bound.GT0),
                            r.intOrDefault("pontos_gerados", Bound.GE0, 0))
                    : null;
            r.finish();
            return s;
        }
    }

    /** {@code ServicoUpdate} ({@code PUT /servicos/{id}}, partial). */
    public record ServicoUpdate(Patch<String> nome, Patch<Boolean> ativo, Patch<Money> preco,
                                Patch<Integer> duracaoEmMinutos, Patch<Integer> pontosGerados) {
        public static ServicoUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ServicoUpdate s = r.isObject()
                    ? new ServicoUpdate(r.patchString("nome", 1, 80), r.patchBool("ativo"), r.patchMoney("preco"),
                            r.patchInt("duracao_em_minutos", Bound.GT0), r.patchInt("pontos_gerados", Bound.GE0))
                    : null;
            r.finish();
            return s;
        }

        /**
         * Service command. These columns are NOT NULL, so an explicit {@code null} is treated as
         * "not sent" (the original answered 500 from the database).
         */
        public ServiceOfferingUpdate toCommand() {
            return new ServiceOfferingUpdate(nome.value(), ativo.value(), preco.value(),
                    duracaoEmMinutos.value(), pontosGerados.value());
        }
    }

    /** {@code ProdutoCreate} ({@code POST /produtos}). */
    public record ProdutoCreate(String nome, /*@ nullable @*/ String categoria, boolean ativo, Money precoVenda,
                                Money precoCusto, int pontosGerados) {
        public static ProdutoCreate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ProdutoCreate p = r.isObject()
                    ? new ProdutoCreate(r.requiredString("nome", 1, 80), r.optionalString("categoria", 0, 60),
                            r.boolOrDefault("ativo", true), r.requiredMoney("preco_venda"),
                            r.requiredMoney("preco_custo"), r.intOrDefault("pontos_gerados", Bound.GE0, 0))
                    : null;
            r.finish();
            return p;
        }
    }

    /** {@code ProdutoUpdate} ({@code PUT /produtos/{id}}, partial). */
    public record ProdutoUpdate(Patch<String> nome, Patch<String> categoria, Patch<Boolean> ativo,
                                Patch<Money> precoVenda, Patch<Money> precoCusto, Patch<Integer> pontosGerados) {
        public static ProdutoUpdate from(/*@ nullable @*/ Object json) {
            BodyReader r = new BodyReader(json);
            ProdutoUpdate p = r.isObject()
                    ? new ProdutoUpdate(r.patchString("nome", 1, 80), r.patchString("categoria", 0, 60),
                            r.patchBool("ativo"), r.patchMoney("preco_venda"), r.patchMoney("preco_custo"),
                            r.patchInt("pontos_gerados", Bound.GE0))
                    : null;
            r.finish();
            return p;
        }

        /** Service command; {@code "categoria": null} clears the category (nullable column). */
        public ProductUpdate toCommand() {
            return new ProductUpdate(nome.value(), categoria.value(), categoria.isNull(), ativo.value(),
                    precoVenda.value(), precoCusto.value(), pontosGerados.value());
        }
    }
}
