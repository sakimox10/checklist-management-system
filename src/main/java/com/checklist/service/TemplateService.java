package com.checklist.service;

import com.checklist.dao.TemplateDao;
import com.checklist.model.*;
import com.checklist.util.ValidationUtil;

import java.util.Map;

/** Admin-managed reusable checklist templates (sections and steps). */
public class TemplateService {
    private final TemplateDao dao = new TemplateDao();
    private final AuditService audit = new AuditService();

    public static class Result {
        public final boolean ok; public final String message; public final Long id;
        Result(boolean ok, String m, Long id) { this.ok = ok; this.message = m; this.id = id; }
        public static Result ok(String m, Long id) { return new Result(true, m, id); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    public TemplateDao getDao() { return dao; }

    private static boolean isAdmin(User u) { return u != null && u.getRole() == Role.ADMIN; }

    public Result create(User actor, Map<String, String> p) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        String name = ValidationUtil.trim(p.get("name"));
        if (ValidationUtil.isBlank(name)) return Result.fail("Template name is required.");
        if (name.length() > 150) return Result.fail("Template name must be 150 characters or fewer.");
        if (dao.nameExists(name, null)) return Result.fail("A template with this name already exists.");
        long id = dao.create(name, ValidationUtil.trim(p.get("description")), ValidationUtil.trim(p.get("category")), actor.getId());
        audit.entry(actor, "TEMPLATE_CREATED", AuditService.M_TEMPLATES).record("TEMPLATE", id).change(null, name).write();
        return Result.ok("Template created. Add sections and steps below.", id);
    }

    public Result update(User actor, long id, Map<String, String> p) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        ChecklistTemplate t = dao.findById(id);
        if (t == null) return Result.fail("Template not found.");
        String name = ValidationUtil.trim(p.get("name"));
        String desc = ValidationUtil.trim(p.get("description"));
        String cat = ValidationUtil.trim(p.get("category"));
        if (ValidationUtil.isBlank(name)) return Result.fail("Template name is required.");
        if (dao.nameExists(name, id)) return Result.fail("A template with this name already exists.");
        if (eq(name, t.getName()) && eq(desc, t.getDescription()) && eq(cat, t.getCategory()))
            return Result.ok(UserService.MSG_NO_CHANGES, id);
        dao.update(id, name, desc, cat);
        audit.entry(actor, "TEMPLATE_UPDATED", AuditService.M_TEMPLATES).record("TEMPLATE", id)
                .change("Name: " + t.getName() + "\nCategory: " + nz(t.getCategory()), "Name: " + name + "\nCategory: " + nz(cat)).write();
        return Result.ok(UserService.MSG_SAVED, id);
    }

    public Result setActive(User actor, long id, boolean active) { return setActive(actor, id, active, null); }

    /** Deactivating needs a reason (same junk-text check as user deactivation); it is kept on the template and in the audit log. */
    public Result setActive(User actor, long id, boolean active, String reason) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        ChecklistTemplate t = dao.findById(id);
        if (t == null) return Result.fail("Template not found.");
        if (t.isActive() == active) return Result.ok(UserService.MSG_NO_CHANGES, id);
        String clean = null;
        if (!active) {
            String err = UserService.validateReason(reason);
            if (err != null) return Result.fail(err);
            clean = reason.trim().replaceAll("\\s+", " ");
        }
        dao.setActive(id, active, clean, actor.getId());
        audit.entry(actor, active ? "TEMPLATE_ACTIVATED" : "TEMPLATE_DEACTIVATED", AuditService.M_TEMPLATES).record("TEMPLATE", id)
                .change(t.isActive() ? "Active" : "Inactive", active ? "Active" : "Inactive").reason(clean).details(t.getName()).write();
        return Result.ok(active ? "Template activated." : "Template deactivated. Projects that already use it keep their checklist.", id);
    }

    public Result addSection(User actor, long templateId, String name) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        if (dao.findById(templateId) == null) return Result.fail("Template not found.");
        name = ValidationUtil.trim(name);
        if (ValidationUtil.isBlank(name)) return Result.fail("Section name is required.");
        long id = dao.addSection(templateId, name);
        audit.entry(actor, "TEMPLATE_SECTION_ADDED", AuditService.M_TEMPLATES).record("TEMPLATE", templateId).change(null, name).write();
        return Result.ok("Section added.", id);
    }

    public Result renameSection(User actor, long templateId, long sectionId, String name) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        TemplateSection s = dao.findSection(sectionId);
        if (s == null || s.getTemplateId() != templateId) return Result.fail("Section not found.");
        name = ValidationUtil.trim(name);
        if (ValidationUtil.isBlank(name)) return Result.fail("Section name is required.");
        if (name.equals(s.getName())) return Result.ok(UserService.MSG_NO_CHANGES, templateId);
        dao.renameSection(sectionId, name);
        dao.touch(templateId);
        audit.entry(actor, "TEMPLATE_SECTION_RENAMED", AuditService.M_TEMPLATES).record("TEMPLATE", templateId).change(s.getName(), name).write();
        return Result.ok(UserService.MSG_SAVED, templateId);
    }

    public Result saveItem(User actor, long templateId, Long itemId, Map<String, String> p) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        if (dao.findById(templateId) == null) return Result.fail("Template not found.");
        Long sectionId = ValidationUtil.parseLong(p.get("sectionId"));
        TemplateSection s = sectionId == null ? null : dao.findSection(sectionId);
        if (s == null || s.getTemplateId() != templateId) return Result.fail("Choose a section for this step.");
        String title = ValidationUtil.trim(p.get("title"));
        if (ValidationUtil.isBlank(title)) return Result.fail("Step title is required.");
        if (title.length() > 255) return Result.fail("Step title must be 255 characters or fewer.");
        String desc = ValidationUtil.trim(p.get("description"));
        boolean evidence = "on".equals(p.get("evidenceRequired")) || "true".equals(p.get("evidenceRequired"));
        String notes = ValidationUtil.trim(p.get("evidenceNotes"));
        ProjectPriority pr;
        try { pr = ProjectPriority.valueOf(ValidationUtil.safe(p.get("priority")).toUpperCase()); }
        catch (IllegalArgumentException e) { pr = ProjectPriority.MEDIUM; }
        if (itemId == null) {
            long id = dao.addItem(templateId, sectionId, title, desc, evidence, notes, pr);
            audit.entry(actor, "TEMPLATE_STEP_ADDED", AuditService.M_TEMPLATES).record("TEMPLATE", templateId).change(null, title).write();
            return Result.ok("Step added.", id);
        }
        TemplateItem old = dao.findItem(itemId);
        if (old == null || old.getTemplateId() != templateId) return Result.fail("Step not found.");
        if (eq(title, old.getTitle()) && eq(desc, old.getDescription()) && evidence == old.isEvidenceRequired()
                && eq(notes, old.getEvidenceNotes()) && pr == old.getPriority() && sectionId.equals(old.getSectionId()))
            return Result.ok(UserService.MSG_NO_CHANGES, templateId);
        dao.updateItem(itemId, sectionId, title, desc, evidence, notes, pr);
        dao.touch(templateId);
        audit.entry(actor, "TEMPLATE_STEP_UPDATED", AuditService.M_TEMPLATES).record("TEMPLATE", templateId)
                .change(old.getTitle(), title).write();
        return Result.ok(UserService.MSG_SAVED, templateId);
    }

    public Result setItemActive(User actor, long templateId, long itemId, boolean active) { return setItemActive(actor, templateId, itemId, active, null); }

    public Result setItemActive(User actor, long templateId, long itemId, boolean active, String reason) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        TemplateItem it = dao.findItem(itemId);
        if (it == null || it.getTemplateId() != templateId) return Result.fail("Step not found.");
        if (it.isActive() == active) return Result.ok(UserService.MSG_NO_CHANGES, templateId);
        String clean = null;
        if (!active) {
            String err = UserService.validateReason(reason);
            if (err != null) return Result.fail(err);
            clean = reason.trim().replaceAll("\\s+", " ");
        }
        dao.setItemActive(itemId, active, clean, actor.getId());
        dao.touch(templateId);
        audit.entry(actor, active ? "TEMPLATE_STEP_ACTIVATED" : "TEMPLATE_STEP_DEACTIVATED", AuditService.M_TEMPLATES)
                .record("TEMPLATE", templateId).change(it.isActive() ? "Active" : "Inactive", active ? "Active" : "Inactive")
                .reason(clean).details(it.getTitle()).write();
        return Result.ok(active ? "Step activated." : "Step deactivated. It won't be copied to new projects.", templateId);
    }

    public Result move(User actor, long templateId, String kind, long id, int direction) {
        if (!isAdmin(actor)) return Result.fail("Only admins can manage templates.");
        boolean moved;
        if ("section".equals(kind)) {
            moved = dao.move("checklist_template_sections", "template_id", templateId, id, direction);
        } else {
            TemplateItem it = dao.findItem(id);
            if (it == null || it.getTemplateId() != templateId) return Result.fail("Step not found.");
            moved = dao.move("checklist_template_items", "section_id", it.getSectionId(), id, direction);
        }
        if (moved) dao.touch(templateId);
        return moved ? Result.ok("Order updated.", templateId) : Result.fail("It is already at the " + (direction < 0 ? "top." : "bottom."));
    }

    private static boolean eq(String a, String b) {
        return (a == null || a.isEmpty() ? "" : a).equals(b == null || b.isEmpty() ? "" : b);
    }
    private static String nz(String s) { return s == null ? "" : s; }
}
