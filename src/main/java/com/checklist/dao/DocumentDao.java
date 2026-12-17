package com.checklist.dao;

import com.checklist.model.ChecklistDocument;
import com.checklist.model.DocumentVersion;
import com.checklist.util.DbUtil;

import java.sql.*;
import java.util.List;

import static com.checklist.dao.JdbcHelper.*;

/** Document metadata and versions. File bytes live outside the web app; see DocumentService. */
public class DocumentDao {

    private static final String DOC_SELECT = "SELECT d.*, u.full_name AS creator_name, i.title AS item_title, p.project_code, p.project_name " +
            "FROM checklist_documents d JOIN users u ON u.id = d.created_by JOIN project_checklist_items i ON i.id = d.item_id " +
            "JOIN projects p ON p.id = d.project_id ";

    private static final String VER_SELECT = "SELECT v.*, u.full_name AS uploader_name, d.title AS doc_title, d.item_id, d.project_id, d.current_version, " +
            "i.title AS item_title, p.project_code FROM checklist_document_versions v JOIN checklist_documents d ON d.id = v.document_id " +
            "JOIN users u ON u.id = v.uploaded_by JOIN project_checklist_items i ON i.id = d.item_id JOIN projects p ON p.id = d.project_id ";

    private ChecklistDocument mapDoc(ResultSet rs) throws SQLException {
        ChecklistDocument d = new ChecklistDocument();
        d.setId(rs.getLong("id"));
        d.setItemId(rs.getLong("item_id"));
        d.setProjectId(rs.getLong("project_id"));
        d.setTitle(rs.getString("title"));
        d.setCurrentVersion(rs.getInt("current_version"));
        d.setClientVisible(rs.getBoolean("client_visible"));
        d.setCreatedBy(rs.getLong("created_by"));
        d.setCreatedByName(rs.getString("creator_name"));
        d.setCreatedAt(getTime(rs, "created_at"));
        d.setUpdatedAt(getTime(rs, "updated_at"));
        d.setItemTitle(rs.getString("item_title"));
        d.setProjectCode(rs.getString("project_code"));
        d.setProjectName(rs.getString("project_name"));
        return d;
    }

    private DocumentVersion mapVer(ResultSet rs) throws SQLException {
        DocumentVersion v = new DocumentVersion();
        v.setId(rs.getLong("id"));
        v.setDocumentId(rs.getLong("document_id"));
        v.setVersionNo(rs.getInt("version_no"));
        v.setOriginalName(rs.getString("original_name"));
        v.setStoredName(rs.getString("stored_name"));
        v.setContentType(rs.getString("content_type"));
        v.setSizeBytes(rs.getLong("size_bytes"));
        v.setSha256(rs.getString("sha256"));
        v.setUploadedBy(rs.getLong("uploaded_by"));
        v.setUploadedByName(rs.getString("uploader_name"));
        v.setUploadedAt(getTime(rs, "uploaded_at"));
        v.setDocumentTitle(rs.getString("doc_title"));
        v.setItemId(rs.getLong("item_id"));
        v.setItemTitle(rs.getString("item_title"));
        v.setProjectId(rs.getLong("project_id"));
        v.setProjectCode(rs.getString("project_code"));
        v.setCurrentVersion(rs.getInt("current_version"));
        return v;
    }

    public ChecklistDocument findById(long id) {
        ChecklistDocument d = one(DOC_SELECT + "WHERE d.id = ?", this::mapDoc, id);
        if (d != null) loadVersions(d);
        return d;
    }

    public List<ChecklistDocument> forItem(long itemId) {
        List<ChecklistDocument> l = list(DOC_SELECT + "WHERE d.item_id = ? ORDER BY d.created_at, d.id", this::mapDoc, itemId);
        l.forEach(this::loadVersions);
        return l;
    }

    /** Documents a client may see: marked visible, on a client-visible item that is approved or completed. */
    public List<ChecklistDocument> forClient(long projectId) {
        List<ChecklistDocument> l = list(DOC_SELECT + "WHERE d.project_id = ? AND d.client_visible = 1 AND i.client_visible = 1 " +
                "AND i.status IN ('APPROVED','COMPLETED') ORDER BY i.sort_order, d.id", this::mapDoc, projectId);
        l.forEach(this::loadVersions);
        return l;
    }

    private void loadVersions(ChecklistDocument d) {
        List<DocumentVersion> v = list(VER_SELECT + "WHERE v.document_id = ? ORDER BY v.version_no DESC", this::mapVer, d.getId());
        d.setVersions(v);
        d.setLatest(v.isEmpty() ? null : v.get(0));
    }

    public DocumentVersion version(long documentId, int versionNo) {
        return one(VER_SELECT + "WHERE v.document_id = ? AND v.version_no = ?", this::mapVer, documentId, versionNo);
    }

    public List<DocumentVersion> uploadedBy(long userId) {
        return list(VER_SELECT + "WHERE v.uploaded_by = ? ORDER BY v.uploaded_at DESC, v.id DESC", this::mapVer, userId);
    }

    public boolean uploadedVersion(long documentId, long userId) {
        return count("SELECT COUNT(*) FROM checklist_document_versions WHERE document_id=? AND uploaded_by=?", documentId, userId) > 0;
    }

    /** Creates the document and its first version together. */
    public long create(long itemId, long projectId, String title, boolean clientVisible, long userId, DocumentVersion v) {
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                long docId;
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO checklist_documents (item_id, project_id, title, current_version, client_visible, created_by) VALUES (?,?,?,1,?,?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    bind(ps, itemId, projectId, title, clientVisible, userId);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); docId = rs.getLong(1); }
                }
                insertVersion(c, docId, 1, v, userId);
                c.commit();
                return docId;
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save document: " + e.getMessage(), e);
        }
    }

    /** Adds the next version; the row lock stops two uploads from taking the same number. */
    public int addVersion(long documentId, long userId, DocumentVersion v) {
        try (Connection c = DbUtil.getConnection()) {
            c.setAutoCommit(false);
            try {
                int next;
                try (PreparedStatement ps = c.prepareStatement("SELECT current_version FROM checklist_documents WHERE id=? FOR UPDATE")) {
                    ps.setLong(1, documentId);
                    try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("Document not found"); next = rs.getInt(1) + 1; }
                }
                insertVersion(c, documentId, next, v, userId);
                try (PreparedStatement ps = c.prepareStatement("UPDATE checklist_documents SET current_version=? WHERE id=?")) {
                    ps.setInt(1, next); ps.setLong(2, documentId); ps.executeUpdate();
                }
                c.commit();
                return next;
            } catch (SQLException e) { c.rollback(); throw e; }
            finally { c.setAutoCommit(true); }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save document version: " + e.getMessage(), e);
        }
    }

    private void insertVersion(Connection c, long docId, int no, DocumentVersion v, long userId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO checklist_document_versions (document_id, version_no, original_name, stored_name, content_type, size_bytes, sha256, uploaded_by) VALUES (?,?,?,?,?,?,?,?)")) {
            bind(ps, docId, no, v.getOriginalName(), v.getStoredName(), v.getContentType(), v.getSizeBytes(), v.getSha256(), userId);
            ps.executeUpdate();
        }
    }

    public void setClientVisible(long documentId, boolean visible) {
        JdbcHelper.update("UPDATE checklist_documents SET client_visible=? WHERE id=?", visible, documentId);
    }
}
