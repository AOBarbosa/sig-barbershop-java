package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link PhoneRepository}; key {@code (personId, number)}. Phones are immutable and shared. */
public final class InMemoryPhoneRepository implements PhoneRepository, Snapshotable<TreeMap<InMemoryPhoneRepository.Key, Phone>> {

    /** Composite key ordered by person, then number ({@code ORDER BY telefone} within a person). */
    public record Key(int personId, String number) implements Comparable<Key> {
        @Override
        public int compareTo(Key o) {
            int c = Integer.compare(personId, o.personId);
            return c != 0 ? c : number.compareTo(o.number);
        }
    }

    private final /*@ spec_public @*/ TreeMap<Key, Phone> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Phone find(int personId, String number) {
        return rows.get(new Key(personId, number));
    }

    @Override
    public boolean exists(int personId, String number) {
        return rows.containsKey(new Key(personId, number));
    }

    @Override
    public List<Phone> findByPerson(int personId) {
        return new ArrayList<>(rows.subMap(new Key(personId, ""), true, new Key(personId + 1, ""), false).values());
    }

    @Override
    public void save(Phone phone) {
        rows.put(new Key(phone.personId(), phone.number()), phone);
        n = rows.size();
    }

    @Override
    public void changeNumber(int personId, String oldNumber, String newNumber) {
        rows.remove(new Key(personId, oldNumber));
        rows.put(new Key(personId, newNumber), new Phone(personId, newNumber));
        n = rows.size();
    }

    @Override
    public void delete(int personId, String number) {
        rows.remove(new Key(personId, number));
        n = rows.size();
    }

    /** Removes all phones of a person ({@code ON DELETE CASCADE}). */
    public void deleteByPerson(int personId) {
        rows.subMap(new Key(personId, ""), true, new Key(personId + 1, ""), false).clear();
        n = rows.size();
    }

    @Override
    public TreeMap<Key, Phone> snapshot() {
        return new TreeMap<>(rows);
    }

    @Override
    public void restore(TreeMap<Key, Phone> state) {
        rows.clear();
        rows.putAll(state);
        n = rows.size();
    }
}
