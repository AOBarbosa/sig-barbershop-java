package br.ufrn.sigbarbershop.domain;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Schedule rules (fix P3, decision D4):
 *
 * <ul>
 *   <li>{@link #covers}: an appointment may start at {@code t} when some <b>active</b> availability
 *       of that weekday has {@code hora_inicio <= t < hora_fim} (otherwise 422 "Horario fora da
 *       disponibilidade do barbeiro"). Only the start is checked, as in the original; whether the
 *       end must also fit is D4 sub-decision 2, still open.</li>
 *   <li>{@link #overlapsAny}: availabilities of the same barber and day must not overlap,
 *       inactive ones included (409 "Barbeiro ja possui disponibilidade sobreposta neste dia").</li>
 *   <li>{@link #conflicts}: appointments of a barber conflict when their effective intervals
 *       overlap, ignoring {@code CANCELADO} (409 "Horario indisponivel para este barbeiro"); the
 *       original compared only the exact start.</li>
 *   <li>{@link #occupiedSlotStarts}: the starts for {@code GET /barbeiros/{id}/horarios-ocupados},
 *       now including the 30-minute grid starts covered by long appointments.</li>
 * </ul>
 *
 * <p>Every array is the data of <b>one</b> barber, already filtered by the caller; when an
 * existing record is being updated, the caller leaves it out of {@code others}.
 */
public final class AvailabilityPolicy {

    /** Booking grid of the frontend, in minutes (also the minimum appointment, D4). */
    public static final int SLOT_MINUTES = Appointment.MIN_DURATION_MINUTES;

    private AvailabilityPolicy() {
    }

    /** Some availability of {@code availabilities} covers {@code day} at {@code secondOfDay}. */
    //@ public normal_behavior
    //@   requires day != null;
    //@   ensures \result == (\exists int i; 0 <= i && i < availabilities.length;
    //@                          availabilities[i].coversAt(day, secondOfDay));
    //@ pure
    public static boolean coversAt(Availability[] availabilities, DayOfWeekPt day, int secondOfDay) {
        //@ maintaining 0 <= i && i <= availabilities.length;
        //@ maintaining (\forall int k; 0 <= k && k < i; !availabilities[k].coversAt(day, secondOfDay));
        //@ decreases availabilities.length - i;
        for (int i = 0; i < availabilities.length; i++) {
            if (availabilities[i].coversAt(day, secondOfDay)) {
                return true;
            }
        }
        return false;
    }

    /**
     * An appointment may start at {@code t}: {@code coversAt(availabilities, weekday of t, second of
     * day of t)}. Only the start is checked (D4 sub-decision 2).
     */
    // skipesc: java.time boundary (docs/jml-notes.md, R14); the verified predicate is coversAt. The
    // ensures stays in the Javadoc: the OpenJML does not accept java.time calls in contracts (R4).
    //@ public normal_behavior
    //@   requires t != null;
    //@ pure skipesc
    public static boolean covers(Availability[] availabilities, LocalDateTime t) {
        return coversAt(availabilities, DayOfWeekPt.from(t.getDayOfWeek()), t.toLocalTime().toSecondOfDay());
    }

    /**
     * Some active availability of {@code day} contains the whole range {@code [startSecond, endSecond)}
     * of that same day (decision D4, sub-decision 2: the end must fit too).
     */
    //@ public normal_behavior
    //@   requires day != null;
    //@   ensures \result == (\exists int i; 0 <= i && i < availabilities.length;
    //@                          availabilities[i].active && availabilities[i].day == day
    //@                          && availabilities[i].startSecond <= startSecond
    //@                          && startSecond < endSecond && endSecond <= availabilities[i].endSecond);
    //@ pure
    public static boolean coversRange(Availability[] availabilities, DayOfWeekPt day, int startSecond, int endSecond) {
        if (startSecond >= endSecond) {
            return false;
        }
        //@ maintaining 0 <= i && i <= availabilities.length;
        //@ maintaining (\forall int k; 0 <= k && k < i; !(availabilities[k].active && availabilities[k].day == day
        //@                && availabilities[k].startSecond <= startSecond && endSecond <= availabilities[k].endSecond));
        //@ decreases availabilities.length - i;
        for (int i = 0; i < availabilities.length; i++) {
            Availability a = availabilities[i];
            if (a.active() && a.day() == day && a.startSecond() <= startSecond && endSecond <= a.endSecond()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The whole {@code interval} fits in one active availability of its weekday; an interval that
     * crosses midnight never fits (availabilities end before 24:00).
     */
    // skipesc: java.time boundary (R14); the verified predicate is coversRange.
    //@ public normal_behavior
    //@   requires interval != null;
    //@ pure skipesc
    public static boolean coversWhole(Availability[] availabilities, DateTimeInterval interval) {
        LocalDateTime start = interval.start();
        LocalDateTime end = interval.end();
        if (!end.toLocalDate().equals(start.toLocalDate())) {
            return false;
        }
        return coversRange(availabilities, DayOfWeekPt.from(start.getDayOfWeek()),
                start.toLocalTime().toSecondOfDay(), end.toLocalTime().toSecondOfDay());
    }

    /** {@code candidate} overlaps one of {@code others} (same barber and day, inactive included). */
    //@ public normal_behavior
    //@   requires candidate != null;
    //@   ensures \result == (\exists int i; 0 <= i && i < others.length; others[i].overlaps(candidate));
    //@ pure
    public static boolean overlapsAny(Availability candidate, Availability[] others) {
        //@ maintaining 0 <= i && i <= others.length;
        //@ maintaining (\forall int k; 0 <= k && k < i; !others[k].overlaps(candidate));
        //@ decreases others.length - i;
        for (int i = 0; i < others.length; i++) {
            if (others[i].overlaps(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code candidate} overlaps the effective interval of a non-cancelled appointment of
     * {@code others} (fix P3).
     */
    // skipesc: effectiveInterval() builds a new interval through java.time on each call, so the
    // loop invariant cannot relate the call in the code to the one in the contract (R14); RAC + tests.
    //@ public normal_behavior
    //@   requires candidate != null;
    //@   ensures \result == (\exists int i; 0 <= i && i < others.length;
    //@                          others[i].status() != AppointmentStatus.CANCELADO
    //@                          && others[i].effectiveInterval().overlaps(candidate));
    //@ pure skipesc
    public static boolean conflicts(DateTimeInterval candidate, Appointment[] others) {
        for (int i = 0; i < others.length; i++) {
            if (others[i].status() != AppointmentStatus.CANCELADO
                    && others[i].effectiveInterval().overlaps(candidate)) {
                return true;
            }
        }
        return false;
    }

    /** {@link #conflicts(DateTimeInterval, Appointment[])} with the effective interval of {@code candidate}. */
    // skipesc: see conflicts(DateTimeInterval, Appointment[]).
    //@ public normal_behavior
    //@   requires candidate != null;
    //@ pure skipesc
    public static boolean conflicts(Appointment candidate, Appointment[] others) {
        return conflicts(candidate.effectiveInterval(), others);
    }

    /**
     * Starts to hide in the booking grid between {@code from} and {@code to} (both inclusive),
     * ascending and without repetitions. For each non-cancelled appointment: its own start (as in
     * the original) and every grid start {@code g} (minutes multiple of {@link #SLOT_MINUTES}) whose
     * slot {@code [g, g + SLOT_MINUTES)} overlaps the effective interval. A 60-minute appointment at
     * 10:00 gives 10:00 and 10:30.
     *
     * <p>Appointments that start before {@code from} still contribute the grid starts they cover,
     * so the caller must pass every appointment that overlaps the window.
     */
    // skipesc: java.time and collections (R13, R14); covered by tests.
    //@ public normal_behavior
    //@   requires from != null && to != null;
    //@   ensures \result != null;
    //@ spec_pure skipesc
    public static List<LocalDateTime> occupiedSlotStarts(Appointment[] appointments, LocalDateTime from,
            LocalDateTime to) {
        TreeSet<LocalDateTime> starts = new TreeSet<>();
        for (Appointment a : appointments) {
            if (a.status() == AppointmentStatus.CANCELADO) {
                continue;
            }
            DateTimeInterval interval = a.effectiveInterval();
            addIfInWindow(starts, interval.start(), from, to);
            for (LocalDateTime g = gridFloor(interval.start()); g.isBefore(interval.end());
                    g = g.plusMinutes(SLOT_MINUTES)) {
                addIfInWindow(starts, g, from, to);
            }
        }
        return new ArrayList<>(starts);
    }

    /** Greatest grid start {@code <= t}. */
    //@ skipesc
    private static LocalDateTime gridFloor(LocalDateTime t) {
        LocalDateTime hour = t.truncatedTo(ChronoUnit.HOURS);
        return hour.plusMinutes((long) (t.getMinute() / SLOT_MINUTES) * SLOT_MINUTES);
    }

    //@ skipesc
    private static void addIfInWindow(TreeSet<LocalDateTime> starts, LocalDateTime t, LocalDateTime from,
            LocalDateTime to) {
        if (!t.isBefore(from) && !t.isAfter(to)) {
            starts.add(t);
        }
    }
}
