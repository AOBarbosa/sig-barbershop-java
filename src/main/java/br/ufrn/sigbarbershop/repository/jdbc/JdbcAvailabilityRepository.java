package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Availability;
import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;

/** {@link AvailabilityRepository} over {@code DISPONIBILIDADE}. */
public final class JdbcAvailabilityRepository extends JdbcSupport implements AvailabilityRepository {

    private static final String COLUMNS =
            "id_disponibilidade, BARBEIRO_PESSOA_id_pessoa, dia_semana, hora_inicio, hora_fim, ativo";

    public JdbcAvailabilityRepository(JdbcTransactionRunner db) {
        super(db);
    }

    private static Availability map(ResultSet rs) throws SQLException {
        Availability a = new Availability(rs.getInt("BARBEIRO_PESSOA_id_pessoa"),
                DayOfWeekPt.valueOf(rs.getString("dia_semana")), time(rs, "hora_inicio").toSecondOfDay(),
                time(rs, "hora_fim").toSecondOfDay(), rs.getBoolean("ativo"));
        a.assignId(rs.getInt("id_disponibilidade"));
        return a;
    }

    @Override
    public /*@ nullable @*/ Availability findById(int id) {
        return one("SELECT " + COLUMNS + " FROM DISPONIBILIDADE WHERE id_disponibilidade = ?",
                JdbcAvailabilityRepository::map, id);
    }

    @Override
    public boolean exists(int id) {
        return any("SELECT 1 FROM DISPONIBILIDADE WHERE id_disponibilidade = ?", id);
    }

    @Override
    public List<Availability> findByBarber(int barberId) {
        // ENUM columns sort by declaration order: SEGUNDA..DOMINGO, as FIELD(dia_semana, ...) did.
        return list("SELECT " + COLUMNS + " FROM DISPONIBILIDADE WHERE BARBEIRO_PESSOA_id_pessoa = ?"
                + " ORDER BY dia_semana, hora_inicio, id_disponibilidade", JdbcAvailabilityRepository::map, barberId);
    }

    @Override
    public void save(Availability availability) {
        int id = insert("INSERT INTO DISPONIBILIDADE (BARBEIRO_PESSOA_id_pessoa, dia_semana, hora_inicio, hora_fim, ativo)"
                + " VALUES (?, ?, ?, ?, ?)", availability.barberId(), availability.day(),
                LocalTime.ofSecondOfDay(availability.startSecond()), LocalTime.ofSecondOfDay(availability.endSecond()),
                availability.active());
        availability.assignId(id);
    }

    @Override
    public void update(Availability availability) {
        update("UPDATE DISPONIBILIDADE SET BARBEIRO_PESSOA_id_pessoa = ?, dia_semana = ?, hora_inicio = ?, hora_fim = ?,"
                + " ativo = ? WHERE id_disponibilidade = ?", availability.barberId(), availability.day(),
                LocalTime.ofSecondOfDay(availability.startSecond()), LocalTime.ofSecondOfDay(availability.endSecond()),
                availability.active(), availability.id());
    }

    @Override
    public void delete(int id) {
        update("DELETE FROM DISPONIBILIDADE WHERE id_disponibilidade = ?", id);
    }
}
