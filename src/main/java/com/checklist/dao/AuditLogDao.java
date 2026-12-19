package com.checklist.dao;

import com.checklist.model.AuditLog;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AuditLogDao {

    public void insert(AuditLog a) {
        String sql = "INSERT INTO audit_logs (actor_user_id, actor_name, actor_role, action, module, record_type, record_id, project_id, " +
                "previous_value, new_value, reason, result, details, ip_address) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            setLong(ps, 1, a.getActorUserId());
            ps.setString(2, cut(a.getActorName(), 160));
            ps.setString(3, a.getActorRole());
            ps.setString(4, a.getAction());
            ps.setString(5, a.getModule());
            ps.setString(6, a.getRecordType());
            setLong(ps, 7, a.getRecordId());
            setLong(ps, 8, a.getProjectId());
            ps.setString(9, cut(a.getPreviousValue(), 1000));
            ps.setString(10, cut(a.getNewValue(), 1000));
            ps.setString(11, cut(a.getReason(), 1000));
            ps.setString(12, a.getResult());
            ps.setString(13, cut(a.getDetails(), 500));
            ps.setString(14, a.getIpAddress());
            ps.executeUpdate();
        } catch (SQLException e) {
            // never break the main action because the audit write failed; report to server log
            System.err.println("[audit] failed to write audit record: " + e.getMessage());
        }
    }

    /** Filters for the Central Audit Logs page. All values optional. */
    public static class Filter {
        public String q;            // free text: user, action, project
        public String module;
        public Long actorId;
        public String role;
        public String action;
        public LocalDate from;
        public LocalDate to;
        public Long scopeManagerId; // when set, only records for this manager's projects or their own actions
        public String sort;         // newest (default), oldest, name_asc, name_desc (by user name)
    }

    private void where(Filter f, StringBuilder sql, List<Object> params) {
        sql.append(" WHERE 1=1");
        if (f.scopeManagerId != null) {
            sql.append(" AND (a.actor_user_id = ? OR a.project_id IN (SELECT id FROM projects WHERE manager_id = ?))");
            params.add(f.scopeManagerId); params.add(f.scopeManagerId);
        }
        if (f.q != null && !f.q.isBlank()) {
            String like = "%" + f.q.trim() + "%";
            sql.append(" AND (a.actor_name LIKE ? OR a.action LIKE ? OR REPLACE(a.action,'_',' ') LIKE ? OR p.project_code LIKE ? OR p.project_name LIKE ? OR a.details LIKE ?)");
            for (int i = 0; i < 6; i++) params.add(like);
        }
        if (f.module != null && !f.module.isBlank()) { sql.append(" AND a.module = ?"); params.add(f.module); }
        if (f.actorId != null) { sql.append(" AND a.actor_user_id = ?"); params.add(f.actorId); }
        if (f.role != null && !f.role.isBlank()) { sql.append(" AND a.actor_role = ?"); params.add(f.role); }
        if (f.action != null && !f.action.isBlank()) { sql.append(" AND a.action = ?"); params.add(f.action); }
        if (f.from != null) { sql.append(" AND a.created_at >= ?"); params.add(Timestamp.valueOf(f.from.atStartOfDay())); }
        if (f.to != null) { sql.append(" AND a.created_at < ?"); params.add(Timestamp.valueOf(f.to.plusDays(1).atStartOfDay())); }
    }

    public int count(Filter f) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM audit_logs a LEFT JOIN projects p ON p.id = a.project_id");
        List<Object> params = new ArrayList<>();
        where(f, sql, params);
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count audit logs", e);
        }
    }

    public List<AuditLog> page(Filter f, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT a.*, p.project_code FROM audit_logs a LEFT JOIN projects p ON p.id = a.project_id");
        List<Object> params = new ArrayList<>();
        where(f, sql, params);
        if ("oldest".equals(f.sort)) sql.append(" ORDER BY a.created_at ASC, a.id ASC");
        else if ("name_asc".equals(f.sort)) sql.append(" ORDER BY a.actor_name IS NULL, a.actor_name ASC, a.created_at DESC, a.id DESC");
        else if ("name_desc".equals(f.sort)) sql.append(" ORDER BY a.actor_name IS NULL, a.actor_name DESC, a.created_at DESC, a.id DESC");
        else sql.append(" ORDER BY a.created_at DESC, a.id DESC");
        sql.append(" LIMIT ? OFFSET ?");
        params.add(limit); params.add(offset);
        List<AuditLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load audit logs", e);
        }
        return out;
    }

    public List<String> distinctActions(Long scopeManagerId) { return distinct("action", scopeManagerId); }
    public List<String> distinctModules(Long scopeManagerId) { return distinct("module", scopeManagerId); }

    private List<String> distinct(String col, Long scopeManagerId) {
        String sql = "SELECT DISTINCT " + ("action".equals(col) ? "action" : "module") + " FROM audit_logs a" +
                (scopeManagerId != null ? " WHERE (a.actor_user_id = ? OR a.project_id IN (SELECT id FROM projects WHERE manager_id = ?))" : "") +
                " ORDER BY 1";
        List<String> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (scopeManagerId != null) { ps.setLong(1, scopeManagerId); ps.setLong(2, scopeManagerId); }
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(rs.getString(1)); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load audit filter values", e);
        }
        return out;
    }

    /** Users who appear as actors in the (scoped) audit log: {id, name}. */
    public List<String[]> distinctActors(Long scopeManagerId) {
        String sql = "SELECT a.actor_user_id, MAX(COALESCE(u.full_name, a.actor_name)) AS n FROM audit_logs a LEFT JOIN users u ON u.id = a.actor_user_id " +
                "WHERE a.actor_user_id IS NOT NULL" +
                (scopeManagerId != null ? " AND (a.actor_user_id = ? OR a.project_id IN (SELECT id FROM projects WHERE manager_id = ?))" : "") +
                " GROUP BY a.actor_user_id ORDER BY n";
        List<String[]> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (scopeManagerId != null) { ps.setLong(1, scopeManagerId); ps.setLong(2, scopeManagerId); }
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(new String[]{rs.getString(1), rs.getString(2)}); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load audit actors", e);
        }
        return out;
    }

    /** Most recent records for one affected record (used on detail pages). */
    public List<AuditLog> forRecord(String recordType, long recordId, int limit) {
        String sql = "SELECT a.*, p.project_code FROM audit_logs a LEFT JOIN projects p ON p.id = a.project_id " +
                "WHERE a.record_type = ? AND a.record_id = ? ORDER BY a.created_at DESC, a.id DESC LIMIT ?";
        List<AuditLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, recordType); ps.setLong(2, recordId); ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load audit logs", e);
        }
        return out;
    }

    private AuditLog map(ResultSet rs) throws SQLException {
        AuditLog a = new AuditLog();
        a.setId(rs.getLong("id"));
        a.setActorUserId(getLong(rs, "actor_user_id"));
        a.setActorName(rs.getString("actor_name"));
        a.setActorRole(rs.getString("actor_role"));
        a.setAction(rs.getString("action"));
        a.setModule(rs.getString("module"));
        a.setRecordType(rs.getString("record_type"));
        a.setRecordId(getLong(rs, "record_id"));
        a.setProjectId(getLong(rs, "project_id"));
        a.setProjectCode(rs.getString("project_code"));
        a.setPreviousValue(rs.getString("previous_value"));
        a.setNewValue(rs.getString("new_value"));
        a.setReason(rs.getString("reason"));
        a.setResult(rs.getString("result"));
        a.setDetails(rs.getString("details"));
        a.setIpAddress(rs.getString("ip_address"));
        Timestamp t = rs.getTimestamp("created_at");
        a.setCreatedAt(t == null ? null : t.toLocalDateTime());
        return a;
    }

    private static Long getLong(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col); return rs.wasNull() ? null : v;
    }
    private static void setLong(PreparedStatement ps, int i, Long v) throws SQLException {
        if (v == null) ps.setNull(i, Types.BIGINT); else ps.setLong(i, v);
    }
    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
    }
    private static String cut(String s, int max) { return s == null ? null : (s.length() > max ? s.substring(0, max) : s); }
}
