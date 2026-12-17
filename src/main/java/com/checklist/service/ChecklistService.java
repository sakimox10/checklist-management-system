package com.checklist.service;

import com.checklist.dao.*;
import com.checklist.model.*;
import com.checklist.util.ValidationUtil;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

/**
 * Project checklist workflow: OPEN -> ASSIGNED -> IN_PROGRESS -> SUBMITTED -> UNDER_REVIEW -> APPROVED -> COMPLETED,
 * with CHANGES_REQUESTED going back to the assignee, and NOT_APPLICABLE set by the manager.
 * Every state change is a conditional UPDATE so two people can never act on the same item at once.
 */
public class ChecklistService {
    private final ChecklistItemDao dao = new ChecklistItemDao();
    private final TemplateDao templateDao = new TemplateDao();
    private final ProjectService projects = new ProjectService();
    private final ProjectDao projectDao = new ProjectDao();
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final AuditService audit = new AuditService();

    public static final String MSG_CONFLICT = "This item was changed by someone else a moment ago. Please refresh and try again.";

    public static class Result {
        public final boolean ok; public final String message; public final Long id;
        Result(boolean ok, String m, Long id) { this.ok = ok; this.message = m; this.id = id; }
        public static Result ok(String m, Long id) { return new Result(true, m, id); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    public ChecklistItemDao getDao() { return dao; }

    // ---------- access ----------

    public Project project(long id) { return projectDao.findById(id).orElse(null); }

    /** Internal users who may open the item page (clients never use the internal checklist pages). */
    public boolean canViewItem(User u, ChecklistItem i) {
        if (u == null || i == null || u.getRole() == Role.CLIENT) return false;
        Project p = project(i.getProjectId());
        if (p == null) return false;
        if (u.getRole() == Role.EMPLOYEE) {
            // members see their project's checklist; a former assignee still sees work they did
            return projects.canView(u, p) || u.getId().equals(i.getAssignedTo());
        }
        return projects.canView(u, p);
    }

    public boolean canManage(User u, Project p) { return projects.canManage(u, p); }

    public boolean isReviewer(User u, Project p) {
        return u != null && (u.getRole() == Role.ADMIN || (u.getRole() == Role.MANAGER && u.getId().equals(p.getManagerId())));
    }

    private Result guardManage(User actor, Project p) {
        if (p == null) return Result.fail("Project not found.");
        if (!canManage(actor, p)) return Result.fail("You are not authorised to manage this project's checklist.");
        if (p.isArchived()) return Result.fail("This project is archived. Restore it before changing its checklist.");
        return null;
    }

    // ---------- building the checklist ----------

    public Result applyTemplate(User actor, long projectId, Long templateId, String dueDate) {
        Project p = project(projectId);
        Result g = guardManage(actor, p); if (g != null) return g;
        if (templateId == null) return Result.fail("Choose a template.");
        ChecklistTemplate t = templateDao.findFull(templateId, false);
        if (t == null || !t.isActive()) return Result.fail("That template is not available.");
        if (dao.templateApplied(projectId, templateId)) return Result.fail("This template has already been applied to this project.");
        LocalDate due = ValidationUtil.parseDate(dueDate);
        if (!ValidationUtil.isBlank(dueDate) && due == null) return Result.fail("Enter a valid due date.");
        int n = dao.applyTemplate(projectId, t, due, actor.getId());
        if (n == 0) return Result.fail("That template has no active steps yet.");
        logDao.log(actor.getId(), "CHECKLIST_TEMPLATE_APPLIED", "PROJECT", projectId, "Applied checklist template \"" + t.getName() + "\" (" + n + " items)");
        audit.entry(actor, "CHECKLIST_TEMPLATE_APPLIED", AuditService.M_CHECKLIST).record("PROJECT", projectId).project(projectId)
                .change(null, t.getName() + " (" + n + " items)").write();
        return Result.ok(n + " checklist items were added from \"" + t.getName() + "\".", projectId);
    }

    public Result addItem(User actor, long projectId, Map<String, String> f) {
        Project p = project(projectId);
        Result g = guardManage(actor, p); if (g != null) return g;
        ChecklistItem i = new ChecklistItem();
        String err = bindDetails(i, f);
        if (err != null) return Result.fail(err);
        i.setProjectId(projectId);
        i.setCreatedBy(actor.getId());
        i.setSortOrder(dao.nextSortOrder(projectId));
        long id = dao.create(i);
        audit.entry(actor, "CHECKLIST_ITEM_ADDED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", id).project(projectId).change(null, i.getTitle()).write();
        return Result.ok("Checklist item added.", id);
    }

    public Result editItem(User actor, long itemId, Map<String, String> f) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = project(i.getProjectId());
        Result g = guardManage(actor, p); if (g != null) return g;
        if (i.getStatus().isClosed() && i.getStatus() != ChecklistStatus.NOT_APPLICABLE)
            return Result.fail("Approved or completed items can't be edited.");
        if (i.getStatus().isInReview()) return Result.fail("This item is waiting for review. Finish the review before editing it.");
        ChecklistItem n = new ChecklistItem();
        String err = bindDetails(n, f);
        if (err != null) return Result.fail(err);
        String before = details(i), after = details(n);
        if (before.equals(after)) return Result.ok(UserService.MSG_NO_CHANGES, itemId);
        dao.updateDetails(itemId, n.getSection(), n.getTitle(), n.getDescription(), n.getPriority(), n.getDueDate(),
                n.isEvidenceRequired(), n.getEvidenceNotes(), n.isClientVisible());
        audit.entry(actor, "CHECKLIST_ITEM_UPDATED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change(before, after).write();
        return Result.ok(UserService.MSG_SAVED, itemId);
    }

    public Result move(User actor, long itemId, int direction) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Result g = guardManage(actor, project(i.getProjectId())); if (g != null) return g;
        return dao.move(i.getProjectId(), itemId, direction) ? Result.ok("Order updated.", i.getProjectId())
                : Result.fail("It is already at the " + (direction < 0 ? "top." : "bottom."));
    }

    private String bindDetails(ChecklistItem i, Map<String, String> f) {
        String title = ValidationUtil.trim(f.get("title"));
        if (ValidationUtil.isBlank(title)) return "Item title is required.";
        if (title.length() > 255) return "Item title must be 255 characters or fewer.";
        i.setTitle(title);
        String section = ValidationUtil.trim(f.get("section"));
        i.setSection(ValidationUtil.isBlank(section) ? "General" : section);
        i.setDescription(emptyToNull(f.get("description")));
        i.setEvidenceRequired("on".equals(f.get("evidenceRequired")) || "true".equals(f.get("evidenceRequired")));
        i.setEvidenceNotes(emptyToNull(f.get("evidenceNotes")));
        i.setClientVisible(!"0".equals(f.get("clientVisible")) && !"false".equals(f.get("clientVisible")));
        try { i.setPriority(ProjectPriority.valueOf(ValidationUtil.safe(f.get("priority")).toUpperCase())); }
        catch (IllegalArgumentException e) { i.setPriority(ProjectPriority.MEDIUM); }
        String d = f.get("dueDate");
        LocalDate due = ValidationUtil.parseDate(d);
        if (!ValidationUtil.isBlank(d) && due == null) return "Enter a valid due date.";
        i.setDueDate(due);
        return null;
    }

    private static String details(ChecklistItem i) {
        return String.join("\n", "Section: " + i.getSection(), "Title: " + i.getTitle(), "Description: " + nz(i.getDescription()),
                "Priority: " + i.getPriority().getLabel(), "Due: " + (i.getDueDate() == null ? "" : i.getDueDate()),
                "Evidence required: " + (i.isEvidenceRequired() ? "Yes" : "No"), "Evidence notes: " + nz(i.getEvidenceNotes()),
                "Visible to client: " + (i.isClientVisible() ? "Yes" : "No"));
    }

    // ---------- allocation ----------

    public Result assign(User actor, long itemId, Long userId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = project(i.getProjectId());
        Result g = guardManage(actor, p); if (g != null) return g;
        if (userId == null) return Result.fail("Choose an employee.");
        Optional<User> uo = userDao.findById(userId);
        if (uo.isEmpty() || uo.get().getRole() != Role.EMPLOYEE) return Result.fail("Items can only be assigned to employees.");
        User emp = uo.get();
        if (!emp.isActive()) return Result.fail("This employee's account is inactive.");
        if (!projects.getMemberDao().isMember(p.getId(), userId)) return Result.fail(emp.getFullName() + " is not on this project's team. Add them on the Team tab first.");
        ChecklistStatus s = i.getStatus();
        if (s.isInReview()) return Result.fail("This item is waiting for review and can't be reassigned now.");
        if (s.isClosed()) return Result.fail("Closed items can't be assigned.");
        if (userId.equals(i.getAssignedTo())) return Result.ok(emp.getFullName() + " already holds this item.", itemId);
        boolean reassign = i.getAssignedTo() != null;
        ChecklistStatus next = s == ChecklistStatus.OPEN ? ChecklistStatus.ASSIGNED : s;
        if (!dao.assign(itemId, userId, actor.getId(), i.getAssignedTo(), s, next)) return Result.fail(MSG_CONFLICT);
        String who = emp.getFullName() + (emp.getEmployeeId() != null ? " (" + emp.getEmployeeId() + ")" : "");
        logDao.log(actor.getId(), reassign ? "CHECKLIST_ITEM_REASSIGNED" : "CHECKLIST_ITEM_ASSIGNED", "PROJECT", p.getId(),
                (reassign ? "Reassigned \"" : "Assigned \"") + i.getTitle() + "\" to " + emp.getFullName());
        audit.entry(actor, reassign ? "CHECKLIST_ITEM_REASSIGNED" : "CHECKLIST_ITEM_ASSIGNED", AuditService.M_CHECKLIST)
                .record("CHECKLIST_ITEM", itemId).project(p.getId()).change(reassign ? i.getAssignedToName() : null, who).write();
        return Result.ok("Assigned to " + emp.getFullName() + ".", itemId);
    }

    public Result unassign(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Result g = guardManage(actor, project(i.getProjectId())); if (g != null) return g;
        if (i.getAssignedTo() == null) return Result.fail("Nobody holds this item.");
        if (i.getStatus() != ChecklistStatus.ASSIGNED && i.getStatus() != ChecklistStatus.IN_PROGRESS)
            return Result.fail("Only assigned or in-progress items can be returned to Open.");
        if (!dao.unassign(itemId, i.getAssignedTo(), i.getStatus())) return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "CHECKLIST_ITEM_UNASSIGNED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change(i.getAssignedToName(), null).write();
        return Result.ok("The item is open again for the team.", itemId);
    }

    /** Employee self-selection. Only one of several simultaneous claims can succeed. */
    public Result claim(User actor, long itemId) {
        if (actor == null || actor.getRole() != Role.EMPLOYEE) return Result.fail("Only employees can pick up checklist items.");
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = project(i.getProjectId());
        if (p == null || p.isArchived() || !projects.getMemberDao().isMember(p.getId(), actor.getId()))
            return Result.fail("You can only pick up items on projects you are part of.");
        if (i.getAssignedTo() != null || i.getStatus() != ChecklistStatus.OPEN)
            return Result.fail(actor.getId().equals(i.getAssignedTo()) ? "You already hold this item." : "Someone else has already taken this item.");
        if (!dao.claim(itemId, actor.getId())) return Result.fail("Someone else has already taken this item.");
        logDao.log(actor.getId(), "CHECKLIST_ITEM_CLAIMED", "PROJECT", p.getId(), actor.getFullName() + " picked up \"" + i.getTitle() + "\"");
        audit.entry(actor, "CHECKLIST_ITEM_CLAIMED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(p.getId())
                .change("Open", "Assigned to " + actor.getFullName()).write();
        return Result.ok("The item is yours now.", itemId);
    }

    public Result release(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        if (actor == null || !actor.getId().equals(i.getAssignedTo())) return Result.fail("You don't hold this item.");
        if (!"SELF".equals(i.getAllocationMode())) return Result.fail("Your manager assigned this item. Ask them to reassign it.");
        if (i.getStatus() != ChecklistStatus.ASSIGNED && i.getStatus() != ChecklistStatus.IN_PROGRESS)
            return Result.fail("Items can only be released before they are submitted.");
        Project p = project(i.getProjectId());
        if (p == null || p.isArchived()) return Result.fail("This project is archived.");
        if (!dao.unassign(itemId, actor.getId(), i.getStatus())) return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "CHECKLIST_ITEM_RELEASED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(p.getId())
                .change("Assigned to " + actor.getFullName(), "Open").write();
        return Result.ok("You released the item. It is open for the team again.", itemId);
    }

    // ---------- doing the work ----------

    private Result guardHolder(User actor, ChecklistItem i) {
        if (i == null) return Result.fail("Checklist item not found.");
        if (actor == null || !actor.getId().equals(i.getAssignedTo())) return Result.fail("Only the person holding this item can do that.");
        Project p = project(i.getProjectId());
        if (p == null || p.isArchived()) return Result.fail("This project is archived.");
        if (actor.getRole() == Role.EMPLOYEE && !projects.getMemberDao().isMember(p.getId(), actor.getId()))
            return Result.fail("You are no longer on this project's team.");
        return null;
    }

    public Result start(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        Result g = guardHolder(actor, i); if (g != null) return g;
        ChecklistStatus s = i.getStatus();
        if (s != ChecklistStatus.ASSIGNED && s != ChecklistStatus.CHANGES_REQUESTED) return Result.fail("This item can't be started from " + s.getLabel() + ".");
        if (!dao.transition(itemId, s, ChecklistStatus.IN_PROGRESS, actor.getId(), null)) return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "CHECKLIST_ITEM_STARTED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change(s.getLabel(), ChecklistStatus.IN_PROGRESS.getLabel()).write();
        return Result.ok("Marked as in progress.", itemId);
    }

    public Result submit(User actor, long itemId, String note) {
        ChecklistItem i = dao.findById(itemId);
        Result g = guardHolder(actor, i); if (g != null) return g;
        ChecklistStatus s = i.getStatus();
        if (!s.isWorkable()) return Result.fail("This item can't be submitted from " + s.getLabel() + ".");
        if (i.isEvidenceRequired() && i.getDocumentCount() == 0)
            return Result.fail("This item needs evidence. Upload at least one document before submitting.");
        if (!dao.transition(itemId, s, ChecklistStatus.SUBMITTED, actor.getId(), "submitted_at=NOW()")) return Result.fail(MSG_CONFLICT);
        if (!ValidationUtil.isBlank(note)) dao.addComment(itemId, actor.getId(), note.trim());
        logDao.log(actor.getId(), "CHECKLIST_ITEM_SUBMITTED", "PROJECT", i.getProjectId(), actor.getFullName() + " submitted \"" + i.getTitle() + "\" for review");
        audit.entry(actor, "CHECKLIST_ITEM_SUBMITTED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change(s.getLabel(), ChecklistStatus.SUBMITTED.getLabel()).write();
        return Result.ok("Submitted for review.", itemId);
    }

    public Result comment(User actor, long itemId, String body) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        if (!canViewItem(actor, i)) return Result.fail("You can't comment on this item.");
        Project p = project(i.getProjectId());
        if (p.isArchived()) return Result.fail("This project is archived.");
        body = ValidationUtil.trim(body);
        if (ValidationUtil.isBlank(body)) return Result.fail("Write a comment first.");
        if (body.length() > 4000) return Result.fail("Comments must be 4000 characters or fewer.");
        dao.addComment(itemId, actor.getId(), body);
        audit.entry(actor, "CHECKLIST_COMMENT_ADDED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId()).write();
        return Result.ok("Comment added.", itemId);
    }

    // ---------- review ----------

    public Result startReview(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = project(i.getProjectId());
        if (p == null || !isReviewer(actor, p)) return Result.fail("Only the project's manager or an admin can review this item.");
        if (p.isArchived()) return Result.fail("This project is archived.");
        if (i.getStatus() != ChecklistStatus.SUBMITTED) return Result.fail("Only submitted items can be taken into review.");
        if (!dao.transition(itemId, ChecklistStatus.SUBMITTED, ChecklistStatus.UNDER_REVIEW, null, "reviewed_by=?", actor.getId()))
            return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "REVIEW_STARTED", AuditService.M_REVIEW).record("CHECKLIST_ITEM", itemId).project(p.getId())
                .change("Submitted", "Under Review").write();
        return Result.ok("You are reviewing this item.", itemId);
    }

    /** decision is APPROVED or CHANGES_REQUESTED. Only people can approve; nothing here is automated. */
    public Result review(User actor, long itemId, String decision, String comment) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = project(i.getProjectId());
        if (p == null || !isReviewer(actor, p)) return Result.fail("Only the project's manager or an admin can review this item.");
        if (p.isArchived()) return Result.fail("This project is archived.");
        if (!i.getStatus().isInReview()) return Result.fail("This item is not waiting for review.");
        if (actor.getId().equals(i.getAssignedTo())) return Result.fail("You can't review your own work.");
        comment = ValidationUtil.trim(comment);
        ChecklistStatus to;
        String action;
        if ("APPROVED".equals(decision)) { to = ChecklistStatus.APPROVED; action = "CHECKLIST_ITEM_APPROVED"; }
        else if ("CHANGES_REQUESTED".equals(decision)) {
            to = ChecklistStatus.CHANGES_REQUESTED; action = "CHECKLIST_CHANGES_REQUESTED";
            if (ValidationUtil.isBlank(comment) || comment.length() < 10)
                return Result.fail("Explain what needs to change (at least 10 characters).");
        } else return Result.fail("Choose Approve or Request changes.");
        if (comment != null && comment.length() > 4000) return Result.fail("Review comments must be 4000 characters or fewer.");
        ChecklistStatus from = i.getStatus();
        if (!dao.transition(itemId, from, to, null, "reviewed_by=?, reviewed_at=NOW()", actor.getId())) return Result.fail(MSG_CONFLICT);
        dao.addReview(itemId, actor.getId(), decision, ValidationUtil.isBlank(comment) ? null : comment);
        logDao.log(actor.getId(), action, "PROJECT", p.getId(),
                (to == ChecklistStatus.APPROVED ? "Approved \"" : "Requested changes on \"") + i.getTitle() + "\"");
        audit.entry(actor, action, AuditService.M_REVIEW).record("CHECKLIST_ITEM", itemId).project(p.getId())
                .change(from.getLabel(), to.getLabel()).reason(comment).write();
        return Result.ok(to == ChecklistStatus.APPROVED ? "Item approved." : "Changes requested. The assignee will see your comment.", itemId);
    }

    public Result complete(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Result g = guardManage(actor, project(i.getProjectId())); if (g != null) return g;
        if (i.getStatus() != ChecklistStatus.APPROVED) return Result.fail("Only approved items can be marked completed.");
        if (!dao.transition(itemId, ChecklistStatus.APPROVED, ChecklistStatus.COMPLETED, null, null)) return Result.fail(MSG_CONFLICT);
        logDao.log(actor.getId(), "CHECKLIST_ITEM_COMPLETED", "PROJECT", i.getProjectId(), "Completed \"" + i.getTitle() + "\"");
        audit.entry(actor, "CHECKLIST_ITEM_COMPLETED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change("Approved", "Completed").write();
        return Result.ok("Item marked completed.", itemId);
    }

    public Result markNotApplicable(User actor, long itemId, String reason) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Result g = guardManage(actor, project(i.getProjectId())); if (g != null) return g;
        ChecklistStatus s = i.getStatus();
        if (s.isClosed()) return Result.fail("This item is already closed.");
        if (s.isInReview()) return Result.fail("Finish the review before marking this item not applicable.");
        reason = ValidationUtil.trim(reason);
        if (ValidationUtil.isBlank(reason) || reason.length() < 10) return Result.fail("Give a reason of at least 10 characters.");
        if (!dao.transition(itemId, s, ChecklistStatus.NOT_APPLICABLE, null, "na_reason=?", reason)) return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "CHECKLIST_ITEM_NOT_APPLICABLE", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change(s.getLabel(), "Not Applicable").reason(reason).write();
        return Result.ok("Marked as not applicable.", itemId);
    }

    public Result reopen(User actor, long itemId) {
        ChecklistItem i = dao.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Result g = guardManage(actor, project(i.getProjectId())); if (g != null) return g;
        if (i.getStatus() != ChecklistStatus.NOT_APPLICABLE) return Result.fail("Only items marked not applicable can be reopened.");
        ChecklistStatus to = i.getAssignedTo() == null ? ChecklistStatus.OPEN : ChecklistStatus.ASSIGNED;
        if (!dao.transition(itemId, ChecklistStatus.NOT_APPLICABLE, to, null, null)) return Result.fail(MSG_CONFLICT);
        audit.entry(actor, "CHECKLIST_ITEM_REOPENED", AuditService.M_CHECKLIST).record("CHECKLIST_ITEM", itemId).project(i.getProjectId())
                .change("Not Applicable", to.getLabel()).write();
        return Result.ok("Item reopened.", itemId);
    }

    private static String emptyToNull(String s) { s = ValidationUtil.trim(s); return ValidationUtil.isBlank(s) ? null : s; }
    private static String nz(String s) { return s == null ? "" : s; }
}
