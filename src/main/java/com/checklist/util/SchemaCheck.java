package com.checklist.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Checks that the database can be reached and has every table/column this version needs
 * (i.e. migration_v2_checklist_platform.sql has been run). A good result is remembered;
 * a bad one is checked again at most every 5 seconds, so the app recovers by itself after the migration.
 */
public final class SchemaCheck {
    private static final Logger LOG = Logger.getLogger(SchemaCheck.class.getName());
    private static final String[] TABLES = {
            "users", "projects", "activity_logs", "id_sequences", "employee_id_registry", "user_status_history",
            "audit_logs", "password_reset_tokens", "project_members", "checklist_templates", "checklist_template_sections",
            "checklist_template_items", "project_checklist_items", "checklist_item_comments", "checklist_item_reviews",
            "checklist_documents", "checklist_document_versions", "checklist_item_assignees", "client_document_views",
            "client_document_feedback",
            // v5 (migration_v5_settings_emails_calls.sql)
            "user_notification_prefs", "client_calls"};
    private static final String[][] COLUMNS = {
            {"users", "employee_id"}, {"users", "company_name"}, {"projects", "client_user_id"}, {"projects", "is_archived"},
            {"projects", "previous_status"}, {"projects", "archived_at"}, {"projects", "archived_by"},
            // v4 (migration_v4_fixes.sql)
            {"projects", "archive_reason"}, {"projects", "archive_comment"}, {"checklist_templates", "deactivation_reason"},
            {"checklist_template_items", "deactivation_reason"}, {"project_checklist_items", "needs_new_version"}};

    public static final class Status {
        public final boolean ok;
        public final boolean dbReachable;
        public final String dbProblem;
        public final List<String> missing;
        Status(boolean reachable, String problem, List<String> missing) {
            this.dbReachable = reachable; this.dbProblem = problem; this.missing = missing;
            this.ok = reachable && missing.isEmpty();
        }
        public boolean isOk() { return ok; }
        public boolean isDbReachable() { return dbReachable; }
        public String getDbProblem() { return dbProblem; }
        public List<String> getMissing() { return missing; }
    }

    private static volatile Status last;
    private static volatile long lastAt;

    private SchemaCheck() {}

    public static Status status() {
        Status s = last;
        if (s != null && (s.ok || System.currentTimeMillis() - lastAt < 5000)) return s;
        synchronized (SchemaCheck.class) {
            s = check();
            last = s;
            lastAt = System.currentTimeMillis();
            if (!s.ok) LOG.warning("Database not ready: " + (s.dbReachable ? "missing " + s.missing : s.dbProblem));
            return s;
        }
    }

    private static Status check() {
        try (Connection c = DbUtil.getConnection()) {
            Set<String> tables = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT LOWER(table_name) FROM information_schema.tables WHERE table_schema = DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) tables.add(rs.getString(1));
            }
            Set<String> cols = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT LOWER(CONCAT(table_name,'.',column_name)) FROM information_schema.columns WHERE table_schema = DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) cols.add(rs.getString(1));
            }
            List<String> missing = new ArrayList<>();
            for (String t : TABLES) if (!tables.contains(t)) missing.add("table " + t);
            for (String[] col : COLUMNS) if (tables.contains(col[0]) && !cols.contains(col[0] + "." + col[1])) missing.add("column " + col[0] + "." + col[1]);
            return new Status(true, null, missing);
        } catch (Throwable e) {
            // Only the kind of problem is shown, never connection details or passwords.
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (msg.contains("Access denied")) msg = "MySQL refused the username or password in db.properties (Access denied).";
            else if (msg.contains("Unknown database")) msg = "The database named in db.properties does not exist.";
            else if (msg.contains("Communications link failure") || msg.contains("Connection refused")) msg = "MySQL is not running or not reachable at the address in db.properties.";
            else msg = "Could not connect to MySQL (" + e.getClass().getSimpleName() + ").";
            return new Status(false, msg, List.of());
        }
    }
}
