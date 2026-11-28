package br.ufrn.sigbarbershop.repository.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.ConflictException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InMemoryTransactionRunnerTest {

    /** Minimal repository: id -> name, with an AUTO_INCREMENT-like counter that also rolls back. */
    private static final class FakeRepository implements Snapshotable<FakeRepository.State> {

        private static final class State {
            final Map<Integer, String> rows;
            final int nextId;

            State(Map<Integer, String> rows, int nextId) {
                this.rows = rows;
                this.nextId = nextId;
            }
        }

        private Map<Integer, String> rows = new LinkedHashMap<>();
        private int nextId = 1;
        int snapshots;

        int save(String name) {
            int id = nextId++;
            rows.put(id, name);
            return id;
        }

        List<String> names() {
            return new ArrayList<>(rows.values());
        }

        @Override
        public State snapshot() {
            snapshots++;
            return new State(new LinkedHashMap<>(rows), nextId);
        }

        @Override
        public void restore(State state) {
            rows = new LinkedHashMap<>(state.rows);
            nextId = state.nextId;
        }
    }

    private FakeRepository people;
    private FakeRepository sales;
    private InMemoryTransactionRunner tx;

    @BeforeEach
    void setUp() {
        people = new FakeRepository();
        sales = new FakeRepository();
        tx = new InMemoryTransactionRunner(List.of(people, sales));
    }

    @Test
    void normalCompletionKeepsWritesAndReturnsTheResult() {
        int id = tx.inTransaction(() -> {
            people.save("Ana");
            sales.save("venda 1");
            return people.save("Bruno");
        });
        assertEquals(2, id);
        assertEquals(List.of("Ana", "Bruno"), people.names());
        assertEquals(List.of("venda 1"), sales.names());
    }

    @Test
    void voidWorkReturnsNull() {
        assertNull(tx.inTransaction(() -> {
            people.save("Ana");
            return null;
        }));
        assertEquals(List.of("Ana"), people.names());
    }

    @Test
    void exceptionInTheMiddleUndoesAllWritesInAllRepositories() {
        people.save("antes");

        assertThrows(IllegalStateException.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            sales.save("venda 1");
            throw new IllegalStateException("boom");
        }));

        assertEquals(List.of("antes"), people.names());
        assertEquals(List.of(), sales.names());
        assertEquals(2, people.save("depois"), "id counter rolled back too");
    }

    @Test
    void domainExceptionPropagatesUnchangedAfterRollback() {
        ConflictException thrown = new ConflictException(DomainMessages.CPF_TAKEN);

        ConflictException caught = assertThrows(ConflictException.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            throw thrown;
        }));

        assertSame(thrown, caught);
        assertEquals(DomainMessages.CPF_TAKEN, caught.detail());
        assertEquals(List.of(), people.names());
    }

    @Test
    void errorsAlsoRollBack() {
        assertThrows(AssertionError.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            throw new AssertionError("invariant");
        }));
        assertEquals(List.of(), people.names());
    }

    @Test
    void nestedCallJoinsTheOuterTransaction() {
        tx.inTransaction(() -> {
            people.save("Ana");
            tx.inTransaction(() -> sales.save("venda 1"));
            return people.save("Bruno");
        });
        assertEquals(1, people.snapshots, "only the outermost call takes snapshots");
        assertEquals(List.of("Ana", "Bruno"), people.names());
        assertEquals(List.of("venda 1"), sales.names());
    }

    @Test
    void outerFailureUndoesWritesOfACompletedNestedCall() {
        assertThrows(IllegalStateException.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            tx.inTransaction(() -> sales.save("venda 1"));
            throw new IllegalStateException("after nested");
        }));
        assertEquals(List.of(), people.names(), "nested call did not commit on its own");
        assertEquals(List.of(), sales.names());
    }

    @Test
    void nestedFailureCaughtByOuterDoesNotRollBackPartially() {
        tx.inTransaction(() -> {
            people.save("Ana");
            try {
                tx.inTransaction(() -> {
                    sales.save("venda 1");
                    throw new BusinessRuleException(DomainMessages.LOYALTY_XOR);
                });
            } catch (BusinessRuleException expected) {
                // The outer work decides to go on.
            }
            return people.save("Bruno");
        });
        assertEquals(List.of("Ana", "Bruno"), people.names());
        assertEquals(List.of("venda 1"), sales.names(), "nested writes kept: only the outermost call rolls back");
    }

    @Test
    void nestedFailurePropagatedByOuterRollsBackEverything() {
        assertThrows(BusinessRuleException.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            return tx.inTransaction(() -> {
                sales.save("venda 1");
                throw new BusinessRuleException(DomainMessages.LOYALTY_XOR);
            });
        }));
        assertEquals(List.of(), people.names());
        assertEquals(List.of(), sales.names());
    }

    @Test
    void runnerIsUsableAgainAfterARollback() {
        assertThrows(IllegalStateException.class, () -> tx.inTransaction(() -> {
            people.save("Ana");
            throw new IllegalStateException();
        }));
        assertFalse(tx.isInTransaction());
        tx.inTransaction(() -> people.save("Bruno"));
        assertEquals(List.of("Bruno"), people.names());
    }

    @Test
    void isInTransaction() {
        assertFalse(tx.isInTransaction());
        assertTrue(tx.inTransaction(() -> tx.isInTransaction()));
        assertTrue(tx.inTransaction(() -> tx.inTransaction(() -> tx.isInTransaction())));
        assertFalse(tx.isInTransaction());
    }

    @Test
    void nullWorkIsRejected() {
        assertThrows(NullPointerException.class, () -> tx.inTransaction(null));
        assertFalse(tx.isInTransaction());
    }

    @Test
    void transactionsOfDifferentThreadsAreSerialized() throws Exception {
        CountDownLatch insideFirst = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        AtomicBoolean secondRanWhileFirstOpen = new AtomicBoolean(false);
        AtomicBoolean firstOpen = new AtomicBoolean(false);

        Thread first = new Thread(() -> tx.inTransaction(() -> {
            firstOpen.set(true);
            insideFirst.countDown();
            try {
                releaseFirst.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            people.save("first");
            firstOpen.set(false);
            return null;
        }));
        Thread second = new Thread(() -> tx.inTransaction(() -> {
            if (firstOpen.get()) {
                secondRanWhileFirstOpen.set(true);
            }
            people.save("second");
            return null;
        }));

        first.start();
        assertTrue(insideFirst.await(5, TimeUnit.SECONDS));
        second.start();
        Thread.sleep(100); // give the second thread a chance to (wrongly) enter
        releaseFirst.countDown();
        first.join(5000);
        second.join(5000);

        assertFalse(secondRanWhileFirstOpen.get());
        assertEquals(List.of("first", "second"), people.names());
    }
}
