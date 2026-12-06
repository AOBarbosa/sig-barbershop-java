package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Small helpers shared by the JDBC repositories: {@link PreparedStatement} with positional
 * parameters (never string concatenation), manual row mapping and conversions between the column
 * types and the domain values ({@code DECIMAL(10,2)} ⇄ {@link Money} in cents, {@code INT NULL}
 * ⇄ {@code 0} for an absent reference).
 */
abstract class JdbcSupport {

    /** Maps the current row of a result set. */
    @FunctionalInterface
    interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected final JdbcTransactionRunner db;

    protected JdbcSupport(JdbcTransactionRunner db) {
        this.db = db;
    }

    // ---- statements ----

    protected <T> List<T> list(String sql, RowMapper<T> mapper, Object... params) {
        return db.<List<T>>withConnection(c -> list(c, sql, mapper, params));
    }

    protected static <T> List<T> list(Connection c, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        }
    }

    protected <T> /*@ nullable @*/ T one(String sql, RowMapper<T> mapper, Object... params) {
        List<T> rows = list(sql, mapper, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** True when the query returns at least one row. */
    protected boolean any(String sql, Object... params) {
        Boolean found = db.<Boolean>withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
        return found != null && found;
    }

    protected int update(String sql, Object... params) {
        Integer n = db.<Integer>withConnection(c -> update(c, sql, params));
        return n == null ? 0 : n;
    }

    protected static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Runs an {@code INSERT} and returns the generated {@code AUTO_INCREMENT} key. */
    protected static int insert(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("no generated key for: " + sql);
                }
                return keys.getInt(1);
            }
        }
    }

    protected int insert(String sql, Object... params) {
        Integer id = db.<Integer>withConnection(c -> insert(c, sql, params));
        return id == null ? 0 : id;
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof Enum<?> e) {
                ps.setString(i + 1, e.name());
            } else if (p instanceof Money m) {
                ps.setBigDecimal(i + 1, decimal(m));
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    // ---- conversions ----

    protected static BigDecimal decimal(Money m) {
        return BigDecimal.valueOf(m.cents(), 2);
    }

    protected static Money money(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return Money.ofCents(value.setScale(2, RoundingMode.HALF_UP).unscaledValue().longValueExact());
    }

    /** {@code INT NULL} column: {@code 0} when absent (ids are always {@code > 0}). */
    protected static int intOrZero(ResultSet rs, String column) throws SQLException {
        int v = rs.getInt(column);
        return rs.wasNull() ? 0 : v;
    }

    /** {@code 0} (absent reference) is written as SQL {@code NULL}. */
    protected static /*@ nullable @*/ Integer nullIfZero(int id) {
        return id > 0 ? id : null;
    }

    protected static /*@ nullable @*/ LocalDate date(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDate.class);
    }

    protected static /*@ nullable @*/ LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class);
    }

    protected static LocalTime time(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalTime.class);
    }
}
