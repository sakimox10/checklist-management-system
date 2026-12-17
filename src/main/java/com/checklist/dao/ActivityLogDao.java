package com.checklist.dao;

import com.checklist.model.ActivityLog;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ActivityLogDao {

    public void log(Long userId, String action, String entityType, Long entityId, String description) {
        String sql = "INSERT INTO activity_logs (user_id, action, entity_type, entity_id, description) VALUES (?,?,?,?,?)";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (userId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, userId);
            ps.setString(2, action);
            ps.setString(3, entityType);
            if (entityId == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, entityId);
            ps.setString(5, description);
            ps.executeUpdate();
        } catch (SQLException e) {
            // do not break primary flow on logging failure; print to server log
            e.printStackTrace();
        }
    }

    private ActivityLog map(ResultSet rs) throws SQLException {
        ActivityLog a = new ActivityLog();
        a.setId(rs.getLong("id"));
        long uid = rs.getLong("user_id");
        a.setUserId(rs.wasNull() ? null : uid);
        a.setActorName(rs.getString("actor_name"));
        a.setAction(rs.getString("action"));
        a.setEntityType(rs.getString("entity_type"));
        long eid = rs.getLong("entity_id");
        a.setEntityId(rs.wasNull() ? null : eid);
        a.setDescription(rs.getString("description"));
        Timestamp t = rs.getTimestamp("created_at");
        a.setCreatedAt(t == null ? null : t.toLocalDateTime());
        return a;
    }

    public List<ActivityLog> recent(int limit) {
        String sql = "SELECT a.*, u.full_name AS actor_name FROM activity_logs a LEFT JOIN users u ON a.user_id=u.id ORDER BY a.created_at DESC LIMIT ?";
        return query(sql, limit);
    }

    public List<ActivityLog> recentForEntity(String entityType, Long entityId, int limit) {
        String sql = "SELECT a.*, u.full_name AS actor_name FROM activity_logs a LEFT JOIN users u ON a.user_id=u.id WHERE a.entity_type=? AND a.entity_id=? ORDER BY a.created_at DESC LIMIT ?";
        List<ActivityLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, entityType);
            ps.setLong(2, entityId);
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load activity logs", e);
        }
        return out;
    }

    public List<ActivityLog> recentForUserActions(String entityType, int limit) {
        String sql = "SELECT a.*, u.full_name AS actor_name FROM activity_logs a LEFT JOIN users u ON a.user_id=u.id WHERE a.entity_type=? ORDER BY a.created_at DESC LIMIT ?";
        List<ActivityLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, entityType);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load activity logs", e);
        }
        return out;
    }

    public List<ActivityLog> recentForManagerProjects(long managerId, int limit) {
        String sql = "SELECT a.*, u.full_name AS actor_name FROM activity_logs a LEFT JOIN users u ON a.user_id=u.id " +
                "JOIN projects p ON a.entity_type='PROJECT' AND a.entity_id=p.id WHERE p.manager_id=? ORDER BY a.created_at DESC LIMIT ?";
        List<ActivityLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, managerId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load activity logs", e);
        }
        return out;
    }

    private List<ActivityLog> query(String sql, int limit) {
        List<ActivityLog> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load activity logs", e);
        }
        return out;
    }
}
