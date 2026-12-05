package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.util.List;

/**
 * Loyalty rules (routes #69–#73). Every operation runs in a transaction.
 *
 * <ul>
 *   <li>XOR service/product: 422 "Fidelidade deve referenciar exatamente um de SERVICO ou
 *       PRODUTO" (domain invariant of {@link LoyaltyRule}).</li>
 *   <li>The referenced item must exist: 404 "Servico/Produto nao encontrado" (finding N9; the
 *       original answered 500).</li>
 *   <li>At most one <b>active</b> rule per item: 409 "Item ja possui regra de fidelidade ativa"
 *       (finding N7; the original picked an arbitrary one).</li>
 *   <li>A rule already used in the points history cannot be deleted: 409 "Fidelidade possui
 *       historico de pontos" (same family as N3; the original answered 500).</li>
 * </ul>
 */
public final class LoyaltyRuleService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ ServiceOfferingRepository services;
    private final /*@ spec_public @*/ ProductRepository products;
    private final /*@ spec_public @*/ PointsMovementRepository movements;

    public LoyaltyRuleService(TransactionRunner tx, LoyaltyRuleRepository rules, ServiceOfferingRepository services,
                              ProductRepository products, PointsMovementRepository movements) {
        this.tx = tx;
        this.rules = rules;
        this.services = services;
        this.products = products;
        this.movements = movements;
    }

    /** {@code GET /fidelidades}: ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    public List<LoyaltyRule> list() {
        return tx.inTransaction(rules::findAll);
    }

    /** {@code GET /fidelidades/{id}}; 404 "Fidelidade nao encontrada". */
    //@ public normal_behavior
    //@   requires rules.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires !rules.exists(id);
    //@   signals_only NotFoundException;
    public LoyaltyRule get(int id) {
        return tx.inTransaction(() -> require(id));
    }

    /**
     * {@code POST /fidelidades}. {@code serviceId} / {@code productId}: the referenced item, or
     * {@code null}. 422 XOR; 404 item; 409 another active rule for the item.
     */
    //@ public normal_behavior
    //@   requires (serviceId == null) != (productId == null);
    //@   requires serviceId == null || services.exists(serviceId);
    //@   requires productId == null || products.exists(productId);
    //@   requires pointsEarned >= 0 && pointsToRedeem >= 0;
    //@   ensures \result.id() > 0 && rules.exists(\result.id());
    public LoyaltyRule create(/*@ nullable @*/ Integer serviceId, /*@ nullable @*/ Integer productId,
                              int pointsEarned, int pointsToRedeem, boolean active) {
        return tx.inTransaction(() -> {
            LoyaltyRule rule = new LoyaltyRule(orZero(serviceId), orZero(productId), pointsEarned, pointsToRedeem, active);
            checkItemExists(rule);
            checkSingleActive(rule, 0);
            rules.save(rule);
            return rule;
        });
    }

    /** {@code PUT /fidelidades/{id}} (partial): same rules as {@link #create}, applied to the merged rule. */
    //@ public normal_behavior
    //@   requires changes != null && rules.exists(id);
    //@   ensures \result.id() == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires changes != null && !rules.exists(id);
    //@   signals_only NotFoundException;
    public LoyaltyRule update(int id, LoyaltyRuleUpdate changes) {
        return tx.inTransaction(() -> {
            LoyaltyRule stored = require(id);
            int serviceId = changes.setService() ? orZero(changes.serviceId()) : stored.serviceId();
            int productId = changes.setProduct() ? orZero(changes.productId()) : stored.productId();
            LoyaltyRule merged = new LoyaltyRule(serviceId, productId,
                    changes.pointsEarned() != null ? changes.pointsEarned() : stored.pointsEarned(),
                    changes.pointsToRedeem() != null ? changes.pointsToRedeem() : stored.pointsToRedeem(),
                    changes.active() != null ? changes.active() : stored.active());
            checkItemExists(merged);
            checkSingleActive(merged, id);
            merged.assignId(id);
            rules.update(merged);
            return merged;
        });
    }

    /** {@code DELETE /fidelidades/{id}}: 404; 409 when the rule is already in the points history. */
    //@ public normal_behavior
    //@   requires rules.exists(id) && !movements.existsByRule(id);
    //@   ensures !rules.exists(id);
    //@ also
    //@ public exceptional_behavior
    //@   requires !rules.exists(id);
    //@   signals_only NotFoundException;
    //@ also
    //@ public exceptional_behavior
    //@   requires rules.exists(id) && movements.existsByRule(id);
    //@   signals_only ConflictException;
    public void delete(int id) {
        tx.<Void>inTransaction(() -> {
            require(id);
            if (movements.existsByRule(id)) {
                throw new ConflictException(DomainMessages.LOYALTY_HAS_POINTS);
            }
            rules.delete(id);
            return null;
        });
    }

    private LoyaltyRule require(int id) {
        LoyaltyRule rule = rules.findById(id);
        if (rule == null) {
            throw new NotFoundException(DomainMessages.LOYALTY_NOT_FOUND);
        }
        return rule;
    }

    /** Finding N9: the referenced service or product must exist (404). */
    private void checkItemExists(LoyaltyRule rule) {
        if (rule.isForService() && !services.exists(rule.serviceId())) {
            throw new NotFoundException(DomainMessages.SERVICE_NOT_FOUND);
        }
        if (!rule.isForService() && !products.exists(rule.productId())) {
            throw new NotFoundException(DomainMessages.PRODUCT_NOT_FOUND);
        }
    }

    /** Finding N7: an active rule may not coexist with another active rule for the same item (409). */
    private void checkSingleActive(LoyaltyRule rule, int selfId) {
        if (!rule.active()) {
            return;
        }
        for (LoyaltyRule other : rules.activeRules()) {
            boolean sameItem = rule.isForService()
                    ? other.serviceId() == rule.serviceId()
                    : other.productId() == rule.productId();
            if (sameItem && other.id() != selfId) {
                throw new ConflictException(DomainMessages.LOYALTY_ACTIVE_RULE_EXISTS);
            }
        }
    }

    private static int orZero(/*@ nullable @*/ Integer id) {
        return id == null ? 0 : id;
    }
}
