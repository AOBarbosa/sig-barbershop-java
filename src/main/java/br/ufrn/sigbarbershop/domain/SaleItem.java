package br.ufrn.sigbarbershop.domain;

/**
 * One product line of a sale ({@code VENDA_PRODUTO}): quantity times the unit price copied from
 * the current price history when the item was added. Immutable.
 *
 * <p>Amounts are kept in cents ({@code long}) so the invariants are over primitives
 * (docs/jml-notes.md, R7/R16).
 */
public final class SaleItem {

    /** Upper bound on the quantity of one line (keeps every product provably overflow-free). */
    public static final int MAX_QUANTITY = 1_000_000;

    private final /*@ spec_public @*/ int productId;
    private final /*@ spec_public @*/ int quantity;
    private final /*@ spec_public @*/ long unitCents;
    private final /*@ spec_public @*/ long subtotalCents;

    //@ public invariant productId > 0;
    //@ public invariant 0 < quantity && quantity <= MAX_QUANTITY;
    //@ public invariant 0 <= unitCents && unitCents <= Money.MAX_CENTS;
    //@ public invariant subtotalCents == unitCents * quantity;
    //@ public invariant 0 <= subtotalCents && subtotalCents <= Money.MAX_CENTS;

    //@ public normal_behavior
    //@   requires unitPrice != null;
    //@   requires productId > 0 && 0 < quantity && quantity <= MAX_QUANTITY;
    //@   requires unitPrice.cents * quantity <= Money.MAX_CENTS;
    //@   ensures this.productId == productId && this.quantity == quantity;
    //@   ensures this.unitCents == unitPrice.cents;
    //@   ensures this.subtotalCents == unitPrice.cents * quantity;
    //@ also
    //@ public exceptional_behavior
    //@   requires unitPrice != null;
    //@   requires productId <= 0 || quantity <= 0 || quantity > MAX_QUANTITY
    //@            || unitPrice.cents * quantity > Money.MAX_CENTS;
    //@   signals_only IllegalArgumentException, ArithmeticException;
    //@ pure
    public SaleItem(int productId, int quantity, Money unitPrice) {
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be > 0");
        }
        if (quantity <= 0 || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException("quantity out of range");
        }
        long unit = unitPrice.cents();
        // Division keeps the overflow test itself overflow-free.
        if (unit > Money.MAX_CENTS / quantity) {
            throw new ArithmeticException("money overflow");
        }
        this.productId = productId;
        this.quantity = quantity;
        this.unitCents = unit;
        this.subtotalCents = unit * quantity;
    }

    //@ public normal_behavior
    //@   ensures \result == productId;
    //@ pure helper
    public int productId() {
        return productId;
    }

    //@ public normal_behavior
    //@   ensures \result == quantity;
    //@ pure helper
    public int quantity() {
        return quantity;
    }

    /** Unit price copied from the price history ({@code preco_unitario}). */
    //@ public normal_behavior
    //@   ensures \result.cents == unitCents;
    //@ spec_pure
    public Money unitPrice() {
        return Money.ofCents(unitCents);
    }

    /** {@code quantity × unitPrice} in cents. */
    //@ public normal_behavior
    //@   ensures \result == subtotalCents;
    //@ pure helper
    public long subtotalCents() {
        return subtotalCents;
    }

    /** {@code quantity × unitPrice}. */
    //@ public normal_behavior
    //@   ensures \result.cents == subtotalCents;
    //@ spec_pure
    public Money subtotal() {
        return Money.ofCents(subtotalCents);
    }
}
