package com.checklist.dao;

import com.checklist.model.*;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.util.List;

import static com.checklist.dao.JdbcHelper.*;

public class TemplateDao {

    private ChecklistTemplate mapTemplate(ResultSet rs) throws SQLException {
        ChecklistTemplate t = new ChecklistTemplate();
        t.setId(rs.getLong("id"));
        t.setName(rs.getString("name"));
        t.setDescription(rs.getString("description"));
        t.setCategory(rs.getString("category"));
        t.setActive(rs.getBoolean("is_active"));
        t.setCreatedBy(getLong(rs, "created_by"));
        t.setCreatedByName(rs.getString("created_by_name"));
        t.setCreatedAt(getTime(rs, "created_at"));
        t.setUpdatedAt(getTime(rs, "updated_at"));
        t.setSectionCount(rs.getInt("section_count"));
        t.setItemCount(rs.getInt("item_count"));
        t.setDeactivationReason(rs.getString("deactivation_reason"));
        t.setDeactivatedAt(getTime(rs, "deactivated_at"));
        t.setDeactivatedByName(rs.getString("deactivated_by_name"));
        return t;
    }

    private static final String SELECT = "SELECT t.*, u.full_name AS created_by_name, " +
            "(SELECT du.full_name FROM users du WHERE du.id = t.deactivated_by) AS deactivated_by_name, " +
            "(SELECT COUNT(*) FROM checklist_template_sections s WHERE s.template_id = t.id) AS section_count, " +
            "(SELECT COUNT(*) FROM checklist_template_items i WHERE i.template_id = t.id AND i.is_active = 1) AS item_count " +
            "FROM checklist_templates t LEFT JOIN users u ON u.id = t.created_by ";

    public List<ChecklistTemplate> findAll(String q, String status) { return findAll(q, status, null); }

    public List<ChecklistTemplate> findAll(String q, String status, String sort) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1");
        java.util.List<Object> p = new java.util.ArrayList<>();
        if (q != null && !q.isBlank()) { sql.append(" AND (t.name LIKE ? OR t.category LIKE ?)"); p.add("%" + q.trim() + "%"); p.add("%" + q.trim() + "%"); }
        if ("active".equals(status)) sql.append(" AND t.is_active = 1");
        if ("inactive".equals(status)) sql.append(" AND t.is_active = 0");
        if ("oldest".equals(sort)) sql.append(" ORDER BY t.created_at ASC, t.id ASC");
        else if ("name_asc".equals(sort)) sql.append(" ORDER BY t.name ASC, t.id ASC");
        else if ("name_desc".equals(sort)) sql.append(" ORDER BY t.name DESC, t.id DESC");
        else sql.append(" ORDER BY t.created_at DESC, t.id DESC");
        return list(sql.toString(), this::mapTemplate, p.toArray());
    }

    public List<ChecklistTemplate> findActive() {
        return list(SELECT + "WHERE t.is_active = 1 ORDER BY t.name", this::mapTemplate);
    }

    public ChecklistTemplate findById(long id) {
        return one(SELECT + "WHERE t.id = ?", this::mapTemplate, id);
    }

    /** Loads the template with its sections and items (inactive steps included when asked). */
    public ChecklistTemplate findFull(long id, boolean includeInactiveItems) {
        ChecklistTemplate t = findById(id);
        if (t == null) return null;
        List<TemplateSection> sections = sections(id);
        for (TemplateSection s : sections) {
            s.setItems(list(ITEM_SELECT + "WHERE section_id = ?" + (includeInactiveItems ? "" : " AND is_active = 1") +
                    " ORDER BY sort_order, id", this::mapItem, s.getId()));
        }
        t.setSections(sections);
        return t;
    }

    public List<TemplateSection> sections(long templateId) {
        return list("SELECT * FROM checklist_template_sections WHERE template_id = ? ORDER BY sort_order, id", rs -> {
            TemplateSection s = new TemplateSection();
            s.setId(rs.getLong("id")); s.setTemplateId(rs.getLong("template_id"));
            s.setName(rs.getString("name")); s.setSortOrder(rs.getInt("sort_order"));
            return s;
        }, templateId);
    }

    private static final String ITEM_SELECT = "SELECT ti.*, (SELECT du.full_name FROM users du WHERE du.id = ti.deactivated_by) AS deactivated_by_name " +
            "FROM checklist_template_items ti ";

    private TemplateItem mapItem(ResultSet rs) throws SQLException {
        TemplateItem i = new TemplateItem();
        i.setId(rs.getLong("id")); i.setTemplateId(rs.getLong("template_id")); i.setSectionId(rs.getLong("section_id"));
        i.setTitle(rs.getString("title")); i.setDescription(rs.getString("description"));
        i.setEvidenceRequired(rs.getBoolean("evidence_required")); i.setEvidenceNotes(rs.getString("evidence_notes"));
        i.setPriority(ProjectPriority.valueOf(rs.getString("priority"))); i.setSortOrder(rs.getInt("sort_order"));
        i.setActive(rs.getBoolean("is_active"));
        i.setDeactivationReason(rs.getString("deactivation_reason"));
        i.setDeactivatedAt(getTime(rs, "deactivated_at"));
        i.setDeactivatedByName(rs.getString("deactivated_by_name"));
        return i;
    }

    public TemplateItem findItem(long itemId) {
        return one(ITEM_SELECT + "WHERE id = ?", this::mapItem, itemId);
    }

    public TemplateSection findSection(long sectionId) {
        return one("SELECT * FROM checklist_template_sections WHERE id = ?", rs -> {
            TemplateSection s = new TemplateSection();
            s.setId(rs.getLong("id")); s.setTemplateId(rs.getLong("template_id"));
            s.setName(rs.getString("name")); s.setSortOrder(rs.getInt("sort_order"));
            return s;
        }, sectionId);
    }

    public boolean nameExists(String name, Long excludeId) {
        return count("SELECT COUNT(*) FROM checklist_templates WHERE LOWER(name) = LOWER(?) AND (? IS NULL OR id <> ?)", name, excludeId, excludeId) > 0;
    }

    public long create(String name, String description, String category, long createdBy) {
        return insert("INSERT INTO checklist_templates (name, description, category, is_active, created_by) VALUES (?,?,?,1,?)",
                name, description, category, createdBy);
    }

    public void update(long id, String name, String description, String category) {
        JdbcHelper.update("UPDATE checklist_templates SET name=?, description=?, category=? WHERE id=?", name, description, category, id);
    }

    public void setActive(long id, boolean active) { setActive(id, active, null, null); }

    /** Deactivating keeps who, when and why on the template; activating clears them (the audit log keeps the history). */
    public void setActive(long id, boolean active, String reason, Long by) {
        if (active) JdbcHelper.update("UPDATE checklist_templates SET is_active=1, deactivation_reason=NULL, deactivated_at=NULL, deactivated_by=NULL WHERE id=?", id);
        else JdbcHelper.update("UPDATE checklist_templates SET is_active=0, deactivation_reason=?, deactivated_at=NOW(), deactivated_by=? WHERE id=?", reason, by, id);
    }

    public long addSection(long templateId, String name) {
        int next = count("SELECT COALESCE(MAX(sort_order),0)+1 FROM checklist_template_sections WHERE template_id=?", templateId);
        long id = insert("INSERT INTO checklist_template_sections (template_id, name, sort_order) VALUES (?,?,?)", templateId, name, next);
        touch(templateId);
        return id;
    }

    public void renameSection(long sectionId, String name) {
        JdbcHelper.update("UPDATE checklist_template_sections SET name=? WHERE id=?", name, sectionId);
    }

    public long addItem(long templateId, long sectionId, String title, String description, boolean evidenceRequired,
                        String evidenceNotes, ProjectPriority priority) {
        int next = count("SELECT COALESCE(MAX(sort_order),0)+1 FROM checklist_template_items WHERE section_id=?", sectionId);
        long id = insert("INSERT INTO checklist_template_items (template_id, section_id, title, description, evidence_required, evidence_notes, priority, sort_order, is_active) " +
                "VALUES (?,?,?,?,?,?,?,?,1)", templateId, sectionId, title, description, evidenceRequired, evidenceNotes, priority, next);
        touch(templateId);
        return id;
    }

    public void updateItem(long itemId, long sectionId, String title, String description, boolean evidenceRequired, String evidenceNotes, ProjectPriority priority) {
        JdbcHelper.update("UPDATE checklist_template_items SET section_id=?, title=?, description=?, evidence_required=?, evidence_notes=?, priority=? WHERE id=?",
                sectionId, title, description, evidenceRequired, evidenceNotes, priority, itemId);
    }

    public void setItemActive(long itemId, boolean active) { setItemActive(itemId, active, null, null); }

    public void setItemActive(long itemId, boolean active, String reason, Long by) {
        if (active) JdbcHelper.update("UPDATE checklist_template_items SET is_active=1, deactivation_reason=NULL, deactivated_at=NULL, deactivated_by=NULL WHERE id=?", itemId);
        else JdbcHelper.update("UPDATE checklist_template_items SET is_active=0, deactivation_reason=?, deactivated_at=NOW(), deactivated_by=? WHERE id=?", reason, by, itemId);
    }

    public void touch(long templateId) {
        JdbcHelper.update("UPDATE checklist_templates SET updated_at = CURRENT_TIMESTAMP WHERE id=?", templateId);
    }

    /** Swaps sort order with the neighbour above (-1) or below (+1). table is a fixed internal name. */
    public boolean move(String table, String groupCol, long groupId, long id, int direction) {
        String cmp = direction < 0 ? "<" : ">";
        String ord = direction < 0 ? "DESC" : "ASC";
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                int mine;
                try (PreparedStatement ps = c.prepareStatement("SELECT sort_order FROM " + table + " WHERE id=? AND " + groupCol + "=? FOR UPDATE")) {
                    ps.setLong(1, id); ps.setLong(2, groupId);
                    try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) { c.rollback(); return false; } mine = rs.getInt(1); }
                }
                Long otherId = null; int other = 0;
                try (PreparedStatement ps = c.prepareStatement("SELECT id, sort_order FROM " + table + " WHERE " + groupCol + "=? AND (sort_order " + cmp + " ? OR (sort_order = ? AND id " + cmp + " ?)) " +
                        "ORDER BY sort_order " + ord + ", id " + ord + " LIMIT 1 FOR UPDATE")) {
                    ps.setLong(1, groupId); ps.setInt(2, mine); ps.setInt(3, mine); ps.setLong(4, id);
                    try (ResultSet rs = ps.executeQuery()) { if (rs.next()) { otherId = rs.getLong(1); other = rs.getInt(2); } }
                }
                if (otherId == null) { c.rollback(); return false; }
                if (other == mine) other = mine + (direction < 0 ? -1 : 1);
                try (PreparedStatement ps = c.prepareStatement("UPDATE " + table + " SET sort_order=? WHERE id=?")) {
                    ps.setInt(1, other); ps.setLong(2, id); ps.executeUpdate();
                    ps.setInt(1, mine); ps.setLong(2, otherId); ps.executeUpdate();
                }
                c.commit();
                return true;
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to reorder: " + e.getMessage(), e);
        }
    }
}
