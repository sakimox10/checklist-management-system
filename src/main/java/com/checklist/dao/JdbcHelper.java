package com.checklist.dao;

import com.checklist.util.DbUtil;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Small helpers shared by the checklist DAOs. */
final class JdbcHelper {
    private JdbcHelper() {}

    interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }

    static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object v = params[i];
            if (v == null) ps.setNull(i + 1, Types.NULL);
            else if (v instanceof LocalDate d) ps.setDate(i + 1, Date.valueOf(d));
            else if (v instanceof LocalDateTime t) ps.setTimestamp(i + 1, Timestamp.valueOf(t));
            else if (v instanceof Boolean b) ps.setBoolean(i + 1, b);
            else if (v instanceof Enum<?> e) ps.setString(i + 1, e.name());
            else ps.setObject(i + 1, v);
        }
    }

    static <T> List<T> list(String sql, RowMapper<T> m, Object... params) {
        List<T> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(m.map(rs)); }
        } catch (SQLException e) {
            throw new RuntimeException("Database query failed: " + e.getMessage(), e);
        }
        return out;
    }

    static <T> T one(String sql, RowMapper<T> m, Object... params) {
        List<T> l = list(sql, m, params);
        return l.isEmpty() ? null : l.get(0);
    }

    static int update(String sql, Object... params) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Database update failed: " + e.getMessage(), e);
        }
    }

    static long insert(String sql, Object... params) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); return rs.getLong(1); }
        } catch (SQLException e) {
            throw new RuntimeException("Database insert failed: " + e.getMessage(), e);
        }
    }

    static int count(String sql, Object... params) {
        Integer n = one(sql, rs -> rs.getInt(1), params);
        return n == null ? 0 : n;
    }

    static Long getLong(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col); return rs.wasNull() ? null : v;
    }
    static LocalDateTime getTime(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col); return t == null ? null : t.toLocalDateTime();
    }
    static LocalDate getDate(ResultSet rs, String col) throws SQLException {
        Date d = rs.getDate(col); return d == null ? null : d.toLocalDate();
    }
}
