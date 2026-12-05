package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import java.util.List;

/**
 * Products ({@code PRODUTO}) and their price history ({@code HISTORICO_PRODUTO}). Abstract state
 * as in {@link PersonRepository}; {@code count} counts products. A product sold in a sale cannot
 * be deleted ({@link SaleRepository#existsByProduct}, 409 "Produto possui movimentacoes
 * vinculadas"); deleting it also removes its price history (decision D5/N3).
 */
public interface ProductRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Product findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All products, ordered by name ({@code ORDER BY nome}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Product> findAll();

    /** Inserts and assigns the id (unique, {@code > 0}). The initial price goes through {@link #savePriceHistory}. */
    //@ public normal_behavior
    //@   requires product != null && product.id() == 0;
    //@   assignable contents, product.id;
    //@   ensures product.id() > 0;
    //@   ensures !\old(exists(product.id()));
    //@   ensures exists(product.id());
    //@   ensures count == \old(count) + 1;
    void save(Product product);

    //@ public normal_behavior
    //@   requires product != null && product.id() > 0 && exists(product.id());
    //@   assignable contents;
    //@   ensures exists(product.id());
    //@   ensures count == \old(count);
    void update(Product product);

    /** Removes the item together with its price history (decision D5/N3). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);

    /** Price history in insertion order ({@code id_historico}); empty when it has none. */
    //@ public normal_behavior
    //@   requires exists(productId);
    //@   ensures \result != null;
    //@ spec_pure
    PriceHistory<ProductPriceEntry> priceHistory(int productId);

    /** Persists {@code history}: inserts new entries (assigning ids) and updates the closed ones. */
    //@ public normal_behavior
    //@   requires history != null && exists(productId);
    //@   assignable contents, history.entries[*].id;
    //@   ensures (\forall int i; 0 <= i && i < history.size; history.entries[i].id > 0);
    //@   ensures count == \old(count);
    void savePriceHistory(int productId, PriceHistory<ProductPriceEntry> history);
}
