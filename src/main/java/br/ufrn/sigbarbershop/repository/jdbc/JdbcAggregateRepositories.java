package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.domain.SaleItem;
import br.ufrn.sigbarbershop.domain.SaleStatus;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Appointments ({@code ATENDIMENTO} + {@code ATENDIMENTO_SERVICO}) and sales ({@code VENDA} +
 * {@code VENDA_PRODUTO}), stored and loaded as whole aggregates. {@code valor_total} is written
 * from the aggregate's own total. An update rewrites the lines (delete + insert) in the same
 * transaction.
 *
 * <p>The table {@code ATENDIMENTO_SERVICO} keeps only the price charged; the duration of each line
 * (fix P3) is the current {@code duracao_em_minutos} of the service, read with the lines, or the
 * 30-minute grid when the service has no current price.
 */
public final class JdbcAggregateRepositories {

    /** Duration of a line whose service has no current price (the frontend grid). */
    static final int DEFAULT_LINE_MINUTES = 30;

    private JdbcAggregateRepositories() {
    }

    /** {@link AppointmentRepository}. */
    public static final class Appointments extends JdbcSupport implements AppointmentRepository {

        private static final String SELECT = "SELECT id_atendimento, CLIENTE_PESSOA_id_pessoa, BARBEIRO_PESSOA_id_pessoa,"
                + " data_hora_inicio, data_hora_fim, status, observacoes FROM ATENDIMENTO";
        private static final String NEWEST_FIRST = " ORDER BY data_hora_inicio DESC, id_atendimento DESC";

        /** One appointment row before its lines are read. */
        private record Row(int id, int client, int barber, LocalDateTime start, /*@ nullable @*/ LocalDateTime end,
                           AppointmentStatus status, /*@ nullable @*/ String notes) {
        }

        public Appointments(JdbcTransactionRunner db) {
            super(db);
        }

        private static Row row(ResultSet rs) throws SQLException {
            return new Row(rs.getInt("id_atendimento"), rs.getInt("CLIENTE_PESSOA_id_pessoa"),
                    rs.getInt("BARBEIRO_PESSOA_id_pessoa"), dateTime(rs, "data_hora_inicio"),
                    dateTime(rs, "data_hora_fim"), AppointmentStatus.valueOf(rs.getString("status")),
                    rs.getString("observacoes"));
        }

        private static List<AppointmentItem> items(Connection c, int id) throws SQLException {
            return list(c, "SELECT a.SERVICO_id_servico, a.preco_cobrado, h.duracao_em_minutos"
                    + " FROM ATENDIMENTO_SERVICO a LEFT JOIN HISTORICO_SERVICO h"
                    + " ON h.SERVICO_id_servico = a.SERVICO_id_servico AND h.ativo = TRUE AND h.data_fim IS NULL"
                    + " WHERE a.ATENDIMENTO_id_atendimento = ? ORDER BY a.SERVICO_id_servico", rs -> {
                        int minutes = rs.getInt("duracao_em_minutos");
                        return new AppointmentItem(rs.getInt("SERVICO_id_servico"), money(rs, "preco_cobrado"),
                                rs.wasNull() || minutes <= 0 ? DEFAULT_LINE_MINUTES : minutes);
                    }, id);
        }

        private List<Appointment> load(String where, Object... params) {
            return db.<List<Appointment>>withConnection(c -> {
                List<Appointment> out = new ArrayList<>();
                for (Row r : list(c, SELECT + where, Appointments::row, params)) {
                    out.add(Appointment.restore(r.id(), r.client(), r.barber(), r.start(), r.status(),
                            items(c, r.id()), r.end(), r.notes()));
                }
                return out;
            });
        }

        @Override
        public /*@ nullable @*/ Appointment findById(int id) {
            List<Appointment> found = load(" WHERE id_atendimento = ?", id);
            return found.isEmpty() ? null : found.get(0);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM ATENDIMENTO WHERE id_atendimento = ?", id);
        }

        @Override
        public List<Appointment> findAll() {
            return load(NEWEST_FIRST);
        }

        @Override
        public List<Appointment> findByClient(int clientId) {
            return load(" WHERE CLIENTE_PESSOA_id_pessoa = ?" + NEWEST_FIRST, clientId);
        }

        @Override
        public List<Appointment> findActiveByBarberBetween(int barberId, LocalDateTime from, LocalDateTime to) {
            return load(" WHERE BARBEIRO_PESSOA_id_pessoa = ? AND status <> 'CANCELADO'"
                    + " AND data_hora_inicio BETWEEN ? AND ? ORDER BY data_hora_inicio, id_atendimento",
                    barberId, from, to);
        }

        @Override
        public void save(Appointment appointment) {
            db.<Void>withConnection(c -> {
                int id = insert(c, "INSERT INTO ATENDIMENTO (CLIENTE_PESSOA_id_pessoa, BARBEIRO_PESSOA_id_pessoa,"
                        + " data_hora_inicio, data_hora_fim, valor_total, status, observacoes)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?)", appointment.clientId(), appointment.barberId(),
                        appointment.start(), appointment.end(), appointment.total(), appointment.status(),
                        appointment.notes());
                appointment.assignId(id);
                insertItems(c, appointment);
                return null;
            });
        }

        @Override
        public void update(Appointment appointment) {
            db.<Void>withConnection(c -> {
                update(c, "UPDATE ATENDIMENTO SET CLIENTE_PESSOA_id_pessoa = ?, BARBEIRO_PESSOA_id_pessoa = ?,"
                        + " data_hora_inicio = ?, data_hora_fim = ?, valor_total = ?, status = ?, observacoes = ?"
                        + " WHERE id_atendimento = ?", appointment.clientId(), appointment.barberId(),
                        appointment.start(), appointment.end(), appointment.total(), appointment.status(),
                        appointment.notes(), appointment.id());
                update(c, "DELETE FROM ATENDIMENTO_SERVICO WHERE ATENDIMENTO_id_atendimento = ?", appointment.id());
                insertItems(c, appointment);
                return null;
            });
        }

        private static void insertItems(Connection c, Appointment appointment) throws SQLException {
            for (AppointmentItem item : appointment.items()) {
                update(c, "INSERT INTO ATENDIMENTO_SERVICO (ATENDIMENTO_id_atendimento, SERVICO_id_servico,"
                        + " preco_cobrado) VALUES (?, ?, ?)", appointment.id(), item.serviceId(), item.charged());
            }
        }

        @Override
        public void delete(int id) {
            db.<Integer>withConnection(c -> {
                // explicit, not only ON DELETE CASCADE: also correct with foreign-key checks off
                update(c, "DELETE FROM ATENDIMENTO_SERVICO WHERE ATENDIMENTO_id_atendimento = ?", id);
                return update(c, "DELETE FROM ATENDIMENTO WHERE id_atendimento = ?", id);
            });
        }

        @Override
        public boolean existsByClient(int clientId) {
            return any("SELECT 1 FROM ATENDIMENTO WHERE CLIENTE_PESSOA_id_pessoa = ? LIMIT 1", clientId);
        }

        @Override
        public boolean existsByBarber(int barberId) {
            return any("SELECT 1 FROM ATENDIMENTO WHERE BARBEIRO_PESSOA_id_pessoa = ? LIMIT 1", barberId);
        }

        @Override
        public boolean existsByService(int serviceId) {
            return any("SELECT 1 FROM ATENDIMENTO_SERVICO WHERE SERVICO_id_servico = ? LIMIT 1", serviceId);
        }
    }

    /** {@link SaleRepository}. */
    public static final class Sales extends JdbcSupport implements SaleRepository {

        private static final String SELECT = "SELECT id_venda, CLIENTE_PESSOA_id_pessoa, CAIXA_PESSOA_id_pessoa,"
                + " data_hora, status, forma_pagamento, desconto FROM VENDA";

        /** One sale row before its lines are read. */
        private record Row(int id, int client, int cashier, LocalDateTime when, SaleStatus status,
                           PaymentMethod payment, br.ufrn.sigbarbershop.domain.Money discount) {
        }

        public Sales(JdbcTransactionRunner db) {
            super(db);
        }

        private static Row row(ResultSet rs) throws SQLException {
            return new Row(rs.getInt("id_venda"), rs.getInt("CLIENTE_PESSOA_id_pessoa"),
                    rs.getInt("CAIXA_PESSOA_id_pessoa"), dateTime(rs, "data_hora"),
                    SaleStatus.valueOf(rs.getString("status")), PaymentMethod.valueOf(rs.getString("forma_pagamento")),
                    money(rs, "desconto"));
        }

        private static List<SaleItem> items(Connection c, int id) throws SQLException {
            return list(c, "SELECT PRODUTO_id_produto, quantidade, preco_unitario FROM VENDA_PRODUTO"
                    + " WHERE VENDA_id_venda = ? ORDER BY PRODUTO_id_produto",
                    rs -> new SaleItem(rs.getInt("PRODUTO_id_produto"), rs.getInt("quantidade"),
                            money(rs, "preco_unitario")), id);
        }

        private List<Sale> load(String where, Object... params) {
            return db.<List<Sale>>withConnection(c -> {
                List<Sale> out = new ArrayList<>();
                for (Row r : list(c, SELECT + where, Sales::row, params)) {
                    out.add(Sale.restore(r.id(), r.client(), r.cashier(), r.when(), r.payment(), r.discount(),
                            r.status(), items(c, r.id())));
                }
                return out;
            });
        }

        @Override
        public /*@ nullable @*/ Sale findById(int id) {
            List<Sale> found = load(" WHERE id_venda = ?", id);
            return found.isEmpty() ? null : found.get(0);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM VENDA WHERE id_venda = ?", id);
        }

        @Override
        public List<Sale> findAll() {
            return load(" ORDER BY data_hora DESC, id_venda DESC");
        }

        @Override
        public void save(Sale sale) {
            db.<Void>withConnection(c -> {
                int id = insert(c, "INSERT INTO VENDA (CLIENTE_PESSOA_id_pessoa, CAIXA_PESSOA_id_pessoa, data_hora,"
                        + " valor_total, status, forma_pagamento, desconto) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        sale.clientId(), sale.cashierId(), sale.dateTime(), sale.total(), sale.status(),
                        sale.paymentMethod(), sale.discount());
                sale.assignId(id);
                insertItems(c, sale);
                return null;
            });
        }

        @Override
        public void update(Sale sale) {
            db.<Void>withConnection(c -> {
                update(c, "UPDATE VENDA SET CLIENTE_PESSOA_id_pessoa = ?, CAIXA_PESSOA_id_pessoa = ?, data_hora = ?,"
                        + " valor_total = ?, status = ?, forma_pagamento = ?, desconto = ? WHERE id_venda = ?",
                        sale.clientId(), sale.cashierId(), sale.dateTime(), sale.total(), sale.status(),
                        sale.paymentMethod(), sale.discount(), sale.id());
                update(c, "DELETE FROM VENDA_PRODUTO WHERE VENDA_id_venda = ?", sale.id());
                insertItems(c, sale);
                return null;
            });
        }

        private static void insertItems(Connection c, Sale sale) throws SQLException {
            for (SaleItem item : sale.items()) {
                update(c, "INSERT INTO VENDA_PRODUTO (VENDA_id_venda, PRODUTO_id_produto, quantidade, preco_unitario)"
                        + " VALUES (?, ?, ?, ?)", sale.id(), item.productId(), item.quantity(), item.unitPrice());
            }
        }

        @Override
        public void delete(int id) {
            db.<Integer>withConnection(c -> {
                // explicit, not only ON DELETE CASCADE: also correct with foreign-key checks off
                update(c, "DELETE FROM VENDA_PRODUTO WHERE VENDA_id_venda = ?", id);
                return update(c, "DELETE FROM VENDA WHERE id_venda = ?", id);
            });
        }

        @Override
        public boolean existsByClient(int clientId) {
            return any("SELECT 1 FROM VENDA WHERE CLIENTE_PESSOA_id_pessoa = ? LIMIT 1", clientId);
        }

        @Override
        public boolean existsByCashier(int cashierId) {
            return any("SELECT 1 FROM VENDA WHERE CAIXA_PESSOA_id_pessoa = ? LIMIT 1", cashierId);
        }

        @Override
        public boolean existsByProduct(int productId) {
            return any("SELECT 1 FROM VENDA_PRODUTO WHERE PRODUTO_id_produto = ? LIMIT 1", productId);
        }
    }
}
