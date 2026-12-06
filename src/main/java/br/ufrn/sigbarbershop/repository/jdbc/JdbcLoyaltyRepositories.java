package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Loyalty rules ({@code FIDELIDADE}) and the points history ({@code HISTORICO_PONTOS}). An absent
 * reference ({@code 0} in the domain) is SQL {@code NULL}; the XOR and the single origin are also
 * {@code CHECK} constraints of the schema (decisions D1 and D2).
 */
public final class JdbcLoyaltyRepositories {

    private JdbcLoyaltyRepositories() {
    }

    /** {@link LoyaltyRuleRepository} over {@code FIDELIDADE}. */
    public static final class Rules extends JdbcSupport implements LoyaltyRuleRepository {

        private static final String COLUMNS =
                "id_fidelidade, SERVICO_id_servico, PRODUTO_id_produto, pontos_acumulados, pontos_uso, ativo";

        public Rules(JdbcTransactionRunner db) {
            super(db);
        }

        private static LoyaltyRule map(ResultSet rs) throws SQLException {
            LoyaltyRule r = new LoyaltyRule(intOrZero(rs, "SERVICO_id_servico"), intOrZero(rs, "PRODUTO_id_produto"),
                    rs.getInt("pontos_acumulados"), rs.getInt("pontos_uso"), rs.getBoolean("ativo"));
            r.assignId(rs.getInt("id_fidelidade"));
            return r;
        }

        @Override
        public /*@ nullable @*/ LoyaltyRule findById(int id) {
            return one("SELECT " + COLUMNS + " FROM FIDELIDADE WHERE id_fidelidade = ?", Rules::map, id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM FIDELIDADE WHERE id_fidelidade = ?", id);
        }

        @Override
        public List<LoyaltyRule> findAll() {
            return list("SELECT " + COLUMNS + " FROM FIDELIDADE ORDER BY id_fidelidade", Rules::map);
        }

        @Override
        public LoyaltyRule[] activeRules() {
            return list("SELECT " + COLUMNS + " FROM FIDELIDADE WHERE ativo = TRUE ORDER BY id_fidelidade", Rules::map)
                    .toArray(new LoyaltyRule[0]);
        }

        @Override
        public boolean existsByService(int serviceId) {
            return any("SELECT 1 FROM FIDELIDADE WHERE SERVICO_id_servico = ? LIMIT 1", serviceId);
        }

        @Override
        public boolean existsByProduct(int productId) {
            return any("SELECT 1 FROM FIDELIDADE WHERE PRODUTO_id_produto = ? LIMIT 1", productId);
        }

        @Override
        public void save(LoyaltyRule rule) {
            rule.assignId(insert("INSERT INTO FIDELIDADE (SERVICO_id_servico, PRODUTO_id_produto, pontos_acumulados,"
                    + " pontos_uso, ativo) VALUES (?, ?, ?, ?, ?)", nullIfZero(rule.serviceId()),
                    nullIfZero(rule.productId()), rule.pointsEarned(), rule.pointsToRedeem(), rule.active()));
        }

        @Override
        public void update(LoyaltyRule rule) {
            update("UPDATE FIDELIDADE SET SERVICO_id_servico = ?, PRODUTO_id_produto = ?, pontos_acumulados = ?,"
                    + " pontos_uso = ?, ativo = ? WHERE id_fidelidade = ?", nullIfZero(rule.serviceId()),
                    nullIfZero(rule.productId()), rule.pointsEarned(), rule.pointsToRedeem(), rule.active(), rule.id());
        }

        @Override
        public void delete(int id) {
            update("DELETE FROM FIDELIDADE WHERE id_fidelidade = ?", id);
        }
    }

    /** {@link PointsMovementRepository} over {@code HISTORICO_PONTOS} (append-only). */
    public static final class Movements extends JdbcSupport implements PointsMovementRepository {

        public Movements(JdbcTransactionRunner db) {
            super(db);
        }

        private static PointsMovement map(ResultSet rs) throws SQLException {
            PointsMovement m = new PointsMovement(rs.getInt("CLIENTE_PESSOA_id_pessoa"), intOrZero(rs, "VENDA_id_venda"),
                    intOrZero(rs, "ATENDIMENTO_id_atendimento"), rs.getInt("FIDELIDADE_id_fidelidade"),
                    rs.getInt("pontos"), MovementType.valueOf(rs.getString("tipo_movimentacao")),
                    dateTime(rs, "data_movimentacao"));
            m.assignId(rs.getInt("id_movimentacao"));
            return m;
        }

        @Override
        public List<PointsMovement> findByClient(int clientId) {
            return list("SELECT id_movimentacao, CLIENTE_PESSOA_id_pessoa, VENDA_id_venda, ATENDIMENTO_id_atendimento,"
                    + " FIDELIDADE_id_fidelidade, pontos, tipo_movimentacao, data_movimentacao FROM HISTORICO_PONTOS"
                    + " WHERE CLIENTE_PESSOA_id_pessoa = ? ORDER BY data_movimentacao DESC, id_movimentacao DESC",
                    Movements::map, clientId);
        }

        @Override
        public void save(PointsMovement movement) {
            movement.assignId(insert("INSERT INTO HISTORICO_PONTOS (CLIENTE_PESSOA_id_pessoa, VENDA_id_venda,"
                    + " ATENDIMENTO_id_atendimento, FIDELIDADE_id_fidelidade, pontos, tipo_movimentacao,"
                    + " data_movimentacao) VALUES (?, ?, ?, ?, ?, ?, ?)", movement.clientId(),
                    nullIfZero(movement.saleId()), nullIfZero(movement.appointmentId()), movement.ruleId(),
                    movement.points(), movement.type(), movement.dateTime()));
        }

        @Override
        public boolean existsByClient(int clientId) {
            return any("SELECT 1 FROM HISTORICO_PONTOS WHERE CLIENTE_PESSOA_id_pessoa = ? LIMIT 1", clientId);
        }

        @Override
        public boolean existsBySale(int saleId) {
            return any("SELECT 1 FROM HISTORICO_PONTOS WHERE VENDA_id_venda = ? LIMIT 1", saleId);
        }

        @Override
        public boolean existsByAppointment(int appointmentId) {
            return any("SELECT 1 FROM HISTORICO_PONTOS WHERE ATENDIMENTO_id_atendimento = ? LIMIT 1", appointmentId);
        }

        @Override
        public boolean existsByRule(int ruleId) {
            return any("SELECT 1 FROM HISTORICO_PONTOS WHERE FIDELIDADE_id_fidelidade = ? LIMIT 1", ruleId);
        }
    }
}
