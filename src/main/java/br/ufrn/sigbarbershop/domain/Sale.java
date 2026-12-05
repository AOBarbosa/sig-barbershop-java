package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Counter sale ({@code VENDA}) with its product lines.
 *
 * <ul>
 *   <li>Created {@code ABERTA}; status changes follow {@link SaleStatus#canTransitionTo} (fix P2,
 *       invalid transition: 409).</li>
 *   <li>Items can be added or removed only while {@code ABERTA} (decision D5/N6: 409 otherwise),
 *       at most once per product (409).</li>
 *   <li>Total = {@code max(0, Σ quantity × unitPrice − discount)} (decision D5/N5; the original
 *       ignored the discount).</li>
 * </ul>
 *
 * <p>The ESC cannot use {@code \sum}, so {@link #grossCents()} is a loop whose contract proves the
 * bounds (no overflow); the value itself is covered by unit tests. Items live in a plain array.
 */
public final class Sale {

    /** Upper bound on the number of lines of one sale. */
    public static final int MAX_ITEMS = 1_000;

    private static final int INITIAL_CAPACITY = 4;

    /** Database id; {@code 0} while the object has not been saved. Set once by the repository. */
    private /*@ spec_public @*/ int id;

    private final /*@ spec_public @*/ int clientId;
    private final /*@ spec_public @*/ int cashierId;
    private final /*@ spec_public @*/ LocalDateTime dateTime;
    private final /*@ spec_public @*/ PaymentMethod paymentMethod;
    private final /*@ spec_public @*/ long discountCents;
    private /*@ spec_public @*/ SaleStatus status;
    private /*@ spec_public @*/ SaleItem[] items;
    private /*@ spec_public @*/ int size;

    //@ public invariant id >= 0;
    //@ public constraint \old(id) != 0 ==> id == \old(id);
    //@ public invariant clientId > 0 && cashierId > 0;
    //@ public invariant 0 <= discountCents && discountCents <= Money.MAX_CENTS;
    //@ public invariant 0 <= size && size <= items.length && items.length <= MAX_ITEMS;
    //@ public invariant 0 < items.length;
    //@ public invariant \typeof(items) == \type(SaleItem[]);
    //@ public invariant (\forall int i; 0 <= i && i < size; items[i] != null);
    //@ public invariant (\forall int i, j; 0 <= i && i < j && j < size;
    //@                      items[i].productId != items[j].productId);

    /** New sale: {@code status = ABERTA}, no items ({@code valor_total = 0}). */
    //@ public normal_behavior
    //@   requires dateTime != null && paymentMethod != null && discount != null;
    //@   requires clientId > 0 && cashierId > 0;
    //@   ensures this.clientId == clientId && this.cashierId == cashierId;
    //@   ensures this.dateTime == dateTime && this.paymentMethod == paymentMethod;
    //@   ensures this.discountCents == discount.cents;
    //@   ensures status == SaleStatus.ABERTA && size == 0;
    //@ also
    //@ public exceptional_behavior
    //@   requires dateTime != null && paymentMethod != null && discount != null;
    //@   requires clientId <= 0 || cashierId <= 0;
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Sale(int clientId, int cashierId, LocalDateTime dateTime, PaymentMethod paymentMethod, Money discount) {
        if (clientId <= 0 || cashierId <= 0) {
            throw new IllegalArgumentException("ids must be > 0");
        }
        this.clientId = clientId;
        this.cashierId = cashierId;
        this.dateTime = dateTime;
        this.paymentMethod = paymentMethod;
        this.discountCents = discount.cents();
        this.status = SaleStatus.ABERTA;
        this.items = new SaleItem[INITIAL_CAPACITY];
        this.size = 0;
    }

    //@ public normal_behavior
    //@   ensures \result == clientId;
    //@ pure
    public int clientId() {
        return clientId;
    }

    //@ public normal_behavior
    //@   ensures \result == cashierId;
    //@ pure
    public int cashierId() {
        return cashierId;
    }

    //@ public normal_behavior
    //@   ensures \result == dateTime;
    //@ spec_pure
    public LocalDateTime dateTime() {
        return dateTime;
    }

    //@ public normal_behavior
    //@   ensures \result == paymentMethod;
    //@ spec_pure
    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    //@ public normal_behavior
    //@   ensures \result.cents == discountCents;
    //@ spec_pure
    public Money discount() {
        return Money.ofCents(discountCents);
    }

    //@ public normal_behavior
    //@   ensures \result == status;
    //@ spec_pure
    public SaleStatus status() {
        return status;
    }

    //@ public normal_behavior
    //@   ensures \result == size;
    //@ pure
    public int itemCount() {
        return size;
    }

    /** True when {@code productId} is already a line of this sale. */
    //@ public normal_behavior
    //@   ensures \result == (\exists int i; 0 <= i && i < size; items[i].productId == productId);
    //@ pure
    public boolean hasProduct(int productId) {
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining (\forall int k; 0 <= k && k < i; items[k].productId != productId);
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            if (items[i].productId() == productId) {
                return true;
            }
        }
        return false;
    }

    /** {@code Σ quantity × unitPrice} in cents, before the discount. */
    //@ public normal_behavior
    //@   ensures 0 <= \result && \result <= (long) size * Money.MAX_CENTS;
    //@ pure
    public long grossCents() {
        long sum = 0;
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining 0 <= sum && sum <= (long) i * Money.MAX_CENTS;
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            sum = sum + items[i].subtotalCents();
        }
        return sum;
    }

    /** {@code valor_total = max(0, gross − discount)} (decision D5/N5). */
    //@ public normal_behavior
    //@   requires (grossCents() > discountCents ? grossCents() - discountCents : 0) <= Money.MAX_CENTS;
    //@   ensures \result.cents == (grossCents() > discountCents ? grossCents() - discountCents : 0);
    //@ also
    //@ public exceptional_behavior
    //@   requires (grossCents() > discountCents ? grossCents() - discountCents : 0) > Money.MAX_CENTS;
    //@   signals_only ArithmeticException;
    //@ spec_pure
    public Money total() {
        long gross = grossCents();
        long net = gross > discountCents ? gross - discountCents : 0;
        if (net > Money.MAX_CENTS) {
            throw new ArithmeticException("money overflow");
        }
        return Money.ofCents(net);
    }

    /**
     * Adds a product line with the unit price copied from the current price history. Only while
     * {@code ABERTA} (409 "Venda nao esta aberta"), once per product (409 "Produto ja vinculado a
     * venda"); the gross amount must stay within {@code DECIMAL(10,2)}.
     */
    // The overflow of the gross amount depends on Σ subtotals, which the ESC cannot express
    // (no \sum), so this case admits both outcomes: the line is added, or ArithmeticException
    // with the sale unchanged (docs/jml-notes.md, R21).
    //@ public behavior
    //@   requires unitPrice != null;
    //@   requires status == SaleStatus.ABERTA;
    //@   requires !hasProduct(productId);
    //@   requires productId > 0 && 0 < quantity && quantity <= SaleItem.MAX_QUANTITY;
    //@   requires unitPrice.cents * quantity <= Money.MAX_CENTS;
    //@   requires size < MAX_ITEMS;
    //@   assignable items, size, items[*];
    //@   ensures size == \old(size) + 1;
    //@   ensures items[size - 1].productId == productId && items[size - 1].quantity == quantity;
    //@   ensures items[size - 1].unitCents == unitPrice.cents;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); items[k] == \old(items[k]));
    //@   signals_only ArithmeticException;
    //@   signals (ArithmeticException e) size == \old(size);
    //@ also
    //@ public exceptional_behavior
    //@   requires unitPrice != null;
    //@   requires status != SaleStatus.ABERTA || hasProduct(productId);
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    public void addItem(int productId, int quantity, Money unitPrice) {
        if (!status.isOpen()) {
            throw new ConflictException(DomainMessages.SALE_NOT_OPEN);
        }
        if (hasProduct(productId)) {
            throw new ConflictException(DomainMessages.PRODUCT_ALREADY_LINKED);
        }
        long gross = grossCents();
        SaleItem item = new SaleItem(productId, quantity, unitPrice);
        if (gross + item.subtotalCents() > Money.MAX_CENTS) {
            throw new ArithmeticException("money overflow");
        }
        if (size >= MAX_ITEMS) {
            throw new IllegalStateException("too many items");
        }
        append(item);
    }

    /**
     * Removes the line of {@code productId}. Only while {@code ABERTA} (409); 404 "Produto nao
     * vinculado a venda" when absent. The order of the remaining lines is not significant (the
     * listing is sorted by product id).
     */
    //@ public normal_behavior
    //@   requires status == SaleStatus.ABERTA;
    //@   requires hasProduct(productId);
    //@   assignable items[*], size;
    //@   ensures size == \old(size) - 1;
    //@   ensures !hasProduct(productId);
    //@ also
    //@ public exceptional_behavior
    //@   requires status != SaleStatus.ABERTA;
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    //@ also
    //@ public exceptional_behavior
    //@   requires status == SaleStatus.ABERTA && !hasProduct(productId);
    //@   assignable \nothing;
    //@   signals_only NotFoundException;
    public void removeItem(int productId) {
        if (!status.isOpen()) {
            throw new ConflictException(DomainMessages.SALE_NOT_OPEN);
        }
        int index = indexOf(productId);
        if (index < 0) {
            throw new NotFoundException(DomainMessages.PRODUCT_NOT_LINKED);
        }
        int last = size - 1;
        // Positions >= size are not part of the sale; the stale reference is harmless.
        items[index] = items[last];
        size = last;
    }

    /** Status change through the state machine (fix P2); invalid or same-state: 409. */
    //@ public normal_behavior
    //@   requires next != null;
    //@   requires status.canTransitionTo(next);
    //@   assignable status;
    //@   ensures status == next;
    //@ also
    //@ public exceptional_behavior
    //@   requires next != null;
    //@   requires !status.canTransitionTo(next);
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    public void changeStatus(SaleStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new ConflictException(DomainMessages.INVALID_STATUS_TRANSITION);
        }
        status = next;
    }

    /**
     * Rebuilds a stored sale (repositories: loading from storage or copying). Unlike the
     * constructor, it accepts any status and the stored lines, and sets the id. Rejects data the
     * aggregate never produces (duplicate product, too many lines, gross above the limit).
     */
    // skipesc: storage boundary, like PriceHistory.of (docs/jml-notes.md, R17); covered by tests.
    //@ public behavior
    //@   requires dateTime != null && paymentMethod != null && discount != null;
    //@   requires status != null && items != null;
    //@   ensures \result.id == id && \result.status == status && \result.size == items.size();
    //@   signals_only IllegalArgumentException, IllegalStateException;
    //@ skipesc
    public static Sale restore(int id, int clientId, int cashierId, LocalDateTime dateTime,
                               PaymentMethod paymentMethod, Money discount, SaleStatus status,
                               List<SaleItem> items) {
        Sale sale = new Sale(clientId, cashierId, dateTime, paymentMethod, discount);
        long gross = 0;
        for (SaleItem item : items) {
            if (item == null || sale.hasProduct(item.productId()) || sale.size >= MAX_ITEMS) {
                throw new IllegalArgumentException("inconsistent sale lines");
            }
            gross = gross + item.subtotalCents();
            if (gross > Money.MAX_CENTS) {
                throw new IllegalArgumentException("inconsistent sale lines");
            }
            sale.append(item);
        }
        sale.status = status;
        sale.assignId(id);
        return sale;
    }

    /** Snapshot of the lines (unmodifiable). */
    // skipesc: ArrayList.add cannot be framed inside a pure method (docs/jml-notes.md, R13).
    //@ public normal_behavior
    //@   ensures \result.size() == size;
    //@ spec_pure skipesc
    public List<SaleItem> items() {
        List<SaleItem> copy = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            copy.add(items[i]);
        }
        return Collections.unmodifiableList(copy);
    }

    //@ private normal_behavior
    //@   ensures -1 <= \result && \result < size;
    //@   ensures \result >= 0 ==> items[\result].productId == productId;
    //@   ensures \result < 0 ==> (\forall int k; 0 <= k && k < size; items[k].productId != productId);
    //@ pure
    private int indexOf(int productId) {
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining (\forall int k; 0 <= k && k < i; items[k].productId != productId);
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            if (items[i].productId() == productId) {
                return i;
            }
        }
        return -1;
    }

    /** Appends {@code item}; callers guarantee the no-duplicate invariant still holds. */
    //@ private normal_behavior
    //@   requires item != null;
    //@   requires 0 <= size && size < MAX_ITEMS;
    //@   requires size <= items.length && 0 < items.length && items.length <= MAX_ITEMS;
    //@   requires \typeof(items) == \type(SaleItem[]);
    //@   assignable items, size, items[*];
    //@   ensures items != null;
    //@   ensures 0 < items.length && items.length <= MAX_ITEMS && size <= items.length;
    //@   ensures \typeof(items) == \type(SaleItem[]);
    //@   ensures size == \old(size) + 1;
    //@   ensures items[size - 1] == item;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); items[k] == \old(items[k]));
    //@ helper
    private void append(SaleItem item) {
        if (size == items.length) {
            int capacity = items.length <= MAX_ITEMS / 2 ? items.length * 2 : MAX_ITEMS;
            SaleItem[] bigger = new SaleItem[capacity];
            //@ maintaining 0 <= i && i <= size;
            //@ maintaining (\forall int k; 0 <= k && k < i; bigger[k] == items[k]);
            //@ loop_writes bigger[*];
            //@ decreases size - i;
            for (int i = 0; i < size; i++) {
                bigger[i] = items[i];
            }
            items = bigger;
        }
        items[size] = item;
        size = size + 1;
    }

    /** Database id ({@code 0} while not saved). */
    //@ public normal_behavior
    //@   ensures \result == id;
    //@ pure helper
    public int id() {
        return id;
    }

    /**
     * Sets the id generated by the repository (first save) or read from storage (load). Only once:
     * an id never changes.
     */
    //@ public normal_behavior
    //@   requires this.id == 0 && id > 0;
    //@   assignable this.id;
    //@   ensures this.id == id;
    //@ also
    //@ public exceptional_behavior
    //@   requires this.id != 0 || id <= 0;
    //@   assignable \nothing;
    //@   signals_only IllegalStateException;
    public void assignId(int id) {
        if (this.id != 0 || id <= 0) {
            throw new IllegalStateException("id already assigned or not positive");
        }
        this.id = id;
    }
}
