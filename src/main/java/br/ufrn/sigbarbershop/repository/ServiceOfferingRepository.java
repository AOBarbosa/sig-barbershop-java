package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import java.util.List;

/**
 * Services ({@code SERVICO}) and their price history ({@code HISTORICO_SERVICO}). Abstract state
 * as in {@link PersonRepository}; {@code count} counts services (history rows are part of
 * {@code contents}). A service linked to appointments cannot be deleted
 * ({@link AppointmentRepository#existsByService}, 409); deleting it also removes its price
 * history (decision D5/N3).
 */
public interface ServiceOfferingRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ ServiceOffering findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All services, ordered by name ({@code ORDER BY nome}). */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<ServiceOffering> findAll();

    /** Inserts and assigns the id (unique, {@code > 0}). The initial price goes through {@link #savePriceHistory}. */
    //@ public normal_behavior
    //@   requires service != null && service.id() == 0;
    //@   assignable contents, service.id;
    //@   ensures service.id() > 0;
    //@   ensures !\old(exists(service.id()));
    //@   ensures exists(service.id());
    //@   ensures count == \old(count) + 1;
    void save(ServiceOffering service);

    //@ public normal_behavior
    //@   requires service != null && service.id() > 0 && exists(service.id());
    //@   assignable contents;
    //@   ensures exists(service.id());
    //@   ensures count == \old(count);
    void update(ServiceOffering service);

    /** Removes the item together with its price history (decision D5/N3). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);

    /**
     * Price history of the service in insertion order ({@code id_historico}); empty when it has
     * none. The {@code GET /servicos/{id}/historico} order ({@code data_inicio} desc) is applied by
     * the service layer.
     */
    //@ public normal_behavior
    //@   requires exists(serviceId);
    //@   ensures \result != null;
    //@ spec_pure
    PriceHistory<ServicePriceEntry> priceHistory(int serviceId);

    /**
     * Persists {@code history} after a creation or a price change: inserts the entries with
     * {@code id == 0} (assigning their ids) and updates the closed ones.
     */
    //@ public normal_behavior
    //@   requires history != null && exists(serviceId);
    //@   assignable contents, history.entries[*].id;
    //@   ensures (\forall int i; 0 <= i && i < history.size; history.entries[i].id > 0);
    //@   ensures count == \old(count);
    void savePriceHistory(int serviceId, PriceHistory<ServicePriceEntry> history);
}
