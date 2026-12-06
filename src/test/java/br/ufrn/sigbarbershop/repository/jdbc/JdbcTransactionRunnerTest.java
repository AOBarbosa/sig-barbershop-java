package br.ufrn.sigbarbershop.repository.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Person;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: commit, rollback and propagation REQUIRED of {@link JdbcTransactionRunner} on MySQL. */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcTransactionRunnerTest {

    private JdbcTransactionRunner tx;
    private JdbcPersonRepository people;

    @BeforeEach
    void setUp() {
        MySqlTestDatabase.truncateAll();
        tx = MySqlTestDatabase.runner();
        people = new JdbcPersonRepository(tx);
    }

    private static Person person(String name) {
        return new Person(name, null, null, null, false);
    }

    @Test
    void commitsOnNormalEnd() {
        int id = tx.inTransaction(() -> {
            Person p = person("Ana");
            people.save(p);
            assertTrue(tx.isInTransaction());
            return p.id();
        });
        assertFalse(tx.isInTransaction());
        assertTrue(people.exists(id));
    }

    @Test
    void rollsBackEverythingAndRethrowsTheSameException() {
        IllegalStateException boom = new IllegalStateException("boom");
        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> tx.inTransaction(() -> {
            people.save(person("Ana"));
            people.save(person("Bia"));
            throw boom;
        }));
        assertSame(boom, thrown);
        assertEquals(0, people.findAll().size());
        assertFalse(tx.isInTransaction());
    }

    @Test
    void nestedCallJoinsAndOnlyTheOutermostDecides() {
        assertThrows(IllegalStateException.class, () -> tx.inTransaction(() -> {
            tx.<Void>inTransaction(() -> {
                people.save(person("Inner"));
                return null;
            });
            throw new IllegalStateException("outer fails");
        }));
        assertEquals(0, people.findAll().size(), "the nested write is undone with the outer transaction");

        tx.<Void>inTransaction(() -> {
            try {
                tx.<Void>inTransaction(() -> {
                    people.save(person("Kept"));
                    throw new IllegalArgumentException("caught by the outer work");
                });
            } catch (IllegalArgumentException expected) {
                // the outer work goes on
            }
            return null;
        });
        assertEquals(1, people.findAll().size(), "nested writes are kept when the outer work ends normally");
    }

    @Test
    void connectionsGoBackToThePool() {
        for (int i = 0; i < 20; i++) {
            tx.<Void>inTransaction(() -> {
                people.findAll();
                return null;
            });
        }
        assertFalse(tx.isInTransaction());
    }
}
