package br.ufrn.sigbarbershop.repository.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contract of {@link PhoneRepository}; subclasses provide an empty repository. */
public abstract class AbstractPhoneRepositoryContractTest {

    protected abstract PhoneRepository newRepository();

    private PhoneRepository repo;

    @BeforeEach
    void setUp() {
        repo = newRepository();
    }

    @Test
    void saveFindExists() {
        repo.save(new Phone(1, "84999990000"));
        assertTrue(repo.exists(1, "84999990000"));
        assertEquals("84999990000", repo.find(1, "84999990000").number());
        assertFalse(repo.exists(2, "84999990000"), "the key includes the person");
        assertNull(repo.find(1, "0000"));
    }

    @Test
    void findByPersonIsOrderedByNumberAndFiltered() {
        repo.save(new Phone(1, "3333"));
        repo.save(new Phone(2, "2222"));
        repo.save(new Phone(1, "1111"));
        List<String> numbers = repo.findByPerson(1).stream().map(Phone::number).toList();
        assertEquals(List.of("1111", "3333"), numbers);
        assertTrue(repo.findByPerson(9).isEmpty());
    }

    @Test
    void changeNumberMovesTheKey() {
        repo.save(new Phone(1, "1111"));
        repo.changeNumber(1, "1111", "2222");
        assertFalse(repo.exists(1, "1111"));
        assertTrue(repo.exists(1, "2222"));
        repo.changeNumber(1, "2222", "2222");
        assertTrue(repo.exists(1, "2222"), "same number is a no-op");
        assertEquals(1, repo.findByPerson(1).size());
    }

    @Test
    void deleteRemovesOnlyThatPhone() {
        repo.save(new Phone(1, "1111"));
        repo.save(new Phone(1, "2222"));
        repo.delete(1, "1111");
        assertFalse(repo.exists(1, "1111"));
        assertTrue(repo.exists(1, "2222"));
    }
}
