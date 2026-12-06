package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Cashier;
import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** The role tables {@code CLIENTE}, {@code CAIXA} and {@code BARBEIRO}; the id is the person's id. */
public final class JdbcRoleRepositories {

    private JdbcRoleRepositories() {
    }

    /** {@link CustomerRepository} over {@code CLIENTE}. */
    public static final class Customers extends JdbcSupport implements CustomerRepository {

        public Customers(JdbcTransactionRunner db) {
            super(db);
        }

        private static Customer map(ResultSet rs) throws SQLException {
            return new Customer(rs.getInt("PESSOA_id_pessoa"), rs.getString("preferencias"), rs.getString("observacoes"));
        }

        @Override
        public /*@ nullable @*/ Customer findById(int id) {
            return one("SELECT PESSOA_id_pessoa, preferencias, observacoes FROM CLIENTE WHERE PESSOA_id_pessoa = ?",
                    Customers::map, id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM CLIENTE WHERE PESSOA_id_pessoa = ?", id);
        }

        @Override
        public List<Customer> findAll() {
            return list("SELECT PESSOA_id_pessoa, preferencias, observacoes FROM CLIENTE ORDER BY PESSOA_id_pessoa",
                    Customers::map);
        }

        @Override
        public void save(Customer customer) {
            update("INSERT INTO CLIENTE (PESSOA_id_pessoa, preferencias, observacoes) VALUES (?, ?, ?)",
                    customer.id(), customer.preferences(), customer.notes());
        }

        @Override
        public void update(Customer customer) {
            update("UPDATE CLIENTE SET preferencias = ?, observacoes = ? WHERE PESSOA_id_pessoa = ?",
                    customer.preferences(), customer.notes(), customer.id());
        }

        @Override
        public void delete(int id) {
            update("DELETE FROM CLIENTE WHERE PESSOA_id_pessoa = ?", id);
        }
    }

    /** {@link CashierRepository} over {@code CAIXA}. */
    public static final class Cashiers extends JdbcSupport implements CashierRepository {

        public Cashiers(JdbcTransactionRunner db) {
            super(db);
        }

        @Override
        public /*@ nullable @*/ Cashier findById(int id) {
            return one("SELECT PESSOA_id_pessoa FROM CAIXA WHERE PESSOA_id_pessoa = ?",
                    rs -> new Cashier(rs.getInt("PESSOA_id_pessoa")), id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM CAIXA WHERE PESSOA_id_pessoa = ?", id);
        }

        @Override
        public List<Cashier> findAll() {
            return list("SELECT PESSOA_id_pessoa FROM CAIXA ORDER BY PESSOA_id_pessoa",
                    rs -> new Cashier(rs.getInt("PESSOA_id_pessoa")));
        }

        @Override
        public void save(Cashier cashier) {
            update("INSERT INTO CAIXA (PESSOA_id_pessoa) VALUES (?)", cashier.id());
        }

        @Override
        public void delete(int id) {
            update("DELETE FROM CAIXA WHERE PESSOA_id_pessoa = ?", id);
        }
    }

    /** {@link BarberRepository} over {@code BARBEIRO} ({@code comissao_percentual DECIMAL(5,2)}). */
    public static final class Barbers extends JdbcSupport implements BarberRepository {

        public Barbers(JdbcTransactionRunner db) {
            super(db);
        }

        private static Barber map(ResultSet rs) throws SQLException {
            BigDecimal c = rs.getBigDecimal("comissao_percentual");
            Percentage commission = c == null ? null
                    : Percentage.ofHundredths(c.setScale(2, RoundingMode.HALF_UP).unscaledValue().longValueExact());
            return new Barber(rs.getInt("PESSOA_id_pessoa"), rs.getString("apelido"), commission);
        }

        private static /*@ nullable @*/ BigDecimal decimal(/*@ nullable @*/ Percentage p) {
            return p == null ? null : BigDecimal.valueOf(p.hundredths(), 2);
        }

        @Override
        public /*@ nullable @*/ Barber findById(int id) {
            return one("SELECT PESSOA_id_pessoa, apelido, comissao_percentual FROM BARBEIRO WHERE PESSOA_id_pessoa = ?",
                    Barbers::map, id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM BARBEIRO WHERE PESSOA_id_pessoa = ?", id);
        }

        @Override
        public List<Barber> findAll() {
            return list("SELECT PESSOA_id_pessoa, apelido, comissao_percentual FROM BARBEIRO ORDER BY PESSOA_id_pessoa",
                    Barbers::map);
        }

        @Override
        public void save(Barber barber) {
            update("INSERT INTO BARBEIRO (PESSOA_id_pessoa, apelido, comissao_percentual) VALUES (?, ?, ?)",
                    barber.id(), barber.nickname(), decimal(barber.commission()));
        }

        @Override
        public void update(Barber barber) {
            update("UPDATE BARBEIRO SET apelido = ?, comissao_percentual = ? WHERE PESSOA_id_pessoa = ?",
                    barber.nickname(), decimal(barber.commission()), barber.id());
        }

        @Override
        public void delete(int id) {
            update("DELETE FROM BARBEIRO WHERE PESSOA_id_pessoa = ?", id);
        }
    }
}
