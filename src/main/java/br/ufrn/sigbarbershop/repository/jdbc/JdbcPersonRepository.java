package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.repository.PersonRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * {@link PersonRepository} over {@code PESSOA} (password hash in {@code senha_hash}). The abstract
 * state ({@code contents}, {@code count}) is the table itself: the contracts are checked by the
 * repository contract suite against MySQL.
 */
public final class JdbcPersonRepository extends JdbcSupport implements PersonRepository {

    private static final String COLUMNS = "id_pessoa, nome, cpf, email, data_nascimento, admin";

    public JdbcPersonRepository(JdbcTransactionRunner db) {
        super(db);
    }

    private static Person map(ResultSet rs) throws SQLException {
        Person p = new Person(rs.getString("nome"), rs.getString("cpf"), rs.getString("email"),
                date(rs, "data_nascimento"), rs.getBoolean("admin"));
        p.assignId(rs.getInt("id_pessoa"));
        return p;
    }

    @Override
    public /*@ nullable @*/ Person findById(int id) {
        return one("SELECT " + COLUMNS + " FROM PESSOA WHERE id_pessoa = ?", JdbcPersonRepository::map, id);
    }

    @Override
    public boolean exists(int id) {
        return any("SELECT 1 FROM PESSOA WHERE id_pessoa = ?", id);
    }

    @Override
    public List<Person> findAll() {
        return list("SELECT " + COLUMNS + " FROM PESSOA ORDER BY nome, id_pessoa", JdbcPersonRepository::map);
    }

    @Override
    public /*@ nullable @*/ Person findByCpf(String cpf) {
        return one("SELECT " + COLUMNS + " FROM PESSOA WHERE cpf = ?", JdbcPersonRepository::map, cpf);
    }

    @Override
    public /*@ nullable @*/ Person findByEmail(String email) {
        return one("SELECT " + COLUMNS + " FROM PESSOA WHERE email = ?", JdbcPersonRepository::map, email);
    }

    @Override
    public void save(Person person) {
        int id = insert("INSERT INTO PESSOA (nome, cpf, email, data_nascimento, admin) VALUES (?, ?, ?, ?, ?)",
                person.name(), person.cpf(), person.email(), person.birthDate(), person.admin());
        person.assignId(id);
    }

    @Override
    public void update(Person person) {
        update("UPDATE PESSOA SET nome = ?, cpf = ?, email = ?, data_nascimento = ?, admin = ? WHERE id_pessoa = ?",
                person.name(), person.cpf(), person.email(), person.birthDate(), person.admin(), person.id());
    }

    @Override
    public void delete(int id) {
        update("DELETE FROM PESSOA WHERE id_pessoa = ?", id);
    }

    @Override
    public /*@ nullable @*/ String passwordHash(int id) {
        return one("SELECT senha_hash FROM PESSOA WHERE id_pessoa = ?", rs -> rs.getString("senha_hash"), id);
    }

    @Override
    public void setPasswordHash(int id, String hash) {
        update("UPDATE PESSOA SET senha_hash = ? WHERE id_pessoa = ?", hash, id);
    }
}
