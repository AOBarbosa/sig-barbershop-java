package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.util.List;

/**
 * Cashiers (routes #23–#26). Who may call each route (admin; finding N1 would open the reads to
 * staff) is decided by the HTTP layer, not here.
 */
public final class CashierService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ CashierRepository cashiers;
    private final /*@ spec_public @*/ PersonRepository people;
    private final /*@ spec_public @*/ SaleRepository sales;

    public CashierService(TransactionRunner tx, CashierRepository cashiers, PersonRepository people,
                          SaleRepository sales) {
        this.tx = tx;
        this.cashiers = cashiers;
        this.people = people;
        this.sales = sales;
    }

    /** {@code GET /caixas}: ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<Cashier> list() {
        return tx.inTransaction(cashiers::findAll);
    }

    /** {@code GET /caixas/{id}}; 404 "Caixa nao encontrado". */
    //@ public normal_behavior
    //@   requires cashiers.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !cashiers.exists(id);
    //@   signals_only NotFoundException;
    public Cashier get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /** {@code POST /caixas}: 404 "Pessoa nao encontrada"; 409 "Pessoa ja esta cadastrada como caixa". */
    //@ public normal_behavior
    //@   requires people.exists(personId) && !cashiers.exists(personId);
    //@   ensures \result.id() == personId && cashiers.exists(personId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !people.exists(personId);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires people.exists(personId) && cashiers.exists(personId);
    //@   signals_only ConflictException;
    public Cashier create(int personId) {
        return tx.inTransaction(() -> {
            if (!people.exists(personId)) {
                throw new NotFoundException(DomainMessages.PERSON_NOT_FOUND);
            }
            if (cashiers.exists(personId)) {
                throw new ConflictException(DomainMessages.ALREADY_CASHIER);
            }
            Cashier cashier = new Cashier(personId);
            cashiers.save(cashier);
            return cashier;
        });
    }

    /** {@code DELETE /caixas/{id}}: 404; 409 "Caixa possui vendas vinculadas". */
    //@ public normal_behavior
    //@   requires cashiers.exists(id) && !sales.existsByCashier(id);
    //@   ensures !cashiers.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !cashiers.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires cashiers.exists(id) && sales.existsByCashier(id);
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (sales.existsByCashier(id)) {
                throw new ConflictException(DomainMessages.CASHIER_HAS_SALES);
            }
            cashiers.delete(id);
            return null;
        });
    }

    private Cashier require(int id) {
        Cashier cashier = cashiers.findById(id);
        if (cashier == null) {
            throw new NotFoundException(DomainMessages.CASHIER_NOT_FOUND);
        }
        return cashier;
    }
}
