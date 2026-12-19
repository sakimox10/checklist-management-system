package com.checklist.dao;

import com.checklist.model.*;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;

import static com.checklist.dao.JdbcHelper.*;

public class ChecklistItemDao {

    private static final String SELECT = "SELECT i.*, p.project_code, p.project_name, p.manager_id, " +
            "a.full_name AS assignee_name, a.employee_id AS assignee_emp_id, ab.full_name AS assigned_by_name, " +
            "r.full_name AS reviewer_name, cb.full_name AS creator_name, " +
            "(SELECT COUNT(*) FROM checklist_documents d WHERE d.item_id = i.id) AS doc_count, " +
            "(SELECT GROUP_CONCAT(CONCAT(x.user_id, CHAR(31 USING utf8mb4), u2.full_name) ORDER BY x.assigned_at, u2.full_name SEPARATOR '\\n') " +
            "   FROM checklist_item_assignees x JOIN users u2 ON u2.id = x.user_id WHERE x.item_id = i.id) AS assignee_list, " +
            "(SELECT CONCAT(f.decision, CHAR(31 USING utf8mb4), f.version_no, CHAR(31 USING utf8mb4), d2.current_version, CHAR(31 USING utf8mb4), d2.title, CHAR(31 USING utf8mb4), COALESCE(f.comment, '')) " +
            "   FROM client_document_feedback f JOIN checklist_documents d2 ON d2.id = f.document_id " +
            "   WHERE d2.item_id = i.id ORDER BY f.created_at DESC, f.id DESC LIMIT 1) AS client_feedback " +
            "FROM project_checklist_items i JOIN projects p ON p.id = i.project_id " +
            "LEFT JOIN users a ON a.id = i.assigned_to LEFT JOIN users ab ON ab.id = i.assigned_by " +
            "LEFT JOIN users r ON r.id = i.reviewed_by LEFT JOIN users cb ON cb.id = i.created_by ";

    private ChecklistItem map(ResultSet rs) throws SQLException {
        ChecklistItem i = new ChecklistItem();
        i.setId(rs.getLong("id"));
        i.setProjectId(rs.getLong("project_id"));
        i.setProjectCode(rs.getString("project_code"));
        i.setProjectName(rs.getString("project_name"));
        i.setManagerId(getLong(rs, "manager_id"));
        i.setTemplateId(getLong(rs, "template_id"));
        i.setTemplateItemId(getLong(rs, "template_item_id"));
        i.setSection(rs.getString("section"));
        i.setTitle(rs.getString("title"));
        i.setDescription(rs.getString("description"));
        i.setEvidenceRequired(rs.getBoolean("evidence_required"));
        i.setEvidenceNotes(rs.getString("evidence_notes"));
        i.setPriority(ProjectPriority.valueOf(rs.getString("priority")));
        i.setDueDate(getDate(rs, "due_date"));
        i.setStatus(ChecklistStatus.valueOf(rs.getString("status")));
        i.setAssignedTo(getLong(rs, "assigned_to"));
        i.setAssignedToName(rs.getString("assignee_name"));
        i.setAssignedToEmployeeId(rs.getString("assignee_emp_id"));
        i.setAssignedBy(getLong(rs, "assigned_by"));
        i.setAssignedByName(rs.getString("assigned_by_name"));
        i.setAssignedAt(getTime(rs, "assigned_at"));
        i.setAllocationMode(rs.getString("allocation_mode"));
        i.setSubmittedAt(getTime(rs, "submitted_at"));
        i.setReviewedBy(getLong(rs, "reviewed_by"));
        i.setReviewedByName(rs.getString("reviewer_name"));
        i.setReviewedAt(getTime(rs, "reviewed_at"));
        i.setNaReason(rs.getString("na_reason"));
        i.setClientVisible(rs.getBoolean("client_visible"));
        i.setNeedsNewVersion(rs.getBoolean("needs_new_version"));
        i.setSortOrder(rs.getInt("sort_order"));
        i.setCreatedBy(getLong(rs, "created_by"));
        i.setCreatedByName(rs.getString("creator_name"));
        i.setCreatedAt(getTime(rs, "created_at"));
        i.setUpdatedAt(getTime(rs, "updated_at"));
        i.setDocumentCount(rs.getInt("doc_count"));
        String al = rs.getString("assignee_list");
        if (al != null && !al.isEmpty()) {
            for (String part : al.split("\n")) {
                int k = part.indexOf('\u001f');
                if (k < 0) continue;
                i.addAssignee(Long.parseLong(part.substring(0, k)), part.substring(k + 1));
            }
        } else if (i.getAssignedTo() != null) {
            i.addAssignee(i.getAssignedTo(), i.getAssignedToName());
        }
        String cf = rs.getString("client_feedback");
        if (cf != null) {
            String[] f = cf.split("\u001f", 5);
            if (f.length == 5) {
                i.setClientDecision(f[0]);
                i.setClientDecisionStale(Integer.parseInt(f[1]) < Integer.parseInt(f[2]));
                i.setClientDecisionDoc(f[3]);
                i.setClientComment(f[4].isEmpty() ? null : f[4]);
            }
        }
        return i;
    }

    public ChecklistItem findById(long id) { return one(SELECT + "WHERE i.id = ?", this::map, id); }

    public List<ChecklistItem> forProject(long projectId) {
        return list(SELECT + "WHERE i.project_id = ? ORDER BY i.sort_order, i.id", this::map, projectId);
    }

    /** Items a client may see: client-visible, not Not Applicable. */
    public List<ChecklistItem> forClient(long projectId) {
        return list(SELECT + "WHERE i.project_id = ? AND i.client_visible = 1 AND i.status <> 'NOT_APPLICABLE' ORDER BY i.sort_order, i.id", this::map, projectId);
    }

    /** Items this employee holds, alone or together with others. */
    public List<ChecklistItem> assignedTo(long userId) {
        return list(SELECT + "WHERE EXISTS (SELECT 1 FROM checklist_item_assignees x WHERE x.item_id = i.id AND x.user_id = ?) " +
                "AND p.is_archived = 0 ORDER BY (i.due_date IS NULL), i.due_date, i.id", this::map, userId);
    }

    public boolean isAssignee(long itemId, long userId) {
        return count("SELECT COUNT(*) FROM checklist_item_assignees WHERE item_id=? AND user_id=?", itemId, userId) > 0;
    }

    /** Open, unassigned items on non-archived projects the employee is a member of. */
    public List<ChecklistItem> availableFor(long userId) {
        return list(SELECT + "JOIN project_members pm ON pm.project_id = i.project_id AND pm.user_id = ? " +
                "WHERE i.status = 'OPEN' AND i.assigned_to IS NULL AND p.is_archived = 0 ORDER BY (i.due_date IS NULL), i.due_date, i.sort_order", this::map, userId);
    }

    /** Submitted / under-review items on the manager's projects (all projects for admin when managerId is null). */
    public List<ChecklistItem> reviewQueue(Long managerId) {
        return list(SELECT + "WHERE i.status IN ('SUBMITTED','UNDER_REVIEW') AND p.is_archived = 0" +
                (managerId == null ? "" : " AND p.manager_id = " + managerId.longValue()) +
                " ORDER BY i.submitted_at, i.id", this::map);
    }

    public int nextSortOrder(long projectId) {
        return count("SELECT COALESCE(MAX(sort_order),0)+1 FROM project_checklist_items WHERE project_id=?", projectId);
    }

    public long create(ChecklistItem i) {
        return insert("INSERT INTO project_checklist_items (project_id, template_id, template_item_id, section, title, description, evidence_required, " +
                        "evidence_notes, priority, due_date, status, client_visible, sort_order, created_by) VALUES (?,?,?,?,?,?,?,?,?,?, 'OPEN', ?,?,?)",
                i.getProjectId(), i.getTemplateId(), i.getTemplateItemId(), i.getSection(), i.getTitle(), i.getDescription(),
                i.isEvidenceRequired(), i.getEvidenceNotes(), i.getPriority(), i.getDueDate(), i.isClientVisible(), i.getSortOrder(), i.getCreatedBy());
    }

    /** Copies the template's active steps into the project in one transaction. Returns the number of items added. */
    public int applyTemplate(long projectId, ChecklistTemplate t, LocalDate defaultDue, long actorId) {
        String sql = "INSERT INTO project_checklist_items (project_id, template_id, template_item_id, section, title, description, evidence_required, " +
                "evidence_notes, priority, due_date, status, client_visible, sort_order, created_by) VALUES (?,?,?,?,?,?,?,?,?,?, 'OPEN', 1, ?, ?)";
        int order = nextSortOrder(projectId);
        int n = 0;
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (TemplateSection s : t.getSections()) {
                    for (TemplateItem ti : s.getItems()) {
                        if (!ti.isActive()) continue;
                        bind(ps, projectId, t.getId(), ti.getId(), s.getName(), ti.getTitle(), ti.getDescription(), ti.isEvidenceRequired(),
                                ti.getEvidenceNotes(), ti.getPriority(), defaultDue, order++, actorId);
                        ps.addBatch();
                        n++;
                    }
                }
                ps.executeBatch();
                c.commit();
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to apply template: " + e.getMessage(), e);
        }
        return n;
    }

    public boolean templateApplied(long projectId, long templateId) {
        return count("SELECT COUNT(*) FROM project_checklist_items WHERE project_id=? AND template_id=?", projectId, templateId) > 0;
    }

    public void updateDetails(long id, String section, String title, String description, ProjectPriority priority, LocalDate due,
                              boolean evidenceRequired, String evidenceNotes, boolean clientVisible) {
        JdbcHelper.update("UPDATE project_checklist_items SET section=?, title=?, description=?, priority=?, due_date=?, evidence_required=?, evidence_notes=?, client_visible=? WHERE id=?",
                section, title, description, priority, due, evidenceRequired, evidenceNotes, clientVisible, id);
    }

    // ---- allocation (all conditional so two people cannot win the same item) ----

    /** Atomic self-selection: succeeds only if nobody holds the item and it is still Open. */
    public boolean claim(long itemId, long userId) {
        boolean won = JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=?, assigned_by=?, assigned_at=NOW(), allocation_mode='SELF', status='ASSIGNED' " +
                "WHERE id=? AND assigned_to IS NULL AND status='OPEN'", userId, userId, itemId) == 1;
        if (won) {
            JdbcHelper.update("DELETE FROM checklist_item_assignees WHERE item_id=?", itemId);
            JdbcHelper.update("INSERT IGNORE INTO checklist_item_assignees (item_id, user_id, assigned_by) VALUES (?,?,?)", itemId, userId, userId);
        }
        return won;
    }

    /**
     * Manager sets the full list of people on an item, in one transaction. The item row is locked first and must
     * still be in expectedStatus, so two managers (or a manager and a self-claim) can't overwrite each other.
     * An empty list returns the item to Open. assigned_to keeps one "first" holder for older screens and reports.
     */
    public boolean setAssignees(long itemId, List<Long> userIds, long managerId, ChecklistStatus expectedStatus, ChecklistStatus newStatus) {
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                String current;
                Long primary;
                try (PreparedStatement ps = c.prepareStatement("SELECT status, assigned_to FROM project_checklist_items WHERE id=? FOR UPDATE")) {
                    ps.setLong(1, itemId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) { c.rollback(); return false; }
                        current = rs.getString(1);
                        long a = rs.getLong(2);
                        primary = rs.wasNull() ? null : a;
                    }
                }
                if (!expectedStatus.name().equals(current)) { c.rollback(); return false; }
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM checklist_item_assignees WHERE item_id=?")) { ps.setLong(1, itemId); ps.executeUpdate(); }
                if (userIds.isEmpty()) {
                    try (PreparedStatement ps = c.prepareStatement("UPDATE project_checklist_items SET assigned_to=NULL, assigned_by=NULL, assigned_at=NULL, allocation_mode=NULL, status='OPEN' WHERE id=?")) {
                        ps.setLong(1, itemId); ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = c.prepareStatement("INSERT INTO checklist_item_assignees (item_id, user_id, assigned_by) VALUES (?,?,?)")) {
                        for (Long uid : userIds) { ps.setLong(1, itemId); ps.setLong(2, uid); ps.setLong(3, managerId); ps.addBatch(); }
                        ps.executeBatch();
                    }
                    long first = primary != null && userIds.contains(primary) ? primary : userIds.get(0);
                    try (PreparedStatement ps = c.prepareStatement("UPDATE project_checklist_items SET assigned_to=?, assigned_by=?, assigned_at=NOW(), allocation_mode='MANAGER', status=? WHERE id=?")) {
                        ps.setLong(1, first); ps.setLong(2, managerId); ps.setString(3, newStatus.name()); ps.setLong(4, itemId); ps.executeUpdate();
                    }
                }
                c.commit();
                return true;
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to assign checklist item: " + e.getMessage(), e);
        }
    }

    /** One person leaves an item they hold with others. The item stays with the rest. */
    public boolean removeAssignee(long itemId, long userId, ChecklistStatus expectedStatus) {
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("SELECT status FROM project_checklist_items WHERE id=? FOR UPDATE")) {
                    ps.setLong(1, itemId);
                    try (ResultSet rs = ps.executeQuery()) { if (!rs.next() || !expectedStatus.name().equals(rs.getString(1))) { c.rollback(); return false; } }
                }
                int n;
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM checklist_item_assignees WHERE item_id=? AND user_id=?")) {
                    ps.setLong(1, itemId); ps.setLong(2, userId); n = ps.executeUpdate();
                }
                if (n == 0) { c.rollback(); return false; }
                try (PreparedStatement ps = c.prepareStatement("UPDATE project_checklist_items SET assigned_to=(SELECT user_id FROM checklist_item_assignees WHERE item_id=? ORDER BY assigned_at LIMIT 1) WHERE id=? AND assigned_to=?")) {
                    ps.setLong(1, itemId); ps.setLong(2, itemId); ps.setLong(3, userId); ps.executeUpdate();
                }
                c.commit();
                return true;
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update checklist item: " + e.getMessage(), e);
        }
    }

    /** Manager assignment or reassignment. expectedAssignee guards against changes made in between (null = unassigned). */
    public boolean assign(long itemId, long userId, long managerId, Long expectedAssignee, ChecklistStatus expectedStatus, ChecklistStatus newStatus) {
        return JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=?, assigned_by=?, assigned_at=NOW(), allocation_mode='MANAGER', status=? " +
                        "WHERE id=? AND status=? AND " + (expectedAssignee == null ? "assigned_to IS NULL" : "assigned_to=" + expectedAssignee.longValue()),
                userId, managerId, newStatus, itemId, expectedStatus) == 1;
    }

    public boolean unassign(long itemId, long expectedAssignee, ChecklistStatus expectedStatus) {
        boolean ok = JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=NULL, assigned_by=NULL, assigned_at=NULL, allocation_mode=NULL, status='OPEN' " +
                "WHERE id=? AND assigned_to=? AND status=?", itemId, expectedAssignee, expectedStatus) == 1;
        if (ok) JdbcHelper.update("DELETE FROM checklist_item_assignees WHERE item_id=?", itemId);
        return ok;
    }

    /** Moves an item from one status to another only if it is still in the expected state (and held by the expected user). */
    public boolean transition(long itemId, ChecklistStatus from, ChecklistStatus to, Long holder, String extraSet, Object... extraParams) {
        StringBuilder sql = new StringBuilder("UPDATE project_checklist_items SET status=?");
        if (extraSet != null) sql.append(", ").append(extraSet);
        sql.append(" WHERE id=? AND status=?");
        if (holder != null) sql.append(" AND EXISTS (SELECT 1 FROM checklist_item_assignees x WHERE x.item_id = project_checklist_items.id AND x.user_id=")
                .append(holder.longValue()).append(")");
        List<Object> p = new ArrayList<>();
        p.add(to);
        p.addAll(Arrays.asList(extraParams));
        p.add(itemId); p.add(from);
        return JdbcHelper.update(sql.toString(), p.toArray()) == 1;
    }

    /** Set when changes are requested; cleared by any new upload on the item. Submit is refused while it is set. */
    public void setNeedsNewVersion(long itemId, boolean needs) {
        JdbcHelper.update("UPDATE project_checklist_items SET needs_new_version=? WHERE id=?", needs, itemId);
    }

    public void addReview(long itemId, long reviewerId, String decision, String comment) {
        insert("INSERT INTO checklist_item_reviews (item_id, reviewer_id, decision, comment) VALUES (?,?,?,?)", itemId, reviewerId, decision, comment);
    }

    public List<ItemReview> reviews(long itemId) {
        return list("SELECT r.*, u.full_name FROM checklist_item_reviews r JOIN users u ON u.id = r.reviewer_id WHERE r.item_id = ? ORDER BY r.reviewed_at DESC, r.id DESC", rs -> {
            ItemReview r = new ItemReview();
            r.setId(rs.getLong("id")); r.setItemId(rs.getLong("item_id")); r.setReviewerId(rs.getLong("reviewer_id"));
            r.setReviewerName(rs.getString("full_name")); r.setDecision(rs.getString("decision")); r.setComment(rs.getString("comment"));
            r.setReviewedAt(getTime(rs, "reviewed_at"));
            return r;
        }, itemId);
    }

    public void addComment(long itemId, long userId, String body) {
        insert("INSERT INTO checklist_item_comments (item_id, user_id, body) VALUES (?,?,?)", itemId, userId, body);
    }

    public List<ItemComment> comments(long itemId) {
        return list("SELECT c.*, u.full_name, u.role FROM checklist_item_comments c JOIN users u ON u.id = c.user_id WHERE c.item_id = ? ORDER BY c.created_at, c.id", rs -> {
            ItemComment c = new ItemComment();
            c.setId(rs.getLong("id")); c.setItemId(rs.getLong("item_id")); c.setUserId(rs.getLong("user_id"));
            c.setUserName(rs.getString("full_name")); c.setUserRole(rs.getString("role")); c.setBody(rs.getString("body"));
            c.setCreatedAt(getTime(rs, "created_at"));
            return c;
        }, itemId);
    }

    public boolean move(long projectId, long itemId, int direction) {
        return new TemplateDao().move("project_checklist_items", "project_id", projectId, itemId, direction);
    }

    /** {total, done, notApplicable, inReview, open} for progress. */
    public int[] progress(long projectId, boolean clientView) {
        String extra = clientView ? " AND client_visible = 1" : "";
        int total = count("SELECT COUNT(*) FROM project_checklist_items WHERE project_id=?" + extra, projectId);
        int done = count("SELECT COUNT(*) FROM project_checklist_items WHERE project_id=? AND status IN ('APPROVED','COMPLETED')" + extra, projectId);
        int na = count("SELECT COUNT(*) FROM project_checklist_items WHERE project_id=? AND status='NOT_APPLICABLE'" + extra, projectId);
        int review = count("SELECT COUNT(*) FROM project_checklist_items WHERE project_id=? AND status IN ('SUBMITTED','UNDER_REVIEW')" + extra, projectId);
        return new int[]{total, done, na, review, total - done - na - review};
    }

    /** Percentage of applicable items that are approved or completed. */
    public static int percent(int[] p) {
        int applicable = p[0] - p[2];
        return applicable <= 0 ? 0 : (int) Math.round(100.0 * p[1] / applicable);
    }
}
