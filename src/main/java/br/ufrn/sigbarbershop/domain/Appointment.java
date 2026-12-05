package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Appointment ({@code ATENDIMENTO}) with its service lines.
 *
 * <ul>
 *   <li>Created {@code AGENDADO}; status changes follow {@link AppointmentStatus#canTransitionTo}
 *       (fix P2, invalid transition: 409).</li>
 *   <li>Services can be added or removed only while open, i.e. {@code AGENDADO} or
 *       {@code EM_EXECUCAO} (fix P7a: 409 otherwise), at most once per service (409).</li>
 *   <li>Total = {@code Σ preco_cobrado}; the price of each line is copied when it is added.</li>
 *   <li>Effective interval = {@code [start, start + max(Σ durations, MIN_DURATION_MINUTES))}
 *       (fix P3; the 30 min minimum is the frontend grid, decision D4 sub-decision 1).</li>
 * </ul>
 *
 * <p>The ESC cannot use {@code \sum}, so the sums are loops whose contracts prove the bounds (no
 * overflow); the values themselves are covered by unit tests. Items live in a plain array.
 */
public final class Appointment {

    /** Upper bound on the number of service lines of one appointment. */
    public static final int MAX_ITEMS = 100;

    /** Minimum effective duration, in minutes (decision D4, P3). */
    public static final int MIN_DURATION_MINUTES = 30;

    private static final int INITIAL_CAPACITY = 4;

    /** Database id; {@code 0} while the object has not been saved. Set once by the repository. */
    private /*@ spec_public @*/ int id;

    private final /*@ spec_public @*/ int clientId;
    private final /*@ spec_public @*/ int barberId;
    private final /*@ spec_public @*/ LocalDateTime start;
    private /*@ spec_public @*/ AppointmentStatus status;
    /** {@code data_hora_fim} as informed by the client (optional, informative; conflicts use {@link #effectiveInterval}). */
    private /*@ spec_public nullable @*/ LocalDateTime end;
    /** {@code observacoes}. */
    private /*@ spec_public nullable @*/ String notes;
    private /*@ spec_public @*/ AppointmentItem[] items;
    private /*@ spec_public @*/ int size;

    //@ public invariant id >= 0;
    //@ public constraint \old(id) != 0 ==> id == \old(id);
    //@ public invariant clientId > 0 && barberId > 0;
    //@ public invariant 0 <= size && size <= items.length && items.length <= MAX_ITEMS;
    //@ public invariant 0 < items.length;
    //@ public invariant \typeof(items) == \type(AppointmentItem[]);
    //@ public invariant (\forall int i; 0 <= i && i < size; items[i] != null);
    //@ public invariant (\forall int i, j; 0 <= i && i < j && j < size;
    //@                      items[i].serviceId != items[j].serviceId);

    /** New appointment: {@code status = AGENDADO}, no services ({@code valor_total = 0}). */
    //@ public normal_behavior
    //@   requires start != null && clientId > 0 && barberId > 0;
    //@   ensures this.clientId == clientId && this.barberId == barberId && this.start == start;
    //@   ensures status == AppointmentStatus.AGENDADO && size == 0;
    //@   ensures end == null && notes == null;
    //@ also
    //@ public exceptional_behavior
    //@   requires start != null && (clientId <= 0 || barberId <= 0);
    //@   signals_only IllegalArgumentException;
    //@ pure
    public Appointment(int clientId, int barberId, LocalDateTime start) {
        if (clientId <= 0 || barberId <= 0) {
            throw new IllegalArgumentException("ids must be > 0");
        }
        this.clientId = clientId;
        this.barberId = barberId;
        this.start = start;
        this.status = AppointmentStatus.AGENDADO;
        this.end = null;
        this.notes = null;
        this.items = new AppointmentItem[INITIAL_CAPACITY];
        this.size = 0;
    }

    //@ public normal_behavior
    //@   ensures \result == clientId;
    //@ pure
    public int clientId() {
        return clientId;
    }

    //@ public normal_behavior
    //@   ensures \result == barberId;
    //@ pure
    public int barberId() {
        return barberId;
    }

    //@ public normal_behavior
    //@   ensures \result == start;
    //@ spec_pure
    public LocalDateTime start() {
        return start;
    }

    //@ public normal_behavior
    //@   ensures \result == status;
    //@ spec_pure
    public AppointmentStatus status() {
        return status;
    }

    /** {@code data_hora_fim} as informed, or {@code null}. */
    //@ public normal_behavior
    //@   ensures \result == end;
    //@ spec_pure
    public /*@ nullable @*/ LocalDateTime end() {
        return end;
    }

    /** {@code observacoes}, or {@code null}. */
    //@ public normal_behavior
    //@   ensures \result == notes;
    //@ spec_pure
    public /*@ nullable @*/ String notes() {
        return notes;
    }

    //@ public normal_behavior
    //@   assignable this.end;
    //@   ensures this.end == end;
    public void setEnd(/*@ nullable @*/ LocalDateTime end) {
        this.end = end;
    }

    //@ public normal_behavior
    //@   assignable this.notes;
    //@   ensures this.notes == notes;
    public void setNotes(/*@ nullable @*/ String notes) {
        this.notes = notes;
    }

    //@ public normal_behavior
    //@   ensures \result == size;
    //@ pure
    public int itemCount() {
        return size;
    }

    /** True when {@code serviceId} is already a line of this appointment. */
    //@ public normal_behavior
    //@   ensures \result == (\exists int i; 0 <= i && i < size; items[i].serviceId == serviceId);
    //@ pure
    public boolean hasService(int serviceId) {
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining (\forall int k; 0 <= k && k < i; items[k].serviceId != serviceId);
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            if (items[i].serviceId() == serviceId) {
                return true;
            }
        }
        return false;
    }

    /** {@code Σ preco_cobrado} in cents. */
    //@ public normal_behavior
    //@   ensures 0 <= \result && \result <= (long) size * Money.MAX_CENTS;
    //@ pure
    public long totalCents() {
        long sum = 0;
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining 0 <= sum && sum <= (long) i * Money.MAX_CENTS;
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            sum = sum + items[i].chargedCents();
        }
        return sum;
    }

    /** {@code valor_total = Σ preco_cobrado}. */
    //@ public normal_behavior
    //@   requires totalCents() <= Money.MAX_CENTS;
    //@   ensures \result.cents == totalCents();
    //@ also
    //@ public exceptional_behavior
    //@   requires totalCents() > Money.MAX_CENTS;
    //@   signals_only ArithmeticException;
    //@ spec_pure
    public Money total() {
        long sum = totalCents();
        if (sum > Money.MAX_CENTS) {
            throw new ArithmeticException("money overflow");
        }
        return Money.ofCents(sum);
    }

    /** {@code Σ} of the service durations, in minutes. */
    //@ public normal_behavior
    //@   ensures 0 <= \result && \result <= size * AppointmentItem.MAX_DURATION_MINUTES;
    //@ pure
    public int totalDurationMinutes() {
        int sum = 0;
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining 0 <= sum && sum <= i * AppointmentItem.MAX_DURATION_MINUTES;
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            sum = sum + items[i].durationMinutes();
        }
        return sum;
    }

    /** {@code max(Σ durations, MIN_DURATION_MINUTES)}: the duration used for conflicts (fix P3). */
    //@ public normal_behavior
    //@   ensures \result >= MIN_DURATION_MINUTES;
    //@   ensures \result >= totalDurationMinutes();
    //@   ensures \result == totalDurationMinutes() || \result == MIN_DURATION_MINUTES;
    //@   ensures \result <= MAX_ITEMS * AppointmentItem.MAX_DURATION_MINUTES;
    //@ pure
    public int effectiveMinutes() {
        int total = totalDurationMinutes();
        return total > MIN_DURATION_MINUTES ? total : MIN_DURATION_MINUTES;
    }

    /** Interval {@code [start, start + effectiveMinutes())} used for conflict detection (fix P3). */
    // skipesc: builds the interval through java.time, which the ESC cannot follow (docs/jml-notes.md,
    // R14); the minutes are proved in effectiveMinutes() and the interval is covered by tests.
    //@ public normal_behavior
    //@   ensures \result.start == start;
    //@ spec_pure skipesc
    public DateTimeInterval effectiveInterval() {
        return DateTimeInterval.ofMinutes(start, effectiveMinutes());
    }

    /**
     * Adds a service line with the price copied from the current price history. Only while open
     * (409 "Atendimento nao esta aberto", fix P7a), once per service (409 "Servico ja vinculado ao
     * atendimento"); the total must stay within {@code DECIMAL(10,2)}.
     */
    // The overflow of the total depends on Σ prices, which the ESC cannot express (no \sum), so
    // this case admits both outcomes: the line is added, or ArithmeticException with the
    // appointment unchanged (docs/jml-notes.md, R21).
    //@ public behavior
    //@   requires price != null;
    //@   requires status.isOpen();
    //@   requires !hasService(serviceId);
    //@   requires serviceId > 0 && 0 < durationMinutes && durationMinutes <= AppointmentItem.MAX_DURATION_MINUTES;
    //@   requires size < MAX_ITEMS;
    //@   assignable items, size, items[*];
    //@   ensures size == \old(size) + 1;
    //@   ensures items[size - 1].serviceId == serviceId && items[size - 1].chargedCents == price.cents;
    //@   ensures items[size - 1].durationMinutes == durationMinutes;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); items[k] == \old(items[k]));
    //@   signals_only ArithmeticException;
    //@   signals (ArithmeticException e) size == \old(size);
    //@ also
    //@ public exceptional_behavior
    //@   requires price != null;
    //@   requires !status.isOpen() || hasService(serviceId);
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    public void addItem(int serviceId, Money price, int durationMinutes) {
        if (!status.isOpen()) {
            throw new ConflictException(DomainMessages.APPOINTMENT_NOT_OPEN);
        }
        if (hasService(serviceId)) {
            throw new ConflictException(DomainMessages.SERVICE_ALREADY_LINKED);
        }
        long sum = totalCents();
        AppointmentItem item = new AppointmentItem(serviceId, price, durationMinutes);
        if (sum + item.chargedCents() > Money.MAX_CENTS) {
            throw new ArithmeticException("money overflow");
        }
        if (size >= MAX_ITEMS) {
            throw new IllegalStateException("too many items");
        }
        append(item);
    }

    /**
     * Removes the line of {@code serviceId}. Only while open (409, fix P7a); 404 "Servico nao
     * vinculado ao atendimento" when absent. The order of the remaining lines is not significant.
     */
    //@ public normal_behavior
    //@   requires status.isOpen();
    //@   requires hasService(serviceId);
    //@   assignable items[*], size;
    //@   ensures size == \old(size) - 1;
    //@   ensures !hasService(serviceId);
    //@ also
    //@ public exceptional_behavior
    //@   requires !status.isOpen();
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    //@ also
    //@ public exceptional_behavior
    //@   requires status.isOpen() && !hasService(serviceId);
    //@   assignable \nothing;
    //@   signals_only NotFoundException;
    public void removeItem(int serviceId) {
        if (!status.isOpen()) {
            throw new ConflictException(DomainMessages.APPOINTMENT_NOT_OPEN);
        }
        int index = indexOf(serviceId);
        if (index < 0) {
            throw new NotFoundException(DomainMessages.SERVICE_NOT_LINKED);
        }
        int last = size - 1;
        // Positions >= size are not part of the appointment; the stale reference is harmless.
        items[index] = items[last];
        size = last;
    }

    /**
     * Status change through the state machine (fix P2); invalid or same-state: 409. Returns whether
     * the transition earns loyalty points (decision D1: only {@code → CONCLUIDO}).
     */
    //@ public normal_behavior
    //@   requires next != null;
    //@   requires status.canTransitionTo(next);
    //@   assignable status;
    //@   ensures status == next;
    //@   ensures \result == (next == AppointmentStatus.CONCLUIDO);
    //@ also
    //@ public exceptional_behavior
    //@   requires next != null;
    //@   requires !status.canTransitionTo(next);
    //@   assignable \nothing;
    //@   signals_only ConflictException;
    public boolean changeStatus(AppointmentStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new ConflictException(DomainMessages.INVALID_STATUS_TRANSITION);
        }
        status = next;
        return next == AppointmentStatus.CONCLUIDO;
    }

    /** Snapshot of the lines (unmodifiable). */
    // skipesc: ArrayList.add cannot be framed inside a pure method (docs/jml-notes.md, R13).
    //@ public normal_behavior
    //@   ensures \result.size() == size;
    //@ spec_pure skipesc
    public List<AppointmentItem> items() {
        List<AppointmentItem> copy = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            copy.add(items[i]);
        }
        return Collections.unmodifiableList(copy);
    }

    //@ private normal_behavior
    //@   ensures -1 <= \result && \result < size;
    //@   ensures \result >= 0 ==> items[\result].serviceId == serviceId;
    //@   ensures \result < 0 ==> (\forall int k; 0 <= k && k < size; items[k].serviceId != serviceId);
    //@ pure
    private int indexOf(int serviceId) {
        //@ maintaining 0 <= i && i <= size;
        //@ maintaining (\forall int k; 0 <= k && k < i; items[k].serviceId != serviceId);
        //@ decreases size - i;
        for (int i = 0; i < size; i++) {
            if (items[i].serviceId() == serviceId) {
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
    //@   requires \typeof(items) == \type(AppointmentItem[]);
    //@   assignable items, size, items[*];
    //@   ensures items != null;
    //@   ensures 0 < items.length && items.length <= MAX_ITEMS && size <= items.length;
    //@   ensures \typeof(items) == \type(AppointmentItem[]);
    //@   ensures size == \old(size) + 1;
    //@   ensures items[size - 1] == item;
    //@   ensures (\forall int k; 0 <= k && k < \old(size); items[k] == \old(items[k]));
    //@ helper
    private void append(AppointmentItem item) {
        if (size == items.length) {
            int capacity = items.length <= MAX_ITEMS / 2 ? items.length * 2 : MAX_ITEMS;
            AppointmentItem[] bigger = new AppointmentItem[capacity];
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

    /**
     * Rebuilds a stored appointment (repositories: loading from storage or copying). Unlike the
     * constructor, it accepts any status and the stored lines, and sets the id. Rejects data the
     * aggregate never produces (duplicate service, too many lines).
     */
    // skipesc: storage boundary, like PriceHistory.of (docs/jml-notes.md, R17); covered by tests.
    //@ public behavior
    //@   requires start != null && status != null && items != null;
    //@   ensures \result.id == id && \result.status == status && \result.size == items.size();
    //@   signals_only IllegalArgumentException, IllegalStateException;
    //@ skipesc
    public static Appointment restore(int id, int clientId, int barberId, LocalDateTime start,
                                      AppointmentStatus status, List<AppointmentItem> items) {
        return restore(id, clientId, barberId, start, status, items, null, null);
    }

    /** {@link #restore(int, int, int, LocalDateTime, AppointmentStatus, List)} with end and notes. */
    // skipesc: storage boundary (R17); covered by tests.
    //@ public behavior
    //@   requires start != null && status != null && items != null;
    //@   ensures \result.id == id && \result.status == status && \result.size == items.size();
    //@   ensures \result.end == end && \result.notes == notes;
    //@   signals_only IllegalArgumentException, IllegalStateException;
    //@ skipesc
    public static Appointment restore(int id, int clientId, int barberId, LocalDateTime start,
                                      AppointmentStatus status, List<AppointmentItem> items,
                                      /*@ nullable @*/ LocalDateTime end, /*@ nullable @*/ String notes) {
        Appointment appointment = new Appointment(clientId, barberId, start);
        appointment.end = end;
        appointment.notes = notes;
        for (AppointmentItem item : items) {
            if (item == null || appointment.hasService(item.serviceId()) || appointment.size >= MAX_ITEMS) {
                throw new IllegalArgumentException("inconsistent appointment lines");
            }
            appointment.append(item);
        }
        appointment.status = status;
        appointment.assignId(id);
        return appointment;
    }
}
