package com.checklist.dao;

import com.checklist.model.User;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Employees who are members of a project (project_members). */
public class ProjectMemberDao {
    private final UserDao userDao = new UserDao();

    public boolean isMember(long projectId, long userId) {
        try (Connection c = DbUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM project_members WHERE project_id=? AND user_id=?")) {
            ps.setLong(1, projectId); ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check project membership", e);
        }
    }

    /** Returns true when a row was added (false if already a member). */
    public boolean add(long projectId, long userId, long addedBy) {
        try (Connection c = DbUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO project_members (project_id, user_id, added_by) VALUES (?,?,?)")) {
            ps.setLong(1, projectId); ps.setLong(2, userId); ps.setLong(3, addedBy);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to add project member", e);
        }
    }

    public boolean remove(long projectId, long userId) {
        try (Connection c = DbUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM project_members WHERE project_id=? AND user_id=?")) {
            ps.setLong(1, projectId); ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to remove project member", e);
        }
    }

    public List<User> members(long projectId) {
        return users("SELECT u.* FROM project_members pm JOIN users u ON u.id = pm.user_id WHERE pm.project_id = ? ORDER BY u.full_name", projectId);
    }

    /** Active employees who are not yet members of the project. */
    public List<User> eligible(long projectId) {
        return users("SELECT u.* FROM users u WHERE u.role='EMPLOYEE' AND u.is_active=1 AND u.id NOT IN " +
                "(SELECT user_id FROM project_members WHERE project_id = ?) ORDER BY u.full_name", projectId);
    }

    /** Every active employee, for the "Add to team" popup (people already on the team are shown but locked). */
    public List<User> activeEmployees() {
        List<User> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT u.* FROM users u WHERE u.role='EMPLOYEE' AND u.is_active=1 ORDER BY u.full_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { User u = userDao.mapRow(rs); u.setPasswordHash(null); out.add(u); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list employees", e);
        }
        return out;
    }

    /** Checklist items the user still holds on this project (not approved, completed or not applicable). */
    public int openItemsHeld(long projectId, long userId) {
        String sql = "SELECT COUNT(*) FROM project_checklist_items WHERE project_id=? AND assigned_to=? " +
                "AND status NOT IN ('APPROVED','COMPLETED','NOT_APPLICABLE')";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, projectId); ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count held items", e);
        }
    }

    /** What each active employee is already doing: their other active projects and how many open items they hold. */
    public static class Load {
        public final java.util.List<String> projects = new java.util.ArrayList<>();
        public int openItems;
        public java.util.List<String> getProjects() { return projects; }
        public int getOpenItems() { return openItems; }
        public int getProjectCount() { return projects.size(); }
        public String getProjectsText() { return String.join(", ", projects); }
    }

    /** Workload of every active employee, leaving out the project being edited (null for a new project). */
    public java.util.Map<Long, Load> workload(Long excludeProjectId) {
        java.util.Map<Long, Load> out = new java.util.HashMap<>();
        long ex = excludeProjectId == null ? -1 : excludeProjectId;
        String p = "SELECT pm.user_id, p.project_code, p.project_name FROM project_members pm JOIN projects p ON p.id = pm.project_id " +
                "JOIN users u ON u.id = pm.user_id WHERE u.role='EMPLOYEE' AND u.is_active=1 AND p.is_archived=0 " +
                "AND p.status NOT IN ('COMPLETED','CANCELLED') AND p.id <> ? ORDER BY p.project_name";
        String i = "SELECT a.user_id, COUNT(*) FROM checklist_item_assignees a JOIN project_checklist_items i ON i.id = a.item_id " +
                "JOIN projects p ON p.id = i.project_id WHERE p.is_archived=0 AND p.id <> ? " +
                "AND i.status NOT IN ('APPROVED','COMPLETED','NOT_APPLICABLE') GROUP BY a.user_id";
        try (Connection c = DbUtil.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(p)) {
                ps.setLong(1, ex);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) out.computeIfAbsent(rs.getLong(1), k -> new Load()).projects.add(rs.getString(3));
                }
            }
            try (PreparedStatement ps = c.prepareStatement(i)) {
                ps.setLong(1, ex);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) out.computeIfAbsent(rs.getLong(1), k -> new Load()).openItems = rs.getInt(2);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to read employee workload", e);
        }
        return out;
    }

    private List<User> users(String sql, long projectId) {
        List<User> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { User u = userDao.mapRow(rs); u.setPasswordHash(null); out.add(u); }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to list project members", e);
        }
        return out;
    }
}
