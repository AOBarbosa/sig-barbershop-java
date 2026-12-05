package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.PriceEntry;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Helpers shared by the in-memory repositories.
 *
 * <p>Mutable aggregates ({@link Sale}, {@link Appointment}, price entries) are stored and returned
 * as <b>copies</b>, so the in-memory repositories behave like the JDBC ones (every load gives a
 * new object, changes only persist through {@code update}) and a snapshot can share the stored
 * objects safely. Immutable entities are shared.
 */
final class Copies {

    /**
     * Name order like MySQL's {@code utf8mb4_unicode_ci}: case- and accent-insensitive
     * (Portuguese collator, primary strength).
     */
    static final Comparator<String> NAME_ORDER;

    static {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY);
        NAME_ORDER = collator::compare;
    }

    private Copies() {
    }

    static Sale copy(Sale s) {
        return Sale.restore(s.id(), s.clientId(), s.cashierId(), s.dateTime(), s.paymentMethod(),
                s.discount(), s.status(), s.items());
    }

    static Appointment copy(Appointment a) {
        return Appointment.restore(a.id(), a.clientId(), a.barberId(), a.start(), a.status(), a.items(),
                a.end(), a.notes());
    }

    static ServicePriceEntry copy(ServicePriceEntry e) {
        ServicePriceEntry c = new ServicePriceEntry(e.startDate(), e.endDate(), e.active(),
                e.price(), e.durationMinutes(), e.points());
        keepId(e, c);
        return c;
    }

    static ProductPriceEntry copy(ProductPriceEntry e) {
        ProductPriceEntry c = new ProductPriceEntry(e.startDate(), e.endDate(), e.active(),
                e.salePrice(), e.costPrice(), e.points());
        keepId(e, c);
        return c;
    }

    static List<ServicePriceEntry> copyServiceEntries(List<ServicePriceEntry> entries) {
        List<ServicePriceEntry> out = new ArrayList<>(entries.size());
        for (ServicePriceEntry e : entries) {
            out.add(copy(e));
        }
        return out;
    }

    static List<ProductPriceEntry> copyProductEntries(List<ProductPriceEntry> entries) {
        List<ProductPriceEntry> out = new ArrayList<>(entries.size());
        for (ProductPriceEntry e : entries) {
            out.add(copy(e));
        }
        return out;
    }

    static <E extends PriceEntry> PriceHistory<E> history(List<E> copies) {
        return PriceHistory.of(copies);
    }

    private static void keepId(PriceEntry from, PriceEntry to) {
        if (from.id() > 0) {
            to.assignId(from.id());
        }
    }
}
