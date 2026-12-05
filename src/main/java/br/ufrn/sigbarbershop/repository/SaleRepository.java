package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.Sale;
import java.util.List;

/**
 * Sales ({@code VENDA}) with their product lines ({@code VENDA_PRODUTO}): the aggregate is stored
 * and loaded as a whole. {@code valor_total} is persisted from {@code Sale.total()} (D5/N5).
 * Abstract state as in {@link PersonRepository}.
 */
public interface SaleRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    /** The sale with its lines, or {@code null}. */
    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ Sale findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All sales, newest first ({@code ORDER BY data_hora DESC, id_venda DESC}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<Sale> findAll();

    /** Inserts the sale and its lines and assigns the id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires sale != null && sale.id() == 0;
    //@   assignable contents, sale.id;
    //@   ensures sale.id() > 0;
    //@   ensures !\old(exists(sale.id()));
    //@   ensures exists(sale.id());
    //@   ensures count == \old(count) + 1;
    void save(Sale sale);

    /** Replaces status, lines and total of a stored sale. */
    //@ public normal_behavior
    //@   requires sale != null && sale.id() > 0 && exists(sale.id());
    //@   assignable contents;
    //@   ensures exists(sale.id());
    //@   ensures count == \old(count);
    void update(Sale sale);

    /** Removes the sale (lines cascade). A sale with points movements is decision D5/N3 (service). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);

    /** Blocks deleting a customer (409). */
    //@ public normal_behavior
    //@ pure
    boolean existsByClient(int clientId);

    /** Blocks deleting a cashier (409 "Caixa possui vendas vinculadas"). */
    //@ public normal_behavior
    //@ pure
    boolean existsByCashier(int cashierId);

    /** Blocks deleting a product (409 "Produto possui movimentacoes vinculadas"). */
    //@ public normal_behavior
    //@ pure
    boolean existsByProduct(int productId);
}
