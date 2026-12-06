package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Phone;
import br.ufrn.sigbarbershop.repository.PhoneRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** {@link PhoneRepository} over {@code TELEFONE} (key {@code (PESSOA_id_pessoa, telefone)}). */
public final class JdbcPhoneRepository extends JdbcSupport implements PhoneRepository {

    public JdbcPhoneRepository(JdbcTransactionRunner db) {
        super(db);
    }

    private static Phone map(ResultSet rs) throws SQLException {
        return new Phone(rs.getInt("PESSOA_id_pessoa"), rs.getString("telefone"));
    }

    @Override
    public /*@ nullable @*/ Phone find(int personId, String number) {
        return one("SELECT PESSOA_id_pessoa, telefone FROM TELEFONE WHERE PESSOA_id_pessoa = ? AND telefone = ?",
                JdbcPhoneRepository::map, personId, number);
    }

    @Override
    public boolean exists(int personId, String number) {
        return any("SELECT 1 FROM TELEFONE WHERE PESSOA_id_pessoa = ? AND telefone = ?", personId, number);
    }

    @Override
    public List<Phone> findByPerson(int personId) {
        return list("SELECT PESSOA_id_pessoa, telefone FROM TELEFONE WHERE PESSOA_id_pessoa = ? ORDER BY telefone",
                JdbcPhoneRepository::map, personId);
    }

    @Override
    public void save(Phone phone) {
        update("INSERT INTO TELEFONE (PESSOA_id_pessoa, telefone) VALUES (?, ?)", phone.personId(), phone.number());
    }

    @Override
    public void changeNumber(int personId, String oldNumber, String newNumber) {
        update("UPDATE TELEFONE SET telefone = ? WHERE PESSOA_id_pessoa = ? AND telefone = ?",
                newNumber, personId, oldNumber);
    }

    @Override
    public void delete(int personId, String number) {
        update("DELETE FROM TELEFONE WHERE PESSOA_id_pessoa = ? AND telefone = ?", personId, number);
    }
}
