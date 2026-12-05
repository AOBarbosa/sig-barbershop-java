package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Service catalog (routes #40–#45). Every operation runs in a transaction. "Today" for the price
 * history comes from the injected {@link Clock} (MIGRATION_PLAN §6).
 */
public final class ServiceOfferingService {

    /** {@code GET /servicos/{id}/historico}: {@code data_inicio DESC}, ties by id DESC (N10). */
    static final Comparator<ServicePriceEntry> NEWEST_FIRST = Comparator
            .comparing(ServicePriceEntry::startDate).thenComparingInt(ServicePriceEntry::id).reversed();

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ ServiceOfferingRepository services;
    private final /*@ spec_public @*/ AppointmentRepository appointments;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ Clock clock;

    public ServiceOfferingService(TransactionRunner tx, ServiceOfferingRepository services,
                                  AppointmentRepository appointments, LoyaltyRuleRepository rules, Clock clock) {
        this.tx = tx;
        this.services = services;
        this.appointments = appointments;
        this.rules = rules;
        this.clock = clock;
    }

    /** {@code GET /servicos}: ordered by name, each with its current price. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<ServiceOfferingView> list() {
        return tx.inTransaction(() -> {
            List<ServiceOfferingView> out = new ArrayList<>();
            for (ServiceOffering s : services.findAll()) {
                out.add(new ServiceOfferingView(s, services.priceHistory(s.id()).current()));
            }
            return out;
        });
    }

    /** {@code GET /servicos/{id}}; 404 "Servico nao encontrado". */
    //@ public normal_behavior
    //@   requires services.exists(id);
    //@   ensures \result.service().id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !services.exists(id);
    //@   signals_only NotFoundException;
    public ServiceOfferingView get(int id) {
        return tx.inTransaction(() -> view(require(id)));
    }

    /** {@code GET /servicos/{id}/historico}: newest first; 404 when the service does not exist. */
    //@ public normal_behavior
    //@   requires services.exists(id);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !services.exists(id);
    //@   signals_only NotFoundException;
    public List<ServicePriceEntry> history(int id) {
        return tx.inTransaction(() -> {
            require(id);
            List<ServicePriceEntry> entries = new ArrayList<>(services.priceHistory(id).entries());
            entries.sort(NEWEST_FIRST);
            return entries;
        });
    }

    /** {@code POST /servicos}: the service plus its first price entry, starting today. */
    //@ public normal_behavior
    //@   requires name != null && price != null && durationMinutes > 0 && points >= 0;
    //@   ensures \result.service().id() > 0 && \result.current() != null;
    public ServiceOfferingView create(String name, boolean active, Money price, int durationMinutes, int points) {
        return tx.inTransaction(() -> {
            ServiceOffering service = new ServiceOffering(name, active);
            services.save(service);
            PriceHistory<ServicePriceEntry> history = services.priceHistory(service.id());
            history.changePrice(ServicePriceEntry.opening(today(), price, durationMinutes, points));
            services.savePriceHistory(service.id(), history);
            return view(service);
        });
    }

    /**
     * {@code PUT /servicos/{id}} (partial). Item fields update the row; history fields close the
     * current entry and open a new one today, completing missing values from the current entry.
     */
    //@ public normal_behavior
    //@   requires changes != null && services.exists(id);
    //@   ensures \result.service().id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires changes != null && !services.exists(id);
    //@   signals_only NotFoundException;
    public ServiceOfferingView update(int id, ServiceOfferingUpdate changes) {
        return tx.inTransaction(() -> {
            ServiceOffering stored = require(id);
            ServiceOffering updated = stored;
            if (changes.name() != null || changes.active() != null) {
                updated = new ServiceOffering(
                        changes.name() != null ? changes.name() : stored.name(),
                        changes.active() != null ? changes.active() : stored.active());
                updated.assignId(id);
                services.update(updated);
            }
            if (changes.changesPrice()) {
                PriceHistory<ServicePriceEntry> history = services.priceHistory(id);
                ServicePriceEntry current = history.current();
                Money price = changes.price() != null ? changes.price() : requireCurrent(current).price();
                int duration = changes.durationMinutes() != null
                        ? changes.durationMinutes() : requireCurrent(current).durationMinutes();
                int points = changes.points() != null ? changes.points() : requireCurrent(current).points();
                history.changePrice(ServicePriceEntry.opening(today(), price, duration, points));
                services.savePriceHistory(id, history);
            }
            return view(updated);
        });
    }

    /**
     * {@code DELETE /servicos/{id}}: 404; 409 with appointments or with a loyalty rule; otherwise
     * removes the service and its price history (decision D5/N3).
     */
    //@ public normal_behavior
    //@   requires services.exists(id) && !appointments.existsByService(id) && !rules.existsByService(id);
    //@   ensures !services.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !services.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires services.exists(id) && (appointments.existsByService(id) || rules.existsByService(id));
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (appointments.existsByService(id)) {
                throw new ConflictException(DomainMessages.SERVICE_HAS_APPOINTMENTS);
            }
            if (rules.existsByService(id)) {
                throw new ConflictException(DomainMessages.SERVICE_HAS_LOYALTY_RULE);
            }
            services.delete(id);
            return null;
        });
    }

    private ServiceOffering require(int id) {
        ServiceOffering service = services.findById(id);
        if (service == null) {
            throw new NotFoundException(DomainMessages.SERVICE_NOT_FOUND);
        }
        return service;
    }

    private ServiceOfferingView view(ServiceOffering service) {
        return new ServiceOfferingView(service, services.priceHistory(service.id()).current());
    }

    /** A partial price change needs a current entry to complete the missing values (422 otherwise). */
    private static ServicePriceEntry requireCurrent(/*@ nullable @*/ ServicePriceEntry current) {
        if (current == null) {
            throw new BusinessRuleException(DomainMessages.SERVICE_WITHOUT_PRICE);
        }
        return current;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
