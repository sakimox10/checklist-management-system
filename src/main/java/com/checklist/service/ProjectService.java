package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.ProjectDao;
import com.checklist.dao.ProjectMemberDao;
import com.checklist.dao.UserDao;
import com.checklist.model.*;

import com.checklist.util.ValidationUtil;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

public class ProjectService {
    private final ProjectDao projectDao = new ProjectDao();
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final ProjectMemberDao memberDao = new ProjectMemberDao();
    private final AuditService audit = new AuditService();

    public static class Result {
        public final boolean ok;
        public final String message;
        public final Long id;
        public Result(boolean ok, String message, Long id) { this.ok = ok; this.message = message; this.id = id; }
        public static Result ok(String m, Long id) { return new Result(true, m, id); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    public Result create(User actor, Map<String, String> p) {
        Project proj = new Project();
        String err = bind(proj, p, true, actor);
        if (err != null) return Result.fail(err);
        proj.setProjectCode(projectDao.nextProjectCode());
        proj.setCreatedBy(actor.getId());
        proj.setArchived(false);
        long id = projectDao.create(proj);
        logDao.log(actor.getId(), "PROJECT_CREATED", "PROJECT", id, "Created project " + proj.getProjectCode() + " (" + proj.getProjectName() + ")");
        audit.entry(actor, "PROJECT_CREATED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                .change(null, proj.getProjectCode() + " " + proj.getProjectName() + ", " + proj.getStatus().getLabel())
                .details("Created project " + proj.getProjectCode()).write();
        return Result.ok("Project created successfully.", id);
    }

    public Result update(User actor, long id, Map<String, String> p) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to edit this project.");
        String prevStatus = proj.getStatus().name();
        String prevPriority = proj.getPriority().name();
        String before = snapshot(proj);
        String fullBefore = fullSnapshot(proj);
        String err = bind(proj, p, false, actor);
        if (err != null) return Result.fail(err);
        ProjectStatus from = ProjectStatus.valueOf(prevStatus);
        if (proj.getStatus() != from && !from.canMoveTo(proj.getStatus())) return Result.fail(statusRuleMessage(from, proj.getStatus()));
        if (fullBefore.equals(fullSnapshot(proj))) return Result.ok(MSG_NO_CHANGES, id);
        proj.setId(id);
        projectDao.update(proj);
        logDao.log(actor.getId(), "PROJECT_UPDATED", "PROJECT", id, "Updated project " + proj.getProjectCode());
        String after = snapshot(proj);
        if (!before.equals(after)) {
            String[] d = diff(before, after);
            audit.entry(actor, "PROJECT_UPDATED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                    .change(d[0], d[1]).details("Updated project " + proj.getProjectCode()).write();
        }
        if (!prevStatus.equals(proj.getStatus().name())) {
            logDao.log(actor.getId(), "PROJECT_STATUS_CHANGED", "PROJECT", id, "Status changed from " + from.getLabel() + " to " + proj.getStatus().getLabel());
            audit.entry(actor, "PROJECT_STATUS_CHANGED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                    .change(prevStatus, proj.getStatus().name()).write();
        }
        if (!prevPriority.equals(proj.getPriority().name())) {
            logDao.log(actor.getId(), "PROJECT_PRIORITY_CHANGED", "PROJECT", id, "Priority changed from " + com.checklist.model.ProjectPriority.valueOf(prevPriority).getLabel() + " to " + proj.getPriority().getLabel());
        }
        return Result.ok(MSG_SAVED, id);
    }

    public Result changeStatus(User actor, long id, String statusStr) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to change this project.");
        ProjectStatus status;
        try { status = ProjectStatus.valueOf(statusStr); } catch (Exception e) { return Result.fail("Invalid status."); }
        if (proj.getStatus() == status) return Result.ok("Project status unchanged.", id);
        if (proj.isArchived()) return Result.fail("This project is archived. Restore it before changing its status.");
        if (!proj.getStatus().canMoveTo(status)) return Result.fail(statusRuleMessage(proj.getStatus(), status));
        projectDao.updateStatus(id, status);
        logDao.log(actor.getId(), "PROJECT_STATUS_CHANGED", "PROJECT", id, "Status changed from " + proj.getStatus().getLabel() + " to " + status.getLabel());
        audit.entry(actor, "PROJECT_STATUS_CHANGED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                .change(proj.getStatus().name(), status.name()).write();
        return Result.ok("Project status changed to " + status.getLabel() + ".", id);
    }

    static String statusRuleMessage(ProjectStatus from, ProjectStatus to) {
        if (from.isFinal()) return "A " + from.getLabel().toLowerCase() + " project can't change status any more.";
        String allowed = from.getNext().stream().map(ProjectStatus::getLabel).collect(java.util.stream.Collectors.joining(", "));
        return "A project can't go from " + from.getLabel() + " to " + to.getLabel() + ". From " + from.getLabel() + " it can move to: " + allowed + ".";
    }

    public static final String MSG_ARCHIVE_REASON = "Choose a reason for archiving this project.";

    /** Archiving needs a reason from the list; "Other" also needs a real comment (junk-text check). */
    public Result archive(User actor, long id, String reasonCode, String comment) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to archive this project.");
        if (proj.isArchived()) return Result.fail("Project is already archived.");
        com.checklist.model.ArchiveReason reason = com.checklist.model.ArchiveReason.parse(reasonCode);
        if (reason == null) return Result.fail(MSG_ARCHIVE_REASON);
        String note = ValidationUtil.trim(comment);
        if (reason == com.checklist.model.ArchiveReason.OTHER) {
            String junk = com.checklist.util.TextCheck.check(note, "comment");
            if (junk != null) return Result.fail(junk);
            note = note.replaceAll("\\s+", " ");
        } else {
            note = null; // only "Other" carries a comment
        }
        String reasonText = reason.getLabel() + (note == null ? "" : ": " + note);
        projectDao.setArchived(id, true, proj.getStatus(), actor.getId(), reason.name(), note);
        logDao.log(actor.getId(), "PROJECT_ARCHIVED", "PROJECT", id, "Archived project " + proj.getProjectCode() + " (previous status: " + proj.getStatus().getLabel() + "). Reason: " + reasonText);
        audit.entry(actor, "PROJECT_ARCHIVED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                .change("Active (" + proj.getStatus().getLabel() + ")", "Archived").reason(reasonText).write();
        return Result.ok("Project archived.", id);
    }

    public Result unarchive(User actor, long id) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to restore this project.");
        if (!proj.isArchived()) return Result.fail("Project is not archived.");
        projectDao.setArchived(id, false, null, null);
        // status intentionally unchanged (preserved)
        logDao.log(actor.getId(), "PROJECT_RESTORED", "PROJECT", id, "Restored project " + proj.getProjectCode() + " (status preserved)");
        audit.entry(actor, "PROJECT_RESTORED", AuditService.M_PROJECTS).record("PROJECT", id).project(id)
                .change("Archived", "Active (" + proj.getStatus().getLabel() + ")").write();
        return Result.ok("Project restored.", id);
    }

    public boolean canManage(User actor, Project p) {
        if (actor == null || p == null) return false;
        if (actor.getRole() == Role.ADMIN) return true;
        return actor.getRole() == Role.MANAGER && actor.getId().equals(p.getManagerId());
    }

    public boolean canView(User actor, Project p) {
        if (actor == null || p == null) return false;
        if (actor.getRole() == Role.ADMIN) return true;
        if (actor.getRole() == Role.MANAGER) return actor.getId().equals(p.getManagerId());
        if (actor.getRole() == Role.CLIENT) {
            // only through the explicit client account link; no company-name fallback
            return p.getClientUserId() != null && actor.getId().equals(p.getClientUserId()) && !p.isArchived();
        }
        if (actor.getRole() == Role.EMPLOYEE) {
            return !p.isArchived() && memberDao.isMember(p.getId(), actor.getId());
        }
        return false;
    }

    // ---- project membership ----
    public Result addMember(User actor, long projectId, Long userId) {
        Optional<Project> po = projectDao.findById(projectId);
        if (po.isEmpty()) return Result.fail("Project not found.");
        Project proj = po.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to change this project's team.");
        if (proj.isArchived()) return Result.fail("Restore the project before changing its team.");
        if (userId == null) return Result.fail("Select an employee to add.");
        Optional<User> uo = userDao.findById(userId);
        if (uo.isEmpty() || uo.get().getRole() != Role.EMPLOYEE) return Result.fail("Only employees can be added to a project team.");
        if (!uo.get().isActive()) return Result.fail("This employee's account is inactive.");
        if (!memberDao.add(projectId, userId, actor.getId())) return Result.fail(uo.get().getFullName() + " is already on this project.");
        logDao.log(actor.getId(), "PROJECT_MEMBER_ADDED", "PROJECT", projectId, "Added " + uo.get().getFullName() + " to the project team");
        audit.entry(actor, "PROJECT_MEMBER_ADDED", AuditService.M_PROJECTS).record("USER", userId).project(projectId)
                .change(null, uo.get().getFullName() + (uo.get().getEmployeeId() != null ? " (" + uo.get().getEmployeeId() + ")" : ""))
                .details("Added to project " + proj.getProjectCode()).write();
        return Result.ok(uo.get().getFullName() + " was added to the project team.", projectId);
    }

    /**
     * Adds several employees to a project team in one go (the "Add to team" popup).
     * Employees already on the team are skipped; anyone who is not an active employee stops the whole request.
     */
    public Result addMembers(User actor, long projectId, java.util.List<Long> userIds) {
        Optional<Project> po = projectDao.findById(projectId);
        if (po.isEmpty()) return Result.fail("Project not found.");
        Project proj = po.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to change this project's team.");
        if (proj.isArchived()) return Result.fail("Restore the project before changing its team.");
        java.util.LinkedHashSet<Long> ids = new java.util.LinkedHashSet<>();
        if (userIds != null) for (Long id : userIds) if (id != null) ids.add(id);
        if (ids.isEmpty()) return Result.fail("Select at least one employee to add.");
        if (ids.size() > 500) return Result.fail("Too many employees selected at once.");
        java.util.List<User> toAdd = new java.util.ArrayList<>();
        for (Long id : ids) {
            Optional<User> uo = userDao.findById(id);
            if (uo.isEmpty() || uo.get().getRole() != Role.EMPLOYEE) return Result.fail("Only employees can be added to a project team.");
            if (!uo.get().isActive()) return Result.fail(uo.get().getFullName() + "'s account is inactive.");
            toAdd.add(uo.get());
        }
        java.util.List<String> added = new java.util.ArrayList<>();
        java.util.List<String> skipped = new java.util.ArrayList<>();
        for (User u : toAdd) {
            if (!memberDao.add(projectId, u.getId(), actor.getId())) { skipped.add(u.getFullName()); continue; }
            added.add(u.getFullName());
            logDao.log(actor.getId(), "PROJECT_MEMBER_ADDED", "PROJECT", projectId, "Added " + u.getFullName() + " to the project team");
            audit.entry(actor, "PROJECT_MEMBER_ADDED", AuditService.M_PROJECTS).record("USER", u.getId()).project(projectId)
                    .change(null, u.getFullName() + (u.getEmployeeId() != null ? " (" + u.getEmployeeId() + ")" : ""))
                    .details("Added to project " + proj.getProjectCode()).write();
        }
        if (added.isEmpty()) {
            return Result.fail(skipped.size() == 1 ? skipped.get(0) + " is already on this project." : "Everyone selected is already on this project.");
        }
        String msg = added.size() == 1 ? added.get(0) + " was added to the project team."
                : added.size() + " employees were added to the project team: " + String.join(", ", added) + ".";
        if (!skipped.isEmpty()) msg += " Already on the team: " + String.join(", ", skipped) + ".";
        return Result.ok(msg, projectId);
    }

    public Result removeMember(User actor, long projectId, Long userId) {
        Optional<Project> po = projectDao.findById(projectId);
        if (po.isEmpty()) return Result.fail("Project not found.");
        Project proj = po.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to change this project's team.");
        if (userId == null || !memberDao.isMember(projectId, userId)) return Result.fail("That employee is not on this project.");
        int held = memberDao.openItemsHeld(projectId, userId);
        if (held > 0) return Result.fail("This employee still holds " + held + " open checklist item(s) on this project. Reassign them first.");
        User u = userDao.findById(userId).orElse(null);
        String name = u == null ? ("User #" + userId) : u.getFullName();
        memberDao.remove(projectId, userId);
        logDao.log(actor.getId(), "PROJECT_MEMBER_REMOVED", "PROJECT", projectId, "Removed " + name + " from the project team");
        audit.entry(actor, "PROJECT_MEMBER_REMOVED", AuditService.M_PROJECTS).record("USER", userId).project(projectId)
                .change(name, null).details("Removed from project " + proj.getProjectCode()).write();
        return Result.ok(name + " was removed from the project team.", projectId);
    }

    public static final String MSG_NO_CHANGES = "No changes detected. Nothing to update.";
    public static final String MSG_SAVED = "Project saved successfully.";

    private static String fullSnapshot(Project p) {
        return String.join("\u0001", String.valueOf(p.getProjectName()), String.valueOf(p.getDescription()),
                String.valueOf(p.getProjectCategory()), String.valueOf(p.getClientName()), String.valueOf(p.getClientContactPerson()),
                String.valueOf(p.getClientEmail()), String.valueOf(p.getClientPhone()), String.valueOf(p.getClientUserId()),
                String.valueOf(p.getStartDate()), String.valueOf(p.getExpectedCompletionDate()), String.valueOf(p.getDeadline()),
                String.valueOf(p.getManagerId()), String.valueOf(p.getDepartment()), String.valueOf(p.getPriority()),
                String.valueOf(p.getStatus()));
    }

    private static String snapshot(Project p) {
        return String.join("\n",
                "Name: " + p.getProjectName(), "Category: " + p.getProjectCategory(), "Client: " + p.getClientName(),
                "Client account: " + (p.getClientUserId() == null ? "none" : "#" + p.getClientUserId()),
                "Start: " + p.getStartDate(), "Expected completion: " + p.getExpectedCompletionDate(), "Deadline: " + p.getDeadline(),
                "Manager: " + p.getManagerName(), "Department: " + p.getDepartment(), "Priority: " + p.getPriority().getLabel(),
                "Description: " + (p.getDescription() == null ? "" : (p.getDescription().length() > 80 ? p.getDescription().substring(0, 80) + "..." : p.getDescription())));
    }

    private static String[] diff(String before, String after) {
        String[] a = before.split("\n"), b = after.split("\n");
        StringBuilder x = new StringBuilder(), y = new StringBuilder();
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            if (!a[i].equals(b[i])) {
                if (x.length() > 0) { x.append("; "); y.append("; "); }
                x.append(a[i]); y.append(b[i]);
            }
        }
        return new String[]{x.toString(), y.toString()};
    }

    private String bind(Project p, Map<String, String> m, boolean create, User actor) {
        String name = ValidationUtil.trim(m.get("projectName"));
        String description = ValidationUtil.trim(m.get("description"));
        String category = ValidationUtil.trim(m.get("projectCategory"));
        String clientName = ValidationUtil.trim(m.get("clientName"));
        String contact = ValidationUtil.trim(m.get("clientContactPerson"));
        String clientEmail = ValidationUtil.trim(m.get("clientEmail"));
        String clientPhone = ValidationUtil.trim(m.get("clientPhone"));
        LocalDate start = ValidationUtil.parseDate(m.get("startDate"));
        LocalDate expected = ValidationUtil.parseDate(m.get("expectedCompletionDate"));
        LocalDate deadline = ValidationUtil.parseDate(m.get("deadline"));
        String dept = ValidationUtil.trim(m.get("department"));
        String priorityStr = ValidationUtil.trim(m.get("priority"));
        String statusStr = ValidationUtil.trim(m.get("status"));
        Long managerId = ValidationUtil.parseLong(m.get("managerId"));
        Long clientUserId = ValidationUtil.parseLong(m.get("clientUserId"));

        if (ValidationUtil.isBlank(name)) return "Project name is required.";
        if (ValidationUtil.isBlank(description)) return "Project description is required.";
        if (ValidationUtil.isBlank(category)) return "Project category is required.";
        if (ValidationUtil.isBlank(clientName)) return "Client / company name is required.";
        if (ValidationUtil.isBlank(contact)) return "Client contact person is required.";
        if (ValidationUtil.isBlank(clientEmail) || !ValidationUtil.isEmail(clientEmail)) return "A valid client email is required.";
        if (!ValidationUtil.isPhone(clientPhone)) return "Client phone number format is invalid.";
        if (start == null) return "Project start date is required.";
        if (expected == null) return "Expected completion date is required.";
        if (deadline == null) return "Project deadline is required.";
        if (expected.isBefore(start)) return "Expected completion date cannot be earlier than start date.";
        if (deadline.isBefore(start)) return "Deadline cannot be earlier than start date.";
        if (ValidationUtil.isBlank(dept)) return "Department is required.";
        if (managerId == null) return "Responsible manager is required.";
        Optional<User> mgr = userDao.findById(managerId);
        if (mgr.isEmpty() || mgr.get().getRole() != Role.MANAGER) return "Selected manager is invalid.";
        if (!mgr.get().isActive()) return "Selected manager is inactive.";
        // manager can only assign to self unless admin
        if (actor.getRole() == Role.MANAGER && !actor.getId().equals(managerId)) return "Managers can only create projects assigned to themselves.";

        ProjectPriority priority;
        ProjectStatus status;
        try { priority = ProjectPriority.valueOf(priorityStr); } catch (Exception e) { return "Invalid priority."; }
        try { status = ValidationUtil.isBlank(statusStr) ? ProjectStatus.NOT_STARTED : ProjectStatus.valueOf(statusStr); } catch (Exception e) { return "Invalid status."; }

        p.setProjectName(name);
        p.setDescription(description);
        p.setProjectCategory(category);
        p.setClientName(clientName);
        p.setClientContactPerson(contact);
        p.setClientEmail(clientEmail.toLowerCase());
        p.setClientPhone(clientPhone);
        if (clientUserId != null) {
            Optional<User> cu = userDao.findById(clientUserId);
            if (cu.isEmpty() || cu.get().getRole() != Role.CLIENT) return "Selected client account is invalid.";
            p.setClientUserId(clientUserId);
            // keep company/name in sync with selected client account for reliable association
            if (cu.get().getCompanyName() != null && !cu.get().getCompanyName().isBlank()) {
                p.setClientName(cu.get().getCompanyName());
            }
            p.setClientEmail(cu.get().getEmail());
            p.setClientContactPerson(cu.get().getFullName());
            if (cu.get().getPhone() != null && !cu.get().getPhone().isBlank()) p.setClientPhone(cu.get().getPhone());
        } else if (create || m.containsKey("clientUserId")) {
            p.setClientUserId(null);
        }
        p.setStartDate(start);
        p.setExpectedCompletionDate(expected);
        p.setDeadline(deadline);
        p.setManagerId(managerId);
        p.setManagerName(mgr.get().getFullName());
        p.setDepartment(dept);
        p.setPriority(priority);
        p.setStatus(status);
        return null;
    }

    public ProjectMemberDao getMemberDao() { return memberDao; }
    public ProjectDao getProjectDao() { return projectDao; }
    public UserDao getUserDao() { return userDao; }
    public ActivityLogDao getLogDao() { return logDao; }
}
