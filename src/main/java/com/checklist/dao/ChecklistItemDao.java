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
            "(SELECT COUNT(*) FROM checklist_documents d WHERE d.item_id = i.id) AS doc_count " +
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
        i.setSortOrder(rs.getInt("sort_order"));
        i.setCreatedBy(getLong(rs, "created_by"));
        i.setCreatedByName(rs.getString("creator_name"));
        i.setCreatedAt(getTime(rs, "created_at"));
        i.setUpdatedAt(getTime(rs, "updated_at"));
        i.setDocumentCount(rs.getInt("doc_count"));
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

    public List<ChecklistItem> assignedTo(long userId) {
        return list(SELECT + "WHERE i.assigned_to = ? AND p.is_archived = 0 ORDER BY (i.due_date IS NULL), i.due_date, i.id", this::map, userId);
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
        return JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=?, assigned_by=?, assigned_at=NOW(), allocation_mode='SELF', status='ASSIGNED' " +
                "WHERE id=? AND assigned_to IS NULL AND status='OPEN'", userId, userId, itemId) == 1;
    }

    /** Manager assignment or reassignment. expectedAssignee guards against changes made in between (null = unassigned). */
    public boolean assign(long itemId, long userId, long managerId, Long expectedAssignee, ChecklistStatus expectedStatus, ChecklistStatus newStatus) {
        return JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=?, assigned_by=?, assigned_at=NOW(), allocation_mode='MANAGER', status=? " +
                        "WHERE id=? AND status=? AND " + (expectedAssignee == null ? "assigned_to IS NULL" : "assigned_to=" + expectedAssignee.longValue()),
                userId, managerId, newStatus, itemId, expectedStatus) == 1;
    }

    public boolean unassign(long itemId, long expectedAssignee, ChecklistStatus expectedStatus) {
        return JdbcHelper.update("UPDATE project_checklist_items SET assigned_to=NULL, assigned_by=NULL, assigned_at=NULL, allocation_mode=NULL, status='OPEN' " +
                "WHERE id=? AND assigned_to=? AND status=?", itemId, expectedAssignee, expectedStatus) == 1;
    }

    /** Moves an item from one status to another only if it is still in the expected state (and held by the expected user). */
    public boolean transition(long itemId, ChecklistStatus from, ChecklistStatus to, Long holder, String extraSet, Object... extraParams) {
        StringBuilder sql = new StringBuilder("UPDATE project_checklist_items SET status=?");
        if (extraSet != null) sql.append(", ").append(extraSet);
        sql.append(" WHERE id=? AND status=?");
        if (holder != null) sql.append(" AND assigned_to=").append(holder.longValue());
        List<Object> p = new ArrayList<>();
        p.add(to);
        p.addAll(Arrays.asList(extraParams));
        p.add(itemId); p.add(from);
        return JdbcHelper.update(sql.toString(), p.toArray()) == 1;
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
