package com.checklist.dao;

import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UserDao {

    public User mapRow(ResultSet rs) throws SQLException { return map(rs); }

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setEmployeeId(rs.getString("employee_id"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPhone(rs.getString("phone"));
        u.setDepartment(rs.getString("department"));
        u.setDesignation(rs.getString("designation"));
        try { u.setCompanyName(rs.getString("company_name")); } catch (SQLException ignored) { u.setCompanyName(null); }
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setActive(rs.getBoolean("is_active"));
        Timestamp c = rs.getTimestamp("created_at");
        Timestamp up = rs.getTimestamp("updated_at");
        u.setCreatedAt(c == null ? null : c.toLocalDateTime());
        u.setUpdatedAt(up == null ? null : up.toLocalDateTime());
        return u;
    }

    public Optional<User> findByEmail(String email) {
        String sql = "SELECT * FROM users WHERE email = ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find user by email", e);
        }
        return Optional.empty();
    }

    public Optional<User> findById(long id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find user by id", e);
        }
        return Optional.empty();
    }

    public boolean emailExists(String email, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM users WHERE email = ? " + (excludeId != null ? "AND id <> ?" : "");
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            if (excludeId != null) ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check email", e);
        }
    }

    public long create(User u) {
        String sql = "INSERT INTO users (employee_id, full_name, email, phone, department, designation, company_name, password_hash, role, is_active) VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nullIfBlank(u.getEmployeeId()));
            ps.setString(2, u.getFullName());
            ps.setString(3, u.getEmail());
            ps.setString(4, nullIfBlank(u.getPhone()));
            ps.setString(5, u.getDepartment());
            ps.setString(6, u.getDesignation());
            ps.setString(7, nullIfBlank(u.getCompanyName()));
            ps.setString(8, u.getPasswordHash());
            ps.setString(9, u.getRole().name());
            ps.setBoolean(10, u.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
            throw new RuntimeException("No user id generated");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create user: " + e.getMessage(), e);
        }
    }

    public void update(User u) {
        String sql = "UPDATE users SET employee_id=?, full_name=?, email=?, phone=?, department=?, designation=?, company_name=?, role=?, is_active=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, nullIfBlank(u.getEmployeeId()));
            ps.setString(2, u.getFullName());
            ps.setString(3, u.getEmail());
            ps.setString(4, nullIfBlank(u.getPhone()));
            ps.setString(5, u.getDepartment());
            ps.setString(6, u.getDesignation());
            ps.setString(7, nullIfBlank(u.getCompanyName()));
            ps.setString(8, u.getRole().name());
            ps.setBoolean(9, u.isActive());
            ps.setLong(10, u.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update user: " + e.getMessage(), e);
        }
    }

    public void updateStatus(long id, boolean active) {
        String sql = "UPDATE users SET is_active=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update user status", e);
        }
    }

    public void updatePasswordHash(long userId, String passwordHash) {
        String sql = "UPDATE users SET password_hash=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update password", e);
        }
    }

    public void saveRecoveryCode(long userId, String codeHash, java.time.LocalDateTime expiresAt) {
        String sql = "UPDATE users SET recovery_code_hash=?, recovery_code_expires_at=?, recovery_code_generated_at=NOW() WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, codeHash);
            ps.setTimestamp(2, Timestamp.valueOf(expiresAt));
            ps.setLong(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save recovery code", e);
        }
    }

    public void clearRecoveryCode(long userId) {
        String sql = "UPDATE users SET recovery_code_hash=NULL, recovery_code_expires_at=NULL, recovery_code_generated_at=NULL WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to clear recovery code", e);
        }
    }

    public static class RecoveryRecord {
        public final long userId;
        public final String email;
        public final String codeHash;
        public final java.time.LocalDateTime expiresAt;
        public final boolean active;
        public RecoveryRecord(long userId, String email, String codeHash, java.time.LocalDateTime expiresAt, boolean active) {
            this.userId = userId; this.email = email; this.codeHash = codeHash; this.expiresAt = expiresAt; this.active = active;
        }
    }

    public Optional<RecoveryRecord> findRecoveryByEmail(String email) {
        String sql = "SELECT id, email, recovery_code_hash, recovery_code_expires_at, is_active FROM users WHERE email = ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp ex = rs.getTimestamp("recovery_code_expires_at");
                    return Optional.of(new RecoveryRecord(
                            rs.getLong("id"),
                            rs.getString("email"),
                            rs.getString("recovery_code_hash"),
                            ex == null ? null : ex.toLocalDateTime(),
                            rs.getBoolean("is_active")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find recovery record", e);
        }
        return Optional.empty();
    }

    public String nextEmployeeId() {
        // Employees only: EMP001, EMP002, ... id_sequences.next_val is the next number to hand out.
        // SELECT ... FOR UPDATE locks the row so two admins saving at once cannot get the same number.
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                int n;
                try (PreparedStatement sel = c.prepareStatement("SELECT next_val FROM id_sequences WHERE name='employee' FOR UPDATE");
                     ResultSet rs = sel.executeQuery()) {
                    n = rs.next() ? rs.getInt(1) : maxEmployeeNumber(c) + 1;
                }
                while (employeeIdTaken(String.format("EMP%03d", n), null)) n++; // never reuse an ID, even a retired one
                try (PreparedStatement up = c.prepareStatement(
                        "INSERT INTO id_sequences(name, next_val) VALUES('employee', ?) ON DUPLICATE KEY UPDATE next_val = VALUES(next_val)")) {
                    up.setInt(1, n + 1);
                    up.executeUpdate();
                }
                c.commit();
                return String.format("EMP%03d", n);
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to generate employee ID", e);
        }
    }

    private int maxEmployeeNumber(Connection c) throws SQLException {
        int max = 0;
        try (PreparedStatement ps = c.prepareStatement("SELECT employee_id FROM users WHERE employee_id REGEXP '^EMP[0-9]+$'");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                try { max = Math.max(max, Integer.parseInt(rs.getString(1).substring(3))); } catch (NumberFormatException ignored) { }
            }
        }
        return max;
    }

    /** True when the ID belongs to another user now, or was ever issued to another user (IDs are never reused). */
    public boolean employeeIdTaken(String employeeId, Long excludeUserId) {
        String sql = "SELECT (SELECT COUNT(*) FROM users WHERE employee_id = ? AND (? IS NULL OR id <> ?)) + " +
                "(SELECT COUNT(*) FROM employee_id_registry WHERE employee_id = ? AND (? IS NULL OR user_id <> ?))";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            setNullableLong(ps, 2, excludeUserId); setNullableLong(ps, 3, excludeUserId);
            ps.setString(4, employeeId);
            setNullableLong(ps, 5, excludeUserId); setNullableLong(ps, 6, excludeUserId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1) > 0; }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check employee ID", e);
        }
    }

    /** Records an issued Employee ID and keeps the sequence ahead of any manually entered number. */
    public void registerEmployeeId(String employeeId, long userId) {
        try (Connection c = DbUtil.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO employee_id_registry (employee_id, user_id) VALUES (?,?)")) {
                ps.setString(1, employeeId); ps.setLong(2, userId); ps.executeUpdate();
            }
            if (employeeId.matches("^EMP\\d+$")) {
                int n = Integer.parseInt(employeeId.substring(3));
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO id_sequences(name, next_val) VALUES('employee', ?) ON DUPLICATE KEY UPDATE next_val = GREATEST(next_val, VALUES(next_val))")) {
                    ps.setInt(1, n + 1); ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to register employee ID", e);
        }
    }

    public void retireEmployeeId(String employeeId) {
        if (employeeId == null) return;
        try (Connection c = DbUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE employee_id_registry SET retired_at = NOW() WHERE employee_id = ? AND retired_at IS NULL")) {
            ps.setString(1, employeeId); ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to retire employee ID", e);
        }
    }

    /** Admin edit: only the permitted fields. Name, email and role are never changed here. */
    public void updateEditableFields(long id, String phone, String department, String designation, String companyName, String employeeId) {
        String sql = "UPDATE users SET phone=?, department=?, designation=?, company_name=?, employee_id=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, nullIfBlank(phone));
            ps.setString(2, department);
            ps.setString(3, designation);
            ps.setString(4, nullIfBlank(companyName));
            ps.setString(5, nullIfBlank(employeeId));
            ps.setLong(6, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) throw new DuplicateEmployeeIdException();
            throw new RuntimeException("Failed to update user: " + e.getMessage(), e);
        }
    }

    public static class DuplicateEmployeeIdException extends RuntimeException {
        public DuplicateEmployeeIdException() { super("duplicate employee id"); }
    }

    public List<User> findActiveByRole(Role role) {
        List<User> out = new ArrayList<>();
        String sql = "SELECT * FROM users WHERE role=? AND is_active=1 ORDER BY full_name";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list users by role", e);
        }
        return out;
    }

    private static void setNullableLong(PreparedStatement ps, int i, Long v) throws SQLException {
        if (v == null) ps.setNull(i, Types.BIGINT); else ps.setLong(i, v);
    }

    public boolean employeeIdExists(String employeeId) {
        String sql = "SELECT COUNT(*) FROM users WHERE employee_id = ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1) > 0; }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check employee ID", e);
        }
    }

    public List<User> findAll(String q, String role, String status, String sort) {
        StringBuilder sql = new StringBuilder("SELECT * FROM users WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            sql.append(" AND (full_name LIKE ? OR email LIKE ? OR department LIKE ? OR designation LIKE ? OR company_name LIKE ? OR CAST(id AS CHAR) LIKE ?)");
            String like = "%" + q.trim() + "%";
            for (int i = 0; i < 6; i++) params.add(like);
        }
        if (role != null && !role.isBlank()) { sql.append(" AND role = ?"); params.add(role); }
        if ("active".equalsIgnoreCase(status)) { sql.append(" AND is_active = 1"); }
        else if ("inactive".equalsIgnoreCase(status)) { sql.append(" AND is_active = 0"); }

        if ("name".equals(sort) || "name_asc".equals(sort)) sql.append(" ORDER BY full_name ASC, id ASC");
        else if ("name_desc".equals(sort)) sql.append(" ORDER BY full_name DESC, id DESC");
        else if ("oldest".equals(sort)) sql.append(" ORDER BY created_at ASC, id ASC");
        else sql.append(" ORDER BY created_at DESC, id DESC");

        List<User> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list users", e);
        }
        return out;
    }

    public List<User> findManagers() {
        List<User> out = new ArrayList<>();
        String sql = "SELECT * FROM users WHERE role='MANAGER' AND is_active=1 ORDER BY full_name";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(map(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list managers", e);
        }
        return out;
    }

    public int countAll() { return count("SELECT COUNT(*) FROM users"); }
    public int countActive() { return count("SELECT COUNT(*) FROM users WHERE is_active=1"); }
    public int countInactive() { return count("SELECT COUNT(*) FROM users WHERE is_active=0"); }
    public int countByRole(Role role) {
        return count("SELECT COUNT(*) FROM users WHERE role=?", role.name());
    }
    public int countActiveByRole(Role role) {
        return count("SELECT COUNT(*) FROM users WHERE role=? AND is_active=1", role.name());
    }

    private int count(String sql, Object... params) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed count query", e);
        }
    }

    public List<User> recent(int limit) {
        List<User> out = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY created_at DESC LIMIT ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load recent users", e);
        }
        return out;
    }

    private String nullIfBlank(String v) { return (v == null || v.isBlank()) ? null : v.trim(); }
}
