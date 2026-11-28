package br.ufrn.sigbarbershop.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Price history of one service or product, in insertion order (the order of
 * {@code id_historico}). Invariant: <b>at most one</b> entry is current. A price change appends a
 * new current entry starting today and closes the previous current entry on that same date; two
 * changes on the same day are allowed and produce entries with the same start date (finding N10,
 * kept for parity). No {@code java.time} call is made here: dates come from the entries (R7).
 *
 * <p>Entries are kept in a plain array (not a {@code List}) so the invariants stay simple for the
 * ESC. The size is bounded by {@link #MAX_ENTRIES} (far above any real history) so that growing
 * the array provably never overflows.
 */
// Unchecked casts from the PriceEntry[] storage back to E are safe: only E values are appended.
// Suppressed at class level so no Java annotation sits between the JML modifiers and the methods.
@SuppressWarnings("unchecked")
public final class PriceHistory<E extends PriceEntry> {

    /** Upper bound on the number of entries of one history. */
    public static final int MAX_ENTRIES = 1 << 20;

    private static final int INITIAL_CAPACITY = 4;

    private /*@ spec_public @*/ PriceEntry[] entries;
    private /*@ spec_public @*/ int size;

    //@ public invariant 0 <= size && size <= entries.length;
    //@ public invariant 0 < entries.length && entries.length <= MAX_ENTRIES;
    //@ public invariant \typeof(entries) == \type(PriceEntry[]);
    //@ public invariant (\forall int i; 0 <= i && i < size; entries[i] != null);
    // Written over the entry fields, not isCurrent(): method calls inside invariants are not
    // carried across state changes by the prover (R7, R16).
    //@ public invariant (\forall int i, j; 0 <= i && i < j && j < size;
    //@                      !(!entries[i].hasEnd && entries[i].active && !entries[j].hasEnd && entries[j].active));

    /** Empty history: an item without any price row ({@code current() == null}). */
    //@ public normal_behavior
    //@   ensures size == 0;
    //@ pure
    public PriceHistory() {
        this.entries = new PriceEntry[INITIAL_CAPACITY];
        this.size = 0;
    }

    /**
     * History loaded from storage, in {@code id_historico} order. Rejects null entries, more than
     * {@link #MAX_ENTRIES} entries and more than one current entry (data the original never
     * produces). Storage boundary: specified lightly, checked by tests and RAC.
     */
    // skipesc: array growth inside the loop cannot be framed by loop_writes (R17).
    //@ public behavior
    //@   requires loaded != null;
    //@   ensures \result.size == loaded.size();
    //@   signals_only IllegalArgumentException;
    //@ skipesc
    public static <E extends PriceEntry> PriceHistory<E> of(List<E> loaded) {
        int n = loaded.size();
        if (n < 0 || n > MAX_ENTRIES) {
            throw new IllegalArgumentException("too many price entries");
        }
        PriceHistory<E> history = new PriceHistory<>();
        boolean seenCurrent = false;
        //@ maintaining 0 <= i && i <= n && n == loaded.size();
        //@ maintaining history.size == i;
        //@ maintaining 0 < history.entries.length && history.entries.length <= MAX_ENTRIES;
        //@ maintaining history.size <= history.entries.length;
        //@ maintaining \elemtype(\typeof(history.entries)) == \type(PriceEntry);
        //@ maintaining !seenCurrent ==> (\forall int k; 0 <= k && k < i; !history.entries[k].isCurrent());
        //@ loop_writes history.entries, history.size, history.entries[*], seenCurrent;
        //@ decreases n - i;
        for (int i = 0; i < n; i++) {
            E entry = loaded.get(i);
            if (entry == null) {
                throw new IllegalArgumentException("null price entry");
            }
            if (entry.isCurrent()) {
                if (seenCurrent) {
                    throw new IllegalArgumentException("more than one current price entry");
                }
                seenCurrent = true;
            }
            history.append(entry);
        }
        return history;
    }

    //@ public normal_behavior
    //@   ensures \result == size;
    //@ pure
    public int size() {
        return size;
    }

    /**
     * The current entry as a {@link PriceEntry}, or {@code null}. Non-generic twin of
     * {@link #current()} used by the contracts (fields of {@code E} are not accessible, R5).
     */
    //@ public normal_behavior
    //@   ensures \result == null <==> (\forall int i; 0 <= i && i < size; entries[i].hasEnd || !entries[i].active);
    //@   ensures \result != null ==> !\result.hasEnd && \result.active;
    //@   ensures \result != null ==> (\exists int i; 0 <= i && i < size; entries[i] == \result);
    //@ spec_pure
    public /*@ nullable @*/ PriceEntry currentEntry() {
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining (\forall int k; 0 <= k && k < i; entries[k].hasEnd || !entries[k].active);
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            if (entries[i].isCurrent()) {
                return entries[i];
            }
        }
        return null;
    }

    /** The current entry, or {@code null} when the item has no current price. */
    //@ public normal_behavior
    //@   ensures \result == currentEntry();
    //@ spec_pure
    public /*@ nullable @*/ E current() {
        return (E) currentEntry();
    }

    /**
     * Price change: appends {@code next}, a new current entry starting today, and closes the
     * current entry, if any, on {@code next.startDate()} ({@code endDate = today},
     * {@code active = false}).
     */
    //@ public normal_behavior
    //@   requires next != null && next.isCurrent();
    //@   requires next != currentEntry();
    //@   requires currentEntry() == null || next.startDay() >= currentEntry().startDay;
    //@   requires size < MAX_ENTRIES;
    //@   assignable \everything;
    //@   ensures size == \old(size) + 1;
    //@   ensures entries[size - 1] == next;
    //@   ensures currentEntry() == next;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); entries[k] == \old(entries[k]));
    //@   ensures (\forall int k; 0 <= k && k < \old(size); entries[k].hasEnd || !entries[k].active);
    //@   ensures (\forall int k; 0 <= k && k < \old(size);
    //@                \old(!entries[k].hasEnd && entries[k].active) ==> entries[k].endDay == \old(next.startDay()));
    //@ also
    //@ public exceptional_behavior
    //@   requires next != null;
    //@   requires !next.isCurrent() || next == currentEntry()
    //@            || (currentEntry() != null && next.startDay() < currentEntry().startDay)
    //@            || size >= MAX_ENTRIES;
    //@   assignable \nothing;
    //@   signals_only IllegalArgumentException, IllegalStateException;
    public void changePrice(E next) {
        if (!next.isCurrent()) {
            throw new IllegalArgumentException("next must be a current entry");
        }
        /*@ nullable @*/ PriceEntry open = currentEntry();
        if (open == next) {
            throw new IllegalArgumentException("entry already in the history");
        }
        if (open != null && next.startDay() < open.startDay()) {
            throw new IllegalArgumentException("next starts before the current entry");
        }
        if (size >= MAX_ENTRIES) {
            throw new IllegalStateException("price history full");
        }
        if (open != null) {
            open.close(next.startDate(), next.startDay());
        }
        append(next);
    }

    /** Snapshot of the entries in insertion order (unmodifiable; later changes are not reflected). */
    // skipesc: convenience accessor; the ArrayList.add specs cannot be framed inside a pure
    // method (R13). Covered by unit tests.
    //@ public normal_behavior
    //@   ensures \result.size() == size;
    //@ spec_pure skipesc
    public List<E> entries() {
        List<E> copy = new ArrayList<>(size);
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining copy.size() == i;
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            copy.add((E) entries[i]);
        }
        return Collections.unmodifiableList(copy);
    }

    /** Appends {@code entry}; callers guarantee that the "at most one current" invariant still holds. */
    //@ private normal_behavior
    //@   requires entry != null;
    //@   requires 0 <= size && size < MAX_ENTRIES;
    //@   requires size <= entries.length && 0 < entries.length && entries.length <= MAX_ENTRIES;
    //@   requires \typeof(entries) == \type(PriceEntry[]);
    //@   assignable entries, size, entries[*];
    //@   ensures entries != null;
    //@   ensures 0 < entries.length && entries.length <= MAX_ENTRIES && size <= entries.length;
    //@   ensures \typeof(entries) == \type(PriceEntry[]);
    //@   ensures size == \old(size) + 1;
    //@   ensures entries[size - 1] == entry;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); entries[k] == \old(entries[k]));
    //@ helper
    private void append(PriceEntry entry) {
        if (size == entries.length) {
            // Doubling capped at MAX_ENTRIES: provably no overflow and no growth past the bound.
            int capacity = entries.length <= MAX_ENTRIES / 2 ? entries.length * 2 : MAX_ENTRIES;
            PriceEntry[] bigger = new PriceEntry[capacity];
            //@ maintaining 0 <= i && i <= size;
            //@ maintaining (\forall int k; 0 <= k && k < i; bigger[k] == entries[k]);
            //@ loop_writes bigger[*];
            //@ decreases size - i;
            for (int i = 0; i < size; i++) {
                bigger[i] = entries[i];
            }
            entries = bigger;
        }
        entries[size] = entry;
        size = size + 1;
    }
}
