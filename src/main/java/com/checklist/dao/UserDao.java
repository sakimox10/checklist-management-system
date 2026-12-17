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
        // Employees only: EMP001, EMP002, ... Never reuse (sequence table; fallback to max scan).
        String prefix = "EMP";
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                // Preferred: monotonic sequence (never reused, even after deletion)
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO id_sequences(name,next_val) VALUES('employee', 2) " +
                        "ON DUPLICATE KEY UPDATE next_val = LAST_INSERT_ID(next_val + 1)");
                     PreparedStatement sel = c.prepareStatement("SELECT LAST_INSERT_ID()")) {
                    ps.executeUpdate();
                    try (ResultSet rs = sel.executeQuery()) {
                        if (rs.next()) {
                            int n = rs.getInt(1);
                            c.commit();
                            String candidate = prefix + String.format("%03d", n);
                            // extremely defensive (should not happen): bump if somehow occupied
                            while (employeeIdExists(candidate)) { n++; candidate = prefix + String.format("%03d", n); }
                            // keep sequence ahead
                            try (Connection c2 = DbUtil.getConnection(); PreparedStatement up = c2.prepareStatement(
                                    "UPDATE id_sequences SET next_val = GREATEST(next_val, ?) WHERE name='employee'")) {
                                up.setInt(1, n + 1); up.executeUpdate();
                            } catch (Exception ignored) {}
                            return candidate;
                        }
                    }
                } catch (SQLException seqMissing) {
                    // fallback below
                }

                String sql = "SELECT employee_id FROM users WHERE employee_id REGEXP '^EMP[0-9]+$'";
                int max = 0;
                try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String last = rs.getString(1);
                        if (last == null || last.length() <= prefix.length()) continue;
                        String num = last.substring(prefix.length());
                        try { int n = Integer.parseInt(num); if (n > max) max = n; } catch (NumberFormatException ignored) { }
                    }
                }
                int next = max + 1;
                while (employeeIdExists(prefix + String.format("%03d", next))) next++;
                c.commit();
                return prefix + String.format("%03d", next);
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

        if ("name".equals(sort)) sql.append(" ORDER BY full_name ASC");
        else if ("oldest".equals(sort)) sql.append(" ORDER BY created_at ASC");
        else sql.append(" ORDER BY created_at DESC");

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
        String sql = "SELECT COUNT(*) FROM users WHERE role='" + role.name() + "'";
        return count(sql);
    }

    private int count(String sql) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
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
