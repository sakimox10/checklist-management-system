package com.checklist.dao;

import com.checklist.model.UserStatusEvent;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserStatusHistoryDao {

    /** Changes is_active and writes the history row in one transaction. */
    public void changeStatus(long userId, boolean active, String reason, long performedBy) {
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("UPDATE users SET is_active=? WHERE id=?")) {
                    ps.setBoolean(1, active); ps.setLong(2, userId); ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO user_status_history (user_id, action, reason, performed_by) VALUES (?,?,?,?)")) {
                    ps.setLong(1, userId);
                    ps.setString(2, active ? "ACTIVATED" : "DEACTIVATED");
                    ps.setString(3, reason);
                    ps.setLong(4, performedBy);
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to change user status", e);
        }
    }

    public List<UserStatusEvent> forUser(long userId) {
        String sql = "SELECT h.*, u.full_name AS actor_name FROM user_status_history h JOIN users u ON u.id = h.performed_by " +
                "WHERE h.user_id = ? ORDER BY h.performed_at DESC, h.id DESC";
        List<UserStatusEvent> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserStatusEvent e = new UserStatusEvent();
                    e.setId(rs.getLong("id"));
                    e.setUserId(rs.getLong("user_id"));
                    e.setAction(rs.getString("action"));
                    e.setReason(rs.getString("reason"));
                    e.setPerformedBy(rs.getLong("performed_by"));
                    e.setPerformedByName(rs.getString("actor_name"));
                    Timestamp t = rs.getTimestamp("performed_at");
                    e.setPerformedAt(t == null ? null : t.toLocalDateTime());
                    out.add(e);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load status history", e);
        }
        return out;
    }
}
