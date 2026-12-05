package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyCalculator;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Counter sales (routes #61–#68). Every operation runs in a transaction.
 *
 * <ul>
 *   <li>Lines take the current sale price of the product (422 "Produto sem preco vigente") and
 *       only while the sale is {@code ABERTA} (D5/N6, 409).</li>
 *   <li>Status changes follow the state machine (P2, 409). On {@code → PAGA} the client accrues
 *       {@code pointsEarned × quantity} for each product with an active rule, one {@code ACUMULA}
 *       movement per line.</li>
 *   <li>On {@code PAGA → ESTORNADA} each accrual of the sale gets a compensating {@code USA}
 *       movement; if the balance no longer covers it the refund is refused (422 "Saldo de pontos
 *       insuficiente") and nothing changes (decision on refunds, 05/12).</li>
 *   <li>A sale with points movements cannot be deleted (409 "Venda possui historico de pontos").</li>
 * </ul>
 */
public final class SaleService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ SaleRepository sales;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ CashierRepository cashiers;
    private final /*@ spec_public @*/ ProductRepository products;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ PointsMovementRepository movements;
    private final /*@ spec_public @*/ Clock clock;

    public SaleService(TransactionRunner tx, SaleRepository sales, CustomerRepository customers,
                       CashierRepository cashiers, ProductRepository products, LoyaltyRuleRepository rules,
                       PointsMovementRepository movements, Clock clock) {
        this.tx = tx;
        this.sales = sales;
        this.customers = customers;
        this.cashiers = cashiers;
        this.products = products;
        this.rules = rules;
        this.movements = movements;
        this.clock = clock;
    }

    /** {@code GET /vendas}: newest first. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<Sale> list() {
        return tx.inTransaction(sales::findAll);
    }

    /** {@code GET /vendas/{id}}; 404 "Venda nao encontrada". */
    //@ public normal_behavior
    //@   requires sales.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !sales.exists(id);
    //@   signals_only NotFoundException;
    public Sale get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /** {@code GET /vendas/{id}/produtos}: lines ordered by product id. */
    //@ public normal_behavior
    //@   requires sales.exists(id);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !sales.exists(id);
    //@   signals_only NotFoundException;
    public List<SaleItem> items(int id) {
        return tx.inTransaction(() -> {
            List<SaleItem> items = new ArrayList<>(require(id).items());
            items.sort(Comparator.comparingInt(SaleItem::productId));
            return items;
        });
    }

    /** {@code POST /vendas}: {@code ABERTA}, no lines; 404 client / cashier. */
    //@ public normal_behavior
    //@   requires dateTime != null && paymentMethod != null && discount != null;
    //@   requires customers.exists(clientId) && cashiers.exists(cashierId);
    //@   ensures \result.id() > 0 && \result.status() == SaleStatus.ABERTA;
    //@ also
    //@ public exceptional_behavior
    //@   requires dateTime != null && paymentMethod != null && discount != null;
    //@   requires !customers.exists(clientId) || !cashiers.exists(cashierId);
    //@   signals_only NotFoundException;
    public Sale create(int clientId, int cashierId, LocalDateTime dateTime, PaymentMethod paymentMethod,
                       Money discount) {
        return tx.inTransaction(() -> {
            if (!customers.exists(clientId)) {
                throw new NotFoundException(DomainMessages.CLIENT_NOT_FOUND);
            }
            if (!cashiers.exists(cashierId)) {
                throw new NotFoundException(DomainMessages.CASHIER_NOT_FOUND);
            }
            Sale sale = new Sale(clientId, cashierId, dateTime, paymentMethod, discount);
            sales.save(sale);
            return sale;
        });
    }

    /**
     * {@code POST /vendas/{id}/produtos}: 404 sale / product; 409 sale not open or product already
     * linked; 422 product without current price. The unit price is the current sale price.
     */
    //@ public normal_behavior
    //@   requires sales.exists(saleId) && products.exists(productId) && quantity > 0;
    //@   ensures \result.id() == saleId && \result.hasProduct(productId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !sales.exists(saleId) || !products.exists(productId);
    //@   signals_only NotFoundException;
    public Sale addItem(int saleId, int productId, int quantity) {
        return tx.inTransaction(() -> {
            Sale sale = require(saleId);
            if (!products.exists(productId)) {
                throw new NotFoundException(DomainMessages.PRODUCT_NOT_FOUND);
            }
            if (!sale.status().isOpen()) {
                throw new ConflictException(DomainMessages.SALE_NOT_OPEN);
            }
            if (sale.hasProduct(productId)) {
                throw new ConflictException(DomainMessages.PRODUCT_ALREADY_LINKED);
            }
            ProductPriceEntry current = products.priceHistory(productId).current();
            if (current == null) {
                throw new BusinessRuleException(DomainMessages.PRODUCT_WITHOUT_PRICE);
            }
            sale.addItem(productId, quantity, current.salePrice());
            sales.update(sale);
            return sale;
        });
    }

    /** {@code DELETE /vendas/{id}/produtos/{pid}}: 404 sale / product / line; 409 sale not open. */
    //@ public normal_behavior
    //@   requires sales.exists(saleId) && products.exists(productId);
    //@   ensures !\result.hasProduct(productId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !sales.exists(saleId) || !products.exists(productId);
    //@   signals_only NotFoundException;
    public Sale removeItem(int saleId, int productId) {
        return tx.inTransaction(() -> {
            Sale sale = require(saleId);
            if (!products.exists(productId)) {
                throw new NotFoundException(DomainMessages.PRODUCT_NOT_FOUND);
            }
            sale.removeItem(productId);
            sales.update(sale);
            return sale;
        });
    }

    /**
     * {@code PATCH /vendas/{id}/status}: state machine (P2, 409); accrual on {@code PAGA};
     * compensating redemption on {@code ESTORNADA} (422 when the balance does not cover it).
     */
    //@ public normal_behavior
    //@   requires next != null && sales.exists(id);
    //@   ensures \result.id() == id && \result.status() == next;
    //@ also
    //@ public exceptional_behavior
    //@   requires next != null && !sales.exists(id);
    //@   signals_only NotFoundException;
    public Sale changeStatus(int id, SaleStatus next) {
        return tx.inTransaction(() -> {
            Sale sale = require(id);
            sale.changeStatus(next);
            if (next == SaleStatus.PAGA) {
                accrue(sale);
            } else if (next == SaleStatus.ESTORNADA) {
                reverse(sale);
            }
            sales.update(sale);
            return sale;
        });
    }

    /** {@code DELETE /vendas/{id}}: 404; 409 when the sale already has points movements. */
    //@ public normal_behavior
    //@   requires sales.exists(id) && !movements.existsBySale(id);
    //@   ensures !sales.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !sales.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires sales.exists(id) && movements.existsBySale(id);
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (movements.existsBySale(id)) {
                throw new ConflictException(DomainMessages.SALE_HAS_POINTS);
            }
            sales.delete(id);
            return null;
        });
    }

    /** One ACUMULA per line whose product has an active rule ({@code pointsEarned × quantity}). */
    private void accrue(Sale sale) {
        LoyaltyRule[] active = rules.activeRules();
        LocalDateTime now = LocalDateTime.now(clock);
        for (SaleItem item : sale.items()) {
            int index = LoyaltyCalculator.activeRuleForProduct(active, item.productId());
            if (index < 0) {
                continue;
            }
            LoyaltyRule rule = active[index];
            long points = (long) rule.pointsEarned() * item.quantity();
            if (points > 0) {
                movements.save(PointsMovement.forSale(sale.clientId(), sale.id(), rule.id(),
                        Math.toIntExact(points), MovementType.ACUMULA, now));
            }
        }
    }

    /** A compensating USA for each ACUMULA of the sale, if the balance covers them (422 otherwise). */
    private void reverse(Sale sale) {
        List<PointsMovement> history = movements.findByClient(sale.clientId());
        List<PointsMovement> accruals = new ArrayList<>();
        long total = 0;
        for (PointsMovement m : history) {
            if (m.saleId() == sale.id() && m.type() == MovementType.ACUMULA) {
                accruals.add(m);
                total = total + m.points();
            }
        }
        if (total == 0) {
            return;
        }
        PointsLedger ledger = PointsLedger.of(history.toArray(new PointsMovement[0]));
        ledger.redeem(total);
        LocalDateTime now = LocalDateTime.now(clock);
        for (PointsMovement m : accruals) {
            movements.save(PointsMovement.forSale(sale.clientId(), sale.id(), m.ruleId(), m.points(),
                    MovementType.USA, now));
        }
    }

    private Sale require(int id) {
        Sale sale = sales.findById(id);
        if (sale == null) {
            throw new NotFoundException(DomainMessages.SALE_NOT_FOUND);
        }
        return sale;
    }
}
