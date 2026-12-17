package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.ProjectDao;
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
        return Result.ok("Project created successfully.", id);
    }

    public Result update(User actor, long id, Map<String, String> p) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to edit this project.");
        String prevStatus = proj.getStatus().name();
        String prevPriority = proj.getPriority().name();
        String err = bind(proj, p, false, actor);
        if (err != null) return Result.fail(err);
        proj.setId(id);
        projectDao.update(proj);
        logDao.log(actor.getId(), "PROJECT_UPDATED", "PROJECT", id, "Updated project " + proj.getProjectCode());
        if (!prevStatus.equals(proj.getStatus().name())) {
            logDao.log(actor.getId(), "PROJECT_STATUS_CHANGED", "PROJECT", id, "Status changed from " + prevStatus.replace('_',' ') + " to " + proj.getStatus().getLabel());
        }
        if (!prevPriority.equals(proj.getPriority().name())) {
            logDao.log(actor.getId(), "PROJECT_PRIORITY_CHANGED", "PROJECT", id, "Priority changed from " + prevPriority + " to " + proj.getPriority().getLabel());
        }
        return Result.ok("Project updated successfully.", id);
    }

    public Result changeStatus(User actor, long id, String statusStr) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to change this project.");
        ProjectStatus status;
        try { status = ProjectStatus.valueOf(statusStr); } catch (Exception e) { return Result.fail("Invalid status."); }
        if (proj.getStatus() == status) return Result.ok("Project status unchanged.", id);
        projectDao.updateStatus(id, status);
        logDao.log(actor.getId(), "PROJECT_STATUS_CHANGED", "PROJECT", id, "Status changed from " + proj.getStatus().getLabel() + " to " + status.getLabel());
        return Result.ok("Project status updated.", id);
    }

    public Result archive(User actor, long id) {
        Optional<Project> existing = projectDao.findById(id);
        if (existing.isEmpty()) return Result.fail("Project not found.");
        Project proj = existing.get();
        if (!canManage(actor, proj)) return Result.fail("You are not authorised to archive this project.");
        if (proj.isArchived()) return Result.fail("Project is already archived.");
        projectDao.setArchived(id, true, proj.getStatus(), actor.getId());
        logDao.log(actor.getId(), "PROJECT_ARCHIVED", "PROJECT", id, "Archived project " + proj.getProjectCode() + " (previous status: " + proj.getStatus().getLabel() + ")");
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
            if (p.getClientUserId() != null) return actor.getId().equals(p.getClientUserId());
            String company = actor.getCompanyName();
            return company != null && !company.isBlank() && company.equalsIgnoreCase(p.getClientName());
        }
        return false;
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
        } else {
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

    public ProjectDao getProjectDao() { return projectDao; }
    public UserDao getUserDao() { return userDao; }
    public ActivityLogDao getLogDao() { return logDao; }
}
