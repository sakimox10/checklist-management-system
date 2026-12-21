package com.checklist.dao;

import com.checklist.model.CallStatus;
import com.checklist.model.ClientCall;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** client_calls: uploaded call recordings, transcripts and requirements drafts. */
public class ClientCallDao {
    private static final String SELECT = "SELECT c.*, p.project_name, p.project_code, p.manager_id AS project_manager_id, " +
            "m.full_name AS manager_name, a.full_name AS approved_by_name FROM client_calls c " +
            "LEFT JOIN projects p ON p.id = c.project_id LEFT JOIN users m ON m.id = c.manager_id LEFT JOIN users a ON a.id = c.approved_by ";

    private static ClientCall map(ResultSet rs) throws SQLException {
        ClientCall c = new ClientCall();
        c.setId(rs.getLong("id"));
        c.setTitle(rs.getString("title"));
        c.setClientName(rs.getString("client_name"));
        c.setClientUserId(JdbcHelper.getLong(rs, "client_user_id"));
        c.setCallDate(JdbcHelper.getDate(rs, "call_date"));
        c.setProjectId(JdbcHelper.getLong(rs, "project_id"));
        c.setProjectName(rs.getString("project_name"));
        c.setProjectCode(rs.getString("project_code"));
        c.setProjectManagerId(JdbcHelper.getLong(rs, "project_manager_id"));
        c.setManagerId(rs.getLong("manager_id"));
        c.setManagerName(rs.getString("manager_name"));
        c.setUploadedBy(rs.getLong("uploaded_by"));
        c.setOriginalFileName(rs.getString("original_file_name"));
        c.setStoredFileName(rs.getString("stored_file_name"));
        c.setFileSize(rs.getLong("file_size"));
        c.setStatus(CallStatus.valueOf(rs.getString("status")));
        c.setErrorMessage(rs.getString("error_message"));
        int d = rs.getInt("duration_seconds"); c.setDurationSeconds(rs.wasNull() ? null : d);
        c.setTranscriptJson(rs.getString("transcript_json"));
        c.setDraftSummary(rs.getString("draft_summary"));
        c.setDraftRequirements(rs.getString("draft_requirements"));
        c.setDraftDocuments(rs.getString("draft_documents"));
        c.setDraftDates(rs.getString("draft_dates"));
        c.setDraftQuestions(rs.getString("draft_questions"));
        c.setAiModel(rs.getString("ai_model"));
        c.setTranscribedAt(JdbcHelper.getTime(rs, "transcribed_at"));
        c.setDraftedAt(JdbcHelper.getTime(rs, "drafted_at"));
        c.setDraftEditedAt(JdbcHelper.getTime(rs, "draft_edited_at"));
        c.setApprovedAt(JdbcHelper.getTime(rs, "approved_at"));
        c.setApprovedBy(JdbcHelper.getLong(rs, "approved_by"));
        c.setApprovedByName(rs.getString("approved_by_name"));
        c.setCreatedAt(JdbcHelper.getTime(rs, "created_at"));
        return c;
    }

    public ClientCall findById(long id) { return JdbcHelper.one(SELECT + "WHERE c.id=?", ClientCallDao::map, id); }

    /** Admin: every call. Manager: calls they uploaded or that belong to a project they manage. */
    public List<ClientCall> list(Long managerId) {
        if (managerId == null) return JdbcHelper.list(SELECT + "ORDER BY c.call_date DESC, c.id DESC", ClientCallDao::map);
        return JdbcHelper.list(SELECT + "WHERE c.manager_id=? OR p.manager_id=? ORDER BY c.call_date DESC, c.id DESC",
                ClientCallDao::map, managerId, managerId);
    }

    public List<ClientCall> forProject(long projectId) {
        return JdbcHelper.list(SELECT + "WHERE c.project_id=? ORDER BY c.call_date DESC, c.id DESC", ClientCallDao::map, projectId);
    }

    public List<ClientCall> approvedForProject(long projectId) {
        return JdbcHelper.list(SELECT + "WHERE c.project_id=? AND c.status='APPROVED' ORDER BY c.call_date DESC, c.id DESC", ClientCallDao::map, projectId);
    }

    /** Drafts waiting for this manager's review (the dashboard count). */
    public int countWaitingReview(long managerId) {
        return JdbcHelper.count("SELECT COUNT(*) FROM client_calls c LEFT JOIN projects p ON p.id=c.project_id " +
                "WHERE c.status='DRAFT_READY' AND (c.manager_id=? OR p.manager_id=?)", managerId, managerId);
    }

    public long create(ClientCall c) {
        return JdbcHelper.insert("INSERT INTO client_calls (title, client_name, client_user_id, call_date, project_id, manager_id, uploaded_by, " +
                        "original_file_name, stored_file_name, file_size, status) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                c.getTitle(), c.getClientName(), c.getClientUserId(), c.getCallDate(), c.getProjectId(), c.getManagerId(), c.getUploadedBy(),
                c.getOriginalFileName(), c.getStoredFileName(), c.getFileSize(), c.getStatus());
    }

    /** Moves the call to TRANSCRIBING or DRAFTING only if nobody else has (returns false if it was already taken). */
    public boolean claim(long id, CallStatus to, List<CallStatus> from) {
        StringBuilder in = new StringBuilder();
        for (CallStatus s : from) { if (in.length() > 0) in.append(','); in.append('\'').append(s.name()).append('\''); }
        return JdbcHelper.update("UPDATE client_calls SET status=?, error_message=NULL WHERE id=? AND status IN (" + in + ")", to, id) == 1;
    }

    public void setStatus(long id, CallStatus s, String error) {
        JdbcHelper.update("UPDATE client_calls SET status=?, error_message=? WHERE id=?", s, error, id);
    }

    public void saveTranscript(long id, String json, int durationSeconds) {
        JdbcHelper.update("UPDATE client_calls SET transcript_json=?, duration_seconds=?, transcribed_at=NOW() WHERE id=?", json, durationSeconds, id);
    }

    /** The AI's draft. Only written while the call is still DRAFTING (so a manager's edits are never overwritten). */
    public boolean saveAiDraft(long id, String summary, String req, String docs, String dates, String questions, String model) {
        return JdbcHelper.update("UPDATE client_calls SET draft_summary=?, draft_requirements=?, draft_documents=?, draft_dates=?, draft_questions=?, " +
                "ai_model=?, drafted_at=NOW(), status='DRAFT_READY', error_message=NULL WHERE id=? AND status='DRAFTING'",
                summary, req, docs, dates, questions, model, id) == 1;
    }

    public boolean saveManualDraft(long id, String summary, String req, String docs, String dates, String questions, long userId, List<CallStatus> from) {
        StringBuilder in = new StringBuilder();
        for (CallStatus s : from) { if (in.length() > 0) in.append(','); in.append('\'').append(s.name()).append('\''); }
        return JdbcHelper.update("UPDATE client_calls SET draft_summary=?, draft_requirements=?, draft_documents=?, draft_dates=?, draft_questions=?, " +
                "draft_edited_by=?, draft_edited_at=NOW(), status='DRAFT_READY', error_message=NULL WHERE id=? AND status IN (" + in + ")",
                summary, req, docs, dates, questions, userId, id) == 1;
    }

    public boolean approve(long id, long userId) {
        return JdbcHelper.update("UPDATE client_calls SET status='APPROVED', approved_by=?, approved_at=NOW() WHERE id=? AND status='DRAFT_READY'",
                userId, id) == 1;
    }

    public boolean attach(long id, long projectId) {
        return JdbcHelper.update("UPDATE client_calls SET project_id=? WHERE id=? AND project_id IS NULL", projectId, id) == 1;
    }

    /** Calls the app was working on when it stopped; they go back to waiting. */
    public List<Long> resetInterrupted() {
        List<Long> ids = JdbcHelper.list("SELECT id FROM client_calls WHERE status IN ('TRANSCRIBING','DRAFTING')", rs -> rs.getLong(1));
        JdbcHelper.update("UPDATE client_calls SET status='WAITING' WHERE status IN ('TRANSCRIBING','DRAFTING')");
        return ids;
    }
}
