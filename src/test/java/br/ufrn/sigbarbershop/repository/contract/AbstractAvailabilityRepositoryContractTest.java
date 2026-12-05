package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contract of {@link AvailabilityRepository}; subclasses provide an empty repository. */
public abstract class AbstractAvailabilityRepositoryContractTest {

    protected abstract AvailabilityRepository newRepository();

    private AvailabilityRepository repo;

    @BeforeEach
    void setUp() {
        repo = newRepository();
    }

    private Availability saved(int barberId, DayOfWeekPt day, int startHour, int endHour, boolean active) {
        Availability a = new Availability(barberId, day, startHour * 3600, endHour * 3600, active);
        repo.save(a);
        return a;
    }

    @Test
    void saveAssignsUniqueIds() {
        Availability a = saved(6, DayOfWeekPt.SEGUNDA, 8, 12, true);
        Availability b = saved(6, DayOfWeekPt.SEGUNDA, 13, 18, true);
        assertTrue(a.id() > 0);
        assertNotEquals(a.id(), b.id());
        assertEquals(13 * 3600, repo.findById(b.id()).startSecond());
        assertNull(repo.findById(999));
    }

    @Test
    void findByBarberIsOrderedByDayThenStartAndIncludesInactive() {
        saved(6, DayOfWeekPt.QUARTA, 8, 12, true);
        saved(6, DayOfWeekPt.SEGUNDA, 13, 18, false);
        saved(7, DayOfWeekPt.SEGUNDA, 8, 12, true);
        saved(6, DayOfWeekPt.SEGUNDA, 8, 12, true);
        saved(6, DayOfWeekPt.DOMINGO, 9, 11, true);
        List<String> order = repo.findByBarber(6).stream()
                .map(a -> a.day() + "@" + a.startSecond() / 3600).toList();
        assertEquals(List.of("SEGUNDA@8", "SEGUNDA@13", "QUARTA@8", "DOMINGO@9"), order);
        assertTrue(repo.findByBarber(9).isEmpty());
    }

    @Test
    void updateAndDelete() {
        Availability a = saved(6, DayOfWeekPt.SEGUNDA, 8, 12, true);
        Availability changed = new Availability(6, DayOfWeekPt.TERCA, 9 * 3600, 10 * 3600, false);
        changed.assignId(a.id());
        repo.update(changed);
        assertEquals(DayOfWeekPt.TERCA, repo.findById(a.id()).day());
        assertFalse(repo.findById(a.id()).active());
        repo.delete(a.id());
        assertFalse(repo.exists(a.id()));
    }
}
