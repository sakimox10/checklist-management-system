package com.checklist.dao;

import com.checklist.model.Project;
import com.checklist.model.ProjectPriority;
import com.checklist.model.ProjectStatus;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProjectDao {

    private Project map(ResultSet rs) throws SQLException {
        Project p = new Project();
        p.setId(rs.getLong("id"));
        p.setProjectCode(rs.getString("project_code"));
        p.setProjectName(rs.getString("project_name"));
        p.setDescription(rs.getString("description"));
        p.setProjectCategory(rs.getString("project_category"));
        p.setClientName(rs.getString("client_name"));
        p.setClientContactPerson(rs.getString("client_contact_person"));
        p.setClientEmail(rs.getString("client_email"));
        p.setClientPhone(rs.getString("client_phone"));
        long cuid = rs.getLong("client_user_id");
        p.setClientUserId(rs.wasNull() ? null : cuid);
        Date sd = rs.getDate("start_date");
        Date ec = rs.getDate("expected_completion_date");
        Date dl = rs.getDate("deadline");
        p.setStartDate(sd == null ? null : sd.toLocalDate());
        p.setExpectedCompletionDate(ec == null ? null : ec.toLocalDate());
        p.setDeadline(dl == null ? null : dl.toLocalDate());
        p.setManagerId(rs.getLong("manager_id"));
        p.setManagerName(rs.getString("manager_name"));
        p.setDepartment(rs.getString("department"));
        p.setPriority(ProjectPriority.valueOf(rs.getString("priority")));
        p.setStatus(ProjectStatus.valueOf(rs.getString("status")));
        p.setArchived(rs.getBoolean("is_archived"));
        String prev = null;
        try { prev = rs.getString("previous_status"); } catch (SQLException ignored) {}
        if (prev != null && !prev.isBlank()) { try { p.setPreviousStatus(ProjectStatus.valueOf(prev)); } catch (Exception ignored) {} }
        Timestamp aa = null;
        try { aa = rs.getTimestamp("archived_at"); } catch (SQLException ignored) {}
        p.setArchivedAt(aa == null ? null : aa.toLocalDateTime());
        try { long ab = rs.getLong("archived_by"); p.setArchivedBy(rs.wasNull() ? null : ab); } catch (SQLException ignored) { p.setArchivedBy(null); }
        try { p.setArchivedByName(rs.getString("archived_by_name")); } catch (SQLException ignored) { p.setArchivedByName(null); }
        try { p.setArchiveReason(rs.getString("archive_reason")); p.setArchiveComment(rs.getString("archive_comment")); } catch (SQLException ignored) { }
        long cb = rs.getLong("created_by");
        p.setCreatedBy(rs.wasNull() ? null : cb);
        Timestamp c = rs.getTimestamp("created_at");
        Timestamp u = rs.getTimestamp("updated_at");
        p.setCreatedAt(c == null ? null : c.toLocalDateTime());
        p.setUpdatedAt(u == null ? null : u.toLocalDateTime());
        return p;
    }

    private static final String BASE_SELECT = "SELECT p.*, u.full_name AS manager_name, ab.full_name AS archived_by_name FROM projects p JOIN users u ON p.manager_id = u.id LEFT JOIN users ab ON p.archived_by = ab.id ";

    public long create(Project p) {
        String sql = "INSERT INTO projects (project_code, project_name, description, project_category, client_name, client_contact_person, client_email, client_phone, client_user_id, " +
                "start_date, expected_completion_date, deadline, manager_id, department, priority, status, is_archived, created_by) " +
                "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            int i = 1;
            ps.setString(i++, p.getProjectCode());
            ps.setString(i++, p.getProjectName());
            ps.setString(i++, p.getDescription());
            ps.setString(i++, p.getProjectCategory());
            ps.setString(i++, p.getClientName());
            ps.setString(i++, p.getClientContactPerson());
            ps.setString(i++, p.getClientEmail());
            ps.setString(i++, nullIfBlank(p.getClientPhone()));
            if (p.getClientUserId() == null) ps.setNull(i++, Types.BIGINT); else ps.setLong(i++, p.getClientUserId());
            ps.setDate(i++, Date.valueOf(p.getStartDate()));
            ps.setDate(i++, Date.valueOf(p.getExpectedCompletionDate()));
            ps.setDate(i++, Date.valueOf(p.getDeadline()));
            ps.setLong(i++, p.getManagerId());
            ps.setString(i++, p.getDepartment());
            ps.setString(i++, p.getPriority().name());
            ps.setString(i++, p.getStatus().name());
            ps.setBoolean(i++, p.isArchived());
            if (p.getCreatedBy() == null) ps.setNull(i++, Types.BIGINT); else ps.setLong(i++, p.getCreatedBy());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
            throw new RuntimeException("No project id generated");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create project: " + e.getMessage(), e);
        }
    }

    public void update(Project p) {
        String sql = "UPDATE projects SET project_name=?, description=?, project_category=?, client_name=?, client_contact_person=?, client_email=?, client_phone=?, client_user_id=?, " +
                "start_date=?, expected_completion_date=?, deadline=?, manager_id=?, department=?, priority=?, status=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, p.getProjectName());
            ps.setString(i++, p.getDescription());
            ps.setString(i++, p.getProjectCategory());
            ps.setString(i++, p.getClientName());
            ps.setString(i++, p.getClientContactPerson());
            ps.setString(i++, p.getClientEmail());
            ps.setString(i++, nullIfBlank(p.getClientPhone()));
            if (p.getClientUserId() == null) ps.setNull(i++, Types.BIGINT); else ps.setLong(i++, p.getClientUserId());
            ps.setDate(i++, Date.valueOf(p.getStartDate()));
            ps.setDate(i++, Date.valueOf(p.getExpectedCompletionDate()));
            ps.setDate(i++, Date.valueOf(p.getDeadline()));
            ps.setLong(i++, p.getManagerId());
            ps.setString(i++, p.getDepartment());
            ps.setString(i++, p.getPriority().name());
            ps.setString(i++, p.getStatus().name());
            ps.setLong(i++, p.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update project: " + e.getMessage(), e);
        }
    }

    public void updateStatus(long id, ProjectStatus status) {
        String sql = "UPDATE projects SET status=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update project status", e);
        }
    }

    public void setArchived(long id, boolean archived, ProjectStatus previousStatus, Long archivedBy) {
        setArchived(id, archived, previousStatus, archivedBy, null, null);
    }

    /** Archive (with reason and optional comment) or restore (clears them; the audit log keeps the history). */
    public void setArchived(long id, boolean archived, ProjectStatus previousStatus, Long archivedBy, String reason, String comment) {
        String sql = "UPDATE projects SET is_archived=?, previous_status=?, archived_at=IF(?, NOW(), NULL), archived_by=?, archive_reason=?, archive_comment=? WHERE id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, archived);
            if (archived) {
                ps.setString(2, previousStatus == null ? null : previousStatus.name());
                ps.setBoolean(3, true); // database clock, same as every other time column
                if (archivedBy == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, archivedBy);
            } else {
                ps.setNull(2, Types.VARCHAR);
                ps.setBoolean(3, false);
                ps.setNull(4, Types.BIGINT);
            }
            if (archived && reason != null) ps.setString(5, reason); else ps.setNull(5, Types.VARCHAR);
            if (archived && comment != null) ps.setString(6, comment); else ps.setNull(6, Types.VARCHAR);
            ps.setLong(7, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to archive project", e);
        }
    }

    public Optional<Project> findById(long id) {
        String sql = BASE_SELECT + "WHERE p.id=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find project", e);
        }
        return Optional.empty();
    }

    public boolean codeExists(String code) {
        String sql = "SELECT COUNT(*) FROM projects WHERE project_code=?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1) > 0; }
        } catch (SQLException e) { throw new RuntimeException("Failed to check project code", e); }
    }

    public String nextProjectCode() {
        int year = LocalDate.now().getYear();
        String prefix = "PRJ-" + year + "-";
        String sql = "SELECT project_code FROM projects WHERE project_code LIKE ? ORDER BY project_code DESC LIMIT 1";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                int next = 1;
                if (rs.next()) {
                    String last = rs.getString(1);
                    String num = last.substring(prefix.length());
                    try { next = Integer.parseInt(num) + 1; } catch (NumberFormatException ignored) { next = 1; }
                }
                return prefix + String.format("%04d", next);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to generate project code", e);
        }
    }

    public List<Project> search(Long managerId, String q, String status, String priority, String from, String to, String archivedFilter, String sort) {
        return searchForUser(managerId, null, null, q, status, priority, from, to, archivedFilter, sort);
    }

    public List<Project> searchForUser(Long managerId, Long clientUserId, String clientCompany, String q, String status, String priority, String from, String to, String archivedFilter, String sort) {
        return searchForUser(managerId, clientUserId, clientCompany, q, status, priority, from, to, archivedFilter, sort, null);
    }

    /** Client / company names on the projects this manager can see (all for an admin), for the filter dropdown. */
    public List<String> distinctClients(Long managerId) {
        return JdbcHelper.list("SELECT DISTINCT client_name FROM projects WHERE client_name IS NOT NULL AND client_name <> ''" + mgr(managerId) + " ORDER BY client_name",
                rs -> rs.getString(1));
    }

    public List<Project> searchForUser(Long managerId, Long clientUserId, String clientCompany, String q, String status, String priority, String from, String to, String archivedFilter, String sort, String clientName) {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (managerId != null) { sql.append(" AND p.manager_id = ?"); params.add(managerId); }
        if (clientUserId != null) {
            // access only through the explicit client account link (no company-name fallback)
            sql.append(" AND p.client_user_id = ?");
            params.add(clientUserId);
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND (p.project_name LIKE ? OR p.project_code LIKE ? OR p.client_name LIKE ?)");
            String like = "%" + q.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (status != null && !status.isBlank()) { sql.append(" AND p.status = ?"); params.add(status); }
        if (priority != null && !priority.isBlank()) { sql.append(" AND p.priority = ?"); params.add(priority); }
        if (clientName != null && !clientName.isBlank()) { sql.append(" AND p.client_name = ?"); params.add(clientName); }
        LocalDate fromDate = com.checklist.util.ValidationUtil.parseDate(from);
        LocalDate toDate = com.checklist.util.ValidationUtil.parseDate(to);
        if (fromDate != null) { sql.append(" AND p.deadline >= ?"); params.add(Date.valueOf(fromDate)); }
        if (toDate != null) { sql.append(" AND p.deadline <= ?"); params.add(Date.valueOf(toDate)); }
        if ("archived".equalsIgnoreCase(archivedFilter)) { sql.append(" AND p.is_archived = 1"); }
        else if ("all".equalsIgnoreCase(archivedFilter)) { /* no filter */ }
        else { sql.append(" AND p.is_archived = 0"); }

        if ("oldest".equals(sort)) sql.append(" ORDER BY p.created_at ASC, p.id ASC");
        else if ("deadline".equals(sort)) sql.append(" ORDER BY p.deadline ASC");
        else if ("name_asc".equals(sort)) sql.append(" ORDER BY p.project_name ASC, p.id ASC");
        else if ("name_desc".equals(sort)) sql.append(" ORDER BY p.project_name DESC, p.id DESC");
        else sql.append(" ORDER BY p.created_at DESC, p.id DESC");

        List<Project> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to search projects", e);
        }
        return out;
    }

    public int countAll(Long managerId) { return count("SELECT COUNT(*) FROM projects WHERE is_archived=0" + mgr(managerId)); }
    public int countByStatus(Long managerId, ProjectStatus status) {
        return count("SELECT COUNT(*) FROM projects WHERE is_archived=0 AND status='" + status.name() + "'" + mgr(managerId));
    }
    public int countArchived(Long managerId) { return count("SELECT COUNT(*) FROM projects WHERE is_archived=1" + mgr(managerId)); }


    public Optional<Project> findByIdForClient(long id, long clientUserId, String clientCompany) {
        String sql = BASE_SELECT + "WHERE p.id=? AND p.is_archived=0 AND p.client_user_id = ?";
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setLong(2, clientUserId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find client project", e);
        }
        return Optional.empty();
    }

    public int countAllForClient(long clientUserId, String clientCompany) {
        return countClient("SELECT COUNT(*) FROM projects p WHERE p.is_archived=0 AND p.client_user_id = ?", clientUserId, clientCompany);
    }
    public int countByStatusForClient(long clientUserId, String clientCompany, ProjectStatus status) {
        return countClient("SELECT COUNT(*) FROM projects p WHERE p.is_archived=0 AND p.status='" + status.name() + "' AND p.client_user_id = ?", clientUserId, clientCompany);
    }
    public List<Project> recentForClient(long clientUserId, String clientCompany, int limit) {
        String sql = BASE_SELECT + "WHERE p.is_archived=0 AND p.client_user_id = ? ORDER BY p.updated_at DESC LIMIT ?";
        List<Project> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, clientUserId); ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) { throw new RuntimeException("Failed to list client projects", e); }
        return out;
    }
    private int countClient(String sql, long clientUserId, String clientCompany) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, clientUserId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        } catch (SQLException e) { throw new RuntimeException("Failed count query: " + e.getMessage(), e); }
    }
    private String mgr(Long managerId) { return managerId == null ? "" : " AND manager_id=" + managerId; }

    private int count(String sql) {
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            rs.next(); return rs.getInt(1);
        } catch (SQLException e) { throw new RuntimeException("Failed count query: " + e.getMessage(), e); }
    }

    public List<Project> recent(Long managerId, int limit) {
        String sql = BASE_SELECT + "WHERE p.is_archived=0" + (managerId == null ? "" : " AND p.manager_id=?") + " ORDER BY p.created_at DESC LIMIT ?";
        return listWithOptionalManager(sql, managerId, limit);
    }

    public List<Project> recentlyUpdated(Long managerId, int limit) {
        String sql = BASE_SELECT + "WHERE p.is_archived=0" + (managerId == null ? "" : " AND p.manager_id=?") + " ORDER BY p.updated_at DESC LIMIT ?";
        return listWithOptionalManager(sql, managerId, limit);
    }

    public List<Project> upcomingDeadlines(Long managerId, int limit) {
        String sql = BASE_SELECT + "WHERE p.is_archived=0 AND p.status NOT IN ('COMPLETED','CANCELLED')" + (managerId == null ? "" : " AND p.manager_id=?") + " ORDER BY p.deadline ASC LIMIT ?";
        return listWithOptionalManager(sql, managerId, limit);
    }

    private List<Project> listWithOptionalManager(String sql, Long managerId, int limit) {
        List<Project> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            int idx = 1;
            if (managerId != null) ps.setLong(idx++, managerId);
            ps.setInt(idx, limit);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) { throw new RuntimeException("Failed to list projects", e); }
        return out;
    }

    /** Projects an employee is a member of. */
    public List<Project> forMember(long userId, boolean includeArchived) {
        String sql = BASE_SELECT + "JOIN project_members pm ON pm.project_id = p.id WHERE pm.user_id = ?" +
                (includeArchived ? "" : " AND p.is_archived = 0") + " ORDER BY p.deadline ASC";
        List<Project> out = new ArrayList<>();
        try (Connection c = DbUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        } catch (SQLException e) { throw new RuntimeException("Failed to list member projects", e); }
        return out;
    }

    private String nullIfBlank(String v) { return (v == null || v.isBlank()) ? null : v.trim(); }
}
