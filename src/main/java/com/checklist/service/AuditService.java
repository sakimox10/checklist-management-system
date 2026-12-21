package com.checklist.service;

import com.checklist.dao.AuditLogDao;
import com.checklist.model.AuditLog;
import com.checklist.model.User;
import com.checklist.util.AuditContext;

/**
 * Writes Central Audit Log records. Never pass passwords, recovery codes, reset tokens or other secrets.
 */
public class AuditService {
    public static final String M_USERS = "USER_MANAGEMENT";
    public static final String M_EMPLOYEES = "EMPLOYEE_MANAGEMENT";
    public static final String M_AUTH = "AUTHENTICATION";
    public static final String M_PROJECTS = "PROJECT_MANAGEMENT";
    public static final String M_CHECKLIST = "CHECKLIST";
    public static final String M_DOCUMENTS = "DOCUMENTS";
    public static final String M_REVIEW = "REVIEW";
    public static final String M_TEMPLATES = "CHECKLIST_TEMPLATES";
    public static final String M_CALLS = "CLIENT_CALLS";

    private final AuditLogDao dao = new AuditLogDao();

    public Entry entry(User actor, String action, String module) { return new Entry(actor, action, module); }

    public class Entry {
        private final AuditLog a = new AuditLog();
        private Entry(User actor, String action, String module) {
            if (actor != null) {
                a.setActorUserId(actor.getId());
                a.setActorName(actor.getFullName());
                a.setActorRole(actor.getRole() == null ? null : actor.getRole().name());
            }
            a.setAction(action);
            a.setModule(module);
            a.setResult("SUCCESS");
            a.setIpAddress(AuditContext.ip());
        }
        public Entry actorName(String name) { a.setActorName(name); return this; }
        public Entry record(String type, Long id) { a.setRecordType(type); a.setRecordId(id); return this; }
        public Entry project(Long projectId) { a.setProjectId(projectId); return this; }
        public Entry change(String previous, String next) { a.setPreviousValue(previous); a.setNewValue(next); return this; }
        public Entry reason(String reason) { a.setReason(reason); return this; }
        public Entry result(String result) { a.setResult(result); return this; }
        public Entry details(String details) { a.setDetails(details); return this; }
        public void write() { dao.insert(a); }
    }

    public AuditLogDao getDao() { return dao; }
}
