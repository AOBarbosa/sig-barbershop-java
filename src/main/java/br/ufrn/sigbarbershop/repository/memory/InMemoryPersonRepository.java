package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;

/** In-memory {@link PersonRepository}. People are immutable (except the id) and shared. */
public final class InMemoryPersonRepository implements PersonRepository, Snapshotable<InMemoryPersonRepository.State> {

    /** Copy of the whole state, for transaction rollback. */
    public static final class State {
        private final TreeMap<Integer, Person> rows;
        private final HashMap<Integer, String> hashes;
        private final int lastId;

        private State(TreeMap<Integer, Person> rows, HashMap<Integer, String> hashes, int lastId) {
            this.rows = rows;
            this.hashes = hashes;
            this.lastId = lastId;
        }
    }

    private final /*@ spec_public @*/ TreeMap<Integer, Person> rows = new TreeMap<>(); //@ in contents;
    /** Number of rows, mirrored after every write (a represents clause may not call TreeMap.size()). */
    private /*@ spec_public @*/ int n; //@ in count;
    private final HashMap<Integer, String> hashes = new HashMap<>(); //@ in contents;
    private int lastId; //@ in contents;

    //@ public represents count = n;
    //@ public invariant n == rows.size();

    @Override
    public /*@ nullable @*/ Person findById(int id) {
        return rows.get(id);
    }

    @Override
    public boolean exists(int id) {
        return rows.containsKey(id);
    }

    @Override
    public List<Person> findAll() {
        List<Person> all = new ArrayList<>(rows.values());
        all.sort(Comparator.comparing(Person::name, Copies.NAME_ORDER).thenComparingInt(Person::id));
        return all;
    }

    @Override
    public /*@ nullable @*/ Person findByCpf(String cpf) {
        for (Person p : rows.values()) {
            if (cpf.equals(p.cpf())) {
                return p;
            }
        }
        return null;
    }

    @Override
    public /*@ nullable @*/ Person findByEmail(String email) {
        for (Person p : rows.values()) {
            if (email.equals(p.email())) {
                return p;
            }
        }
        return null;
    }

    @Override
    public void save(Person person) {
        lastId = lastId + 1;
        person.assignId(lastId);
        rows.put(lastId, person);
        n = rows.size();
    }

    @Override
    public void update(Person person) {
        rows.put(person.id(), person);
        n = rows.size();
    }

    @Override
    public void delete(int id) {
        rows.remove(id);
        hashes.remove(id);
        n = rows.size();
    }

    @Override
    public /*@ nullable @*/ String passwordHash(int id) {
        return hashes.get(id);
    }

    @Override
    public void setPasswordHash(int id, String hash) {
        hashes.put(id, hash);
    }

    @Override
    public State snapshot() {
        return new State(new TreeMap<>(rows), new HashMap<>(hashes), lastId);
    }

    @Override
    public void restore(State state) {
        rows.clear();
        rows.putAll(state.rows);
        hashes.clear();
        hashes.putAll(state.hashes);
        lastId = state.lastId;
        n = rows.size();
    }
}
