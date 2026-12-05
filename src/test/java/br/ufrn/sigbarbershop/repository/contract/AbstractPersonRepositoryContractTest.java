package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Contract of {@link PersonRepository}, run against every implementation (memory now, MySQL in
 * Etapa 8). Subclasses only provide an empty repository.
 */
public abstract class AbstractPersonRepositoryContractTest {

    protected abstract PersonRepository newRepository();

    private PersonRepository repo;

    @BeforeEach
    void setUp() {
        repo = newRepository();
    }

    private Person saved(String name, String cpf, String email) {
        Person p = new Person(name, cpf, email, LocalDate.of(1990, 1, 1), false);
        repo.save(p);
        return p;
    }

    @Test
    void saveAssignsUniquePositiveIds() {
        Person a = saved("Ana", null, null);
        Person b = saved("Bruno", null, null);
        assertTrue(a.id() > 0);
        assertTrue(b.id() > 0);
        assertNotEquals(a.id(), b.id());
        assertTrue(repo.exists(a.id()));
    }

    @Test
    void missingIdGivesNull() {
        assertNull(repo.findById(999));
        assertFalse(repo.exists(999));
        Person a = saved("Ana", null, null);
        assertEquals(a.id(), repo.findById(a.id()).id());
    }

    @Test
    void storedFieldsRoundTrip() {
        Person a = saved("Ana", "111.111.111-11", "ana@email.com");
        Person loaded = repo.findById(a.id());
        assertEquals("Ana", loaded.name());
        assertEquals("111.111.111-11", loaded.cpf());
        assertEquals("ana@email.com", loaded.email());
        assertEquals(LocalDate.of(1990, 1, 1), loaded.birthDate());
        assertFalse(loaded.admin());
    }

    @Test
    void findAllIsOrderedByName() {
        saved("Carla", null, null);
        saved("ana", null, null);
        saved("Bruno", null, null);
        List<String> names = repo.findAll().stream().map(Person::name).toList();
        assertEquals(List.of("ana", "Bruno", "Carla"), names);
    }

    @Test
    void findByCpfAndEmail() {
        Person a = saved("Ana", "111.111.111-11", "ana@email.com");
        saved("Bruno", null, null);
        assertEquals(a.id(), repo.findByCpf("111.111.111-11").id());
        assertEquals(a.id(), repo.findByEmail("ana@email.com").id());
        assertNull(repo.findByCpf("999.999.999-99"));
        assertNull(repo.findByEmail("x@email.com"));
    }

    @Test
    void updateReplacesTheData() {
        Person a = saved("Ana", null, null);
        Person changed = new Person("Ana Maria", "222.222.222-22", null, null, true);
        changed.assignId(a.id());
        repo.update(changed);
        Person loaded = repo.findById(a.id());
        assertEquals("Ana Maria", loaded.name());
        assertTrue(loaded.admin());
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void deleteRemoves() {
        Person a = saved("Ana", null, null);
        Person b = saved("Bruno", null, null);
        repo.delete(a.id());
        assertFalse(repo.exists(a.id()));
        assertTrue(repo.exists(b.id()));
        Person c = saved("Carla", null, null);
        assertNotEquals(a.id(), c.id(), "ids are not reused after a delete");
    }

    @Test
    void passwordHash() {
        Person a = saved("Ana", null, null);
        assertNull(repo.passwordHash(a.id()), "no login yet");
        repo.setPasswordHash(a.id(), "pbkdf2_sha256$1$salt$hash");
        assertEquals("pbkdf2_sha256$1$salt$hash", repo.passwordHash(a.id()));
        Person changed = new Person("Ana B", null, null, null, false);
        changed.assignId(a.id());
        repo.update(changed);
        assertEquals("pbkdf2_sha256$1$salt$hash", repo.passwordHash(a.id()), "update keeps the hash");
    }
}
