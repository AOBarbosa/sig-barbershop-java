package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contract of {@link AppointmentRepository}; subclasses provide an empty repository. */
public abstract class AbstractAppointmentRepositoryContractTest {

    protected abstract AppointmentRepository newRepository();

    private AppointmentRepository repo;

    @BeforeEach
    void setUp() {
        repo = newRepository();
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 6, day, hour, 0);
    }

    private Appointment saved(int client, int barber, LocalDateTime start, int... services) {
        Appointment a = new Appointment(client, barber, start);
        for (int s : services) {
            a.addItem(s, Money.ofCents(3500), 30);
        }
        repo.save(a);
        return a;
    }

    @Test
    void saveAssignsIdsAndKeepsTheLines() {
        Appointment a = saved(1, 6, at(10, 9), 1, 2);
        Appointment b = saved(2, 6, at(10, 10));
        assertTrue(a.id() > 0);
        assertNotEquals(a.id(), b.id());
        Appointment loaded = repo.findById(a.id());
        assertEquals(2, loaded.itemCount());
        assertEquals(Money.ofCents(7000), loaded.total());
        assertEquals(AppointmentStatus.AGENDADO, loaded.status());
        assertNull(repo.findById(999));
    }

    @Test
    void changesPersistOnlyThroughUpdate() {
        Appointment a = saved(1, 6, at(10, 9), 1);
        Appointment loaded = repo.findById(a.id());
        loaded.changeStatus(AppointmentStatus.EM_EXECUCAO);
        assertEquals(AppointmentStatus.AGENDADO, repo.findById(a.id()).status());
        repo.update(loaded);
        assertEquals(AppointmentStatus.EM_EXECUCAO, repo.findById(a.id()).status());
    }

    @Test
    void listsAreNewestFirstAndFilteredByClient() {
        Appointment older = saved(1, 6, at(9, 9));
        Appointment newer = saved(2, 6, at(11, 9));
        Appointment sameTime = saved(1, 7, at(11, 9));
        assertEquals(List.of(sameTime.id(), newer.id(), older.id()),
                repo.findAll().stream().map(Appointment::id).toList(), "start desc, then id desc");
        assertEquals(List.of(sameTime.id(), older.id()),
                repo.findByClient(1).stream().map(Appointment::id).toList());
    }

    @Test
    void activeByBarberBetweenExcludesCancelledAndIncludesBounds() {
        Appointment nine = saved(1, 6, at(10, 9));
        Appointment eleven = saved(1, 6, at(10, 11));
        saved(1, 7, at(10, 10));
        Appointment cancelled = saved(1, 6, at(10, 10));
        cancelled.changeStatus(AppointmentStatus.CANCELADO);
        repo.update(cancelled);
        saved(1, 6, at(11, 9));

        assertEquals(List.of(nine.id(), eleven.id()),
                repo.findActiveByBarberBetween(6, at(10, 9), at(10, 11)).stream().map(Appointment::id).toList());
    }

    @Test
    void linkChecksAndDelete() {
        Appointment a = saved(1, 6, at(10, 9), 3);
        assertTrue(repo.existsByClient(1));
        assertTrue(repo.existsByBarber(6));
        assertTrue(repo.existsByService(3));
        assertFalse(repo.existsByClient(2));
        assertFalse(repo.existsByService(4));
        repo.delete(a.id());
        assertFalse(repo.exists(a.id()));
        assertFalse(repo.existsByClient(1));
    }
}
