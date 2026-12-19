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
