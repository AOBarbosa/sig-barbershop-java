package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Product catalog (routes #46–#51). Every operation runs in a transaction. "Today" for the price
 * history comes from the injected {@link Clock}. Masking the cost price is the HTTP layer's job.
 */
public final class ProductService {

    /** {@code GET /produtos/{id}/historico}: {@code data_inicio DESC}, ties by id DESC. */
    static final Comparator<ProductPriceEntry> NEWEST_FIRST = Comparator
            .comparing(ProductPriceEntry::startDate).thenComparingInt(ProductPriceEntry::id).reversed();

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ ProductRepository products;
    private final /*@ spec_public @*/ SaleRepository sales;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ Clock clock;

    public ProductService(TransactionRunner tx, ProductRepository products, SaleRepository sales,
                          LoyaltyRuleRepository rules, Clock clock) {
        this.tx = tx;
        this.products = products;
        this.sales = sales;
        this.rules = rules;
        this.clock = clock;
    }

    /** {@code GET /produtos}: ordered by name, each with its current price. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<ProductView> list() {
        return tx.inTransaction(() -> {
            List<ProductView> out = new ArrayList<>();
            for (Product p : products.findAll()) {
                out.add(new ProductView(p, products.priceHistory(p.id()).current()));
            }
            return out;
        });
    }

    /** {@code GET /produtos/{id}}; 404 "Produto nao encontrado". */
    //@ public normal_behavior
    //@   requires products.exists(id);
    //@   ensures \result.product().id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !products.exists(id);
    //@   signals_only NotFoundException;
    public ProductView get(int id) {
        return tx.inTransaction(() -> view(require(id)));
    }

    /** {@code GET /produtos/{id}/historico}: newest first; 404 when the product does not exist. */
    //@ public normal_behavior
    //@   requires products.exists(id);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !products.exists(id);
    //@   signals_only NotFoundException;
    public List<ProductPriceEntry> history(int id) {
        return tx.inTransaction(() -> {
            require(id);
            List<ProductPriceEntry> entries = new ArrayList<>(products.priceHistory(id).entries());
            entries.sort(NEWEST_FIRST);
            return entries;
        });
    }

    /** {@code POST /produtos}: the product plus its first price entry, starting today. */
    //@ public normal_behavior
    //@   requires name != null && salePrice != null && costPrice != null && points >= 0;
    //@   ensures \result.product().id() > 0 && \result.current() != null;
    public ProductView create(String name, /*@ nullable @*/ String category, boolean active,
                              Money salePrice, Money costPrice, int points) {
        return tx.inTransaction(() -> {
            Product product = new Product(name, category, active);
            products.save(product);
            PriceHistory<ProductPriceEntry> history = products.priceHistory(product.id());
            history.changePrice(ProductPriceEntry.opening(today(), salePrice, costPrice, points));
            products.savePriceHistory(product.id(), history);
            return view(product);
        });
    }

    /**
     * {@code PUT /produtos/{id}} (partial). Item fields update the row; history fields close the
     * current entry and open a new one today, completing missing values from the current entry.
     */
    //@ public normal_behavior
    //@   requires changes != null && products.exists(id);
    //@   ensures \result.product().id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires changes != null && !products.exists(id);
    //@   signals_only NotFoundException;
    public ProductView update(int id, ProductUpdate changes) {
        return tx.inTransaction(() -> {
            Product stored = require(id);
            Product updated = stored;
            if (changes.name() != null || changes.category() != null || changes.clearCategory()
                    || changes.active() != null) {
                String category = changes.clearCategory() ? null
                        : changes.category() != null ? changes.category() : stored.category();
                updated = new Product(
                        changes.name() != null ? changes.name() : stored.name(),
                        category,
                        changes.active() != null ? changes.active() : stored.active());
                updated.assignId(id);
                products.update(updated);
            }
            if (changes.changesPrice()) {
                PriceHistory<ProductPriceEntry> history = products.priceHistory(id);
                ProductPriceEntry current = history.current();
                Money sale = changes.salePrice() != null ? changes.salePrice() : requireCurrent(current).salePrice();
                Money cost = changes.costPrice() != null ? changes.costPrice() : requireCurrent(current).costPrice();
                int points = changes.points() != null ? changes.points() : requireCurrent(current).points();
                history.changePrice(ProductPriceEntry.opening(today(), sale, cost, points));
                products.savePriceHistory(id, history);
            }
            return view(updated);
        });
    }

    /**
     * {@code DELETE /produtos/{id}}: 404; 409 when sold or with a loyalty rule; otherwise removes
     * the product and its price history (decision D5/N3).
     */
    //@ public normal_behavior
    //@   requires products.exists(id) && !sales.existsByProduct(id) && !rules.existsByProduct(id);
    //@   ensures !products.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !products.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires products.exists(id) && (sales.existsByProduct(id) || rules.existsByProduct(id));
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (sales.existsByProduct(id)) {
                throw new ConflictException(DomainMessages.PRODUCT_HAS_MOVEMENTS);
            }
            if (rules.existsByProduct(id)) {
                throw new ConflictException(DomainMessages.PRODUCT_HAS_LOYALTY_RULE);
            }
            products.delete(id);
            return null;
        });
    }

    private Product require(int id) {
        Product product = products.findById(id);
        if (product == null) {
            throw new NotFoundException(DomainMessages.PRODUCT_NOT_FOUND);
        }
        return product;
    }

    private ProductView view(Product product) {
        return new ProductView(product, products.priceHistory(product.id()).current());
    }

    /** A partial price change needs a current entry to complete the missing values (422 otherwise). */
    private static ProductPriceEntry requireCurrent(/*@ nullable @*/ ProductPriceEntry current) {
        if (current == null) {
            throw new BusinessRuleException(DomainMessages.PRODUCT_WITHOUT_PRICE);
        }
        return current;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
