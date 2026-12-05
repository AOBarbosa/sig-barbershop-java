package br.ufrn.sigbarbershop.repository;

import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import java.util.List;

/**
 * Loyalty rules ({@code FIDELIDADE}). Abstract state as in {@link PersonRepository}. "At most one
 * active rule per item" (finding N7) is enforced by the service with {@link #activeRules()}.
 */
public interface LoyaltyRuleRepository {

    //@ public model instance \datagroup contents;
    //@ public model instance int count; //@ in contents;
    //@ public instance invariant count >= 0;

    //@ public normal_behavior
    //@   ensures \result == null || \result.id() == id;
    //@ spec_pure
    /*@ nullable @*/ LoyaltyRule findById(int id);

    //@ public normal_behavior
    //@   ensures \result == (findById(id) != null);
    //@ pure
    boolean exists(int id);

    /** All rules, ordered by id. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@ spec_pure
    List<LoyaltyRule> findAll();

    /** Active rules ordered by id, as the array {@code LoyaltyCalculator} takes. */
    //@ public normal_behavior
    //@   ensures \result != null;
    //@   ensures (\forall int i; 0 <= i && i < \result.length; \result[i] != null && \result[i].active);
    //@ spec_pure
    LoyaltyRule[] activeRules();

    /** A rule (active or not) references the service: blocks deleting it (409, decision D5/N3). */
    //@ public normal_behavior
    //@ pure
    boolean existsByService(int serviceId);

    /** A rule (active or not) references the product: blocks deleting it (409, decision D5/N3). */
    //@ public normal_behavior
    //@ pure
    boolean existsByProduct(int productId);

    /** Inserts and assigns the id (unique, {@code > 0}). */
    //@ public normal_behavior
    //@   requires rule != null && rule.id() == 0;
    //@   assignable contents, rule.id;
    //@   ensures rule.id() > 0;
    //@   ensures !\old(exists(rule.id()));
    //@   ensures exists(rule.id());
    //@   ensures count == \old(count) + 1;
    void save(LoyaltyRule rule);

    //@ public normal_behavior
    //@   requires rule != null && rule.id() > 0 && exists(rule.id());
    //@   assignable contents;
    //@   ensures exists(rule.id());
    //@   ensures count == \old(count);
    void update(LoyaltyRule rule);

    /** Removes the rule. A rule already used in movements is decision D5/N3 (service). */
    //@ public normal_behavior
    //@   requires exists(id);
    //@   assignable contents;
    //@   ensures !exists(id);
    //@   ensures count == \old(count) - 1;
    void delete(int id);
}
