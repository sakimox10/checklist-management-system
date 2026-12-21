package com.checklist.controller;

import com.checklist.model.Project;
import com.checklist.model.ProjectPriority;
import com.checklist.model.ProjectStatus;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.ProjectService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(name = "ManagerProjectsServlet", urlPatterns = {"/manager/projects", "/manager/projects/*"})
public class ManagerProjectsServlet extends HttpServlet {
    private final ProjectService projectService = new ProjectService();
    private final com.checklist.service.CallService callService = new com.checklist.service.CallService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getPathInfo();
        req.setAttribute("activeNav", "projects");
        FlashUtil.moveToRequest(req);
        User actor = (User) req.getSession().getAttribute(AuthService.SESSION_USER);

        if (path == null || "/".equals(path)) { list(req, resp, actor); return; }
        if ("/new".equals(path)) { newForm(req, resp, actor); return; }
        if (path.matches("^/\\d+$")) { view(req, resp, actor, Long.parseLong(path.substring(1))); return; }
        if (path.matches("^/\\d+/edit$")) { editForm(req, resp, actor, Long.parseLong(path.split("/")[1])); return; }
        resp.sendError(404);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getPathInfo();
        User actor = (User) req.getSession().getAttribute(AuthService.SESSION_USER);

        if (path == null || "/".equals(path)) {
            Map<String, String> p = paramMap(req);
            java.util.List<Long> team = longs(req.getParameterValues("teamUserId"));
            com.checklist.model.ClientCall fromCall = callFor(actor, req.getParameter("fromCall"));
            ProjectService.Result r = projectService.create(actor, p);
            if (!r.ok) {
                teamAttrs(req, team);
                if (fromCall != null) req.setAttribute("fromCall", fromCall);
                req.setAttribute("activeNav", "projects");
                req.setAttribute("mode", "create");
                req.setAttribute("formAction", req.getContextPath() + "/manager/projects");
                req.setAttribute("errorMessage", r.message);
                req.setAttribute("form", p);
                req.setAttribute("managers", projectService.getUserDao().findManagers());
                req.setAttribute("clients", projectService.getUserDao().findActiveByRole(com.checklist.model.Role.CLIENT));
                req.setAttribute("generatedCode", projectService.getProjectDao().nextProjectCode());
                req.getRequestDispatcher("/WEB-INF/views/manager/project-form.jsp").forward(req, resp);
                return;
            }
            StringBuilder msg = new StringBuilder(r.message);
            boolean problem = false;
            if (!team.isEmpty()) {
                ProjectService.Result t = projectService.addMembers(actor, r.id, team);
                msg.append(' ').append(t.message);
                problem |= !t.ok;
            }
            if (fromCall != null) {
                com.checklist.service.CallService.Result a = callService.attach(actor, fromCall.getId(), r.id);
                msg.append(' ').append(a.ok ? "The approved requirements from \"" + fromCall.getTitle() + "\" are on the project." : a.message);
                problem |= !a.ok;
            }
            FlashUtil.set(req.getSession(), problem ? "info" : "success", msg.toString());
            resp.sendRedirect(req.getContextPath() + "/manager/projects/" + r.id);
            return;
        }
        if (path.matches("^/\\d+/edit$")) {
            long id = Long.parseLong(path.split("/")[1]);
            Map<String, String> p = paramMap(req);
            ProjectService.Result r = projectService.update(actor, id, p);
            if (!r.ok) {
                Project existing = projectService.getProjectDao().findById(id).orElse(null);
                if (existing == null) { resp.sendError(404); return; }
                if (!projectService.canManage(actor, existing)) { resp.sendError(403); return; }
                req.setAttribute("activeNav", "projects");
                req.setAttribute("mode", "edit");
                req.setAttribute("formAction", req.getContextPath() + "/manager/projects/" + id + "/edit");
                req.setAttribute("errorMessage", r.message);
                req.setAttribute("form", p);
                req.setAttribute("projectId", id);
                req.setAttribute("projectCode", existing.getProjectCode());
                req.setAttribute("savedStatus", existing.getStatus());
                req.setAttribute("managers", projectService.getUserDao().findManagers());
                req.setAttribute("clients", projectService.getUserDao().findActiveByRole(com.checklist.model.Role.CLIENT));
                req.getRequestDispatcher("/WEB-INF/views/manager/project-form.jsp").forward(req, resp);
                return;
            }
            boolean noChange = ProjectService.MSG_NO_CHANGES.equals(r.message);
            FlashUtil.set(req.getSession(), noChange ? "info" : "success", r.message);
            if (noChange) { resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id + "/edit"); return; }
            resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id);
            return;
        }
        if (path.matches("^/\\d+/status$")) {
            long id = Long.parseLong(path.split("/")[1]);
            ProjectService.Result r = projectService.changeStatus(actor, id, req.getParameter("status"));
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            String returnTo = req.getParameter("returnTo");
            if (returnTo != null && returnTo.startsWith("/manager/projects")) {
                resp.sendRedirect(req.getContextPath() + returnTo);
            } else {
                resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id);
            }
            return;
        }
        if (path.matches("^/\\d+/archive$")) {
            long id = Long.parseLong(path.split("/")[1]);
            ProjectService.Result r = projectService.archive(actor, id, req.getParameter("archiveReason"), req.getParameter("archiveComment"));
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            resp.sendRedirect(req.getContextPath() + (r.ok ? "/manager/projects" : "/manager/projects/" + id));
            return;
        }
        if (path.matches("^/\\d+/restore$")) {
            long id = Long.parseLong(path.split("/")[1]);
            ProjectService.Result r = projectService.unarchive(actor, id);
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id);
            return;
        }
        if (path.matches("^/\\d+/members$")) {
            long id = Long.parseLong(path.split("/")[1]);
            String[] raw = req.getParameterValues("userId");
            java.util.List<Long> userIds = new java.util.ArrayList<>();
            if (raw != null) for (String v : raw) { Long uid = ValidationUtil.parseLong(v); if (uid != null) userIds.add(uid); }
            ProjectService.Result r = projectService.addMembers(actor, id, userIds);
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id + "#team");
            return;
        }
        if (path.matches("^/\\d+/members/\\d+/remove$")) {
            String[] parts = path.split("/");
            long id = Long.parseLong(parts[1]);
            ProjectService.Result r = projectService.removeMember(actor, id, Long.parseLong(parts[3]));
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            resp.sendRedirect(req.getContextPath() + "/manager/projects/" + id + "#team");
            return;
        }
        resp.sendError(404);
    }

    private void list(HttpServletRequest req, HttpServletResponse resp, User actor) throws ServletException, IOException {
        String q = ValidationUtil.trim(req.getParameter("q"));
        String status = ValidationUtil.trim(req.getParameter("status"));
        String priority = ValidationUtil.trim(req.getParameter("priority"));
        String from = ValidationUtil.trim(req.getParameter("deadlineFrom"));
        if (from == null) from = ValidationUtil.trim(req.getParameter("from"));
        String to = ValidationUtil.trim(req.getParameter("deadlineTo"));
        if (to == null) to = ValidationUtil.trim(req.getParameter("to"));
        String archived = ValidationUtil.trim(req.getParameter("archived"));
        String sort = ValidationUtil.trim(req.getParameter("sort"));
        String scope = ValidationUtil.trim(req.getParameter("scope"));
        boolean myOnly = "my".equalsIgnoreCase(scope);
        Long managerId = (actor.getRole().name().equals("ADMIN") && !myOnly) ? null : actor.getId();
        if (archived == null || archived.isBlank()) archived = "active";
        String client = ValidationUtil.trim(req.getParameter("client"));
        if (!"active".equalsIgnoreCase(archived) && !"archived".equalsIgnoreCase(archived) && !"all".equalsIgnoreCase(archived)) archived = "active";
        archived = archived.toLowerCase();
        List<Project> projects = projectService.getProjectDao().searchForUser(managerId, null, null, q, status, priority, from, to, archived, sort, client);
        req.setAttribute("clientFilter", client);
        req.setAttribute("clientNames", projectService.getProjectDao().distinctClients(managerId));
        req.setAttribute("projects", projects);
        req.setAttribute("q", q); req.setAttribute("statusFilter", status); req.setAttribute("priorityFilter", priority);
        req.setAttribute("deadlineFrom", from); req.setAttribute("deadlineTo", to); req.setAttribute("archivedFilter", archived);
        req.setAttribute("sort", sort);
        req.setAttribute("myOnly", myOnly);
        req.setAttribute("statuses", ProjectStatus.values());
        req.setAttribute("priorities", ProjectPriority.values());
        req.setAttribute("totalCount", projects.size());
        req.setAttribute("activeNav", "archived".equalsIgnoreCase(archived) ? "projects-archived" : "projects");
        req.getRequestDispatcher("/WEB-INF/views/manager/projects.jsp").forward(req, resp);
    }

    private void newForm(HttpServletRequest req, HttpServletResponse resp, User actor) throws ServletException, IOException {
        req.setAttribute("mode", "create");
        req.setAttribute("formAction", req.getContextPath() + "/manager/projects");
        req.setAttribute("managers", projectService.getUserDao().findManagers());
        req.setAttribute("clients", projectService.getUserDao().findActiveByRole(com.checklist.model.Role.CLIENT));
        Map<String, String> form = new HashMap<>();
        form.put("managerId", String.valueOf(actor.getId()));
        form.put("department", actor.getDepartment());
        form.put("status", "NOT_STARTED");
        form.put("priority", "MEDIUM");
        com.checklist.model.ClientCall fromCall = callFor(actor, req.getParameter("fromCall"));
        if (fromCall != null) {
            form.putAll(callService.projectPrefill(fromCall));
            req.setAttribute("fromCall", fromCall);
        }
        req.setAttribute("form", form);
        teamAttrs(req, java.util.List.of());
        req.setAttribute("generatedCode", projectService.getProjectDao().nextProjectCode());
        req.getRequestDispatcher("/WEB-INF/views/manager/project-form.jsp").forward(req, resp);
    }

    /** An approved call this manager may turn into a project, or null. */
    private com.checklist.model.ClientCall callFor(User actor, String idText) {
        Long id = ValidationUtil.parseLong(idText);
        if (id == null) return null;
        com.checklist.model.ClientCall c = callService.getDao().findById(id);
        if (c == null || !callService.canEdit(actor, c) || c.getStatus() != com.checklist.model.CallStatus.APPROVED || c.getProjectId() != null) return null;
        return c;
    }

    /** Every active employee with their other projects and open items, for the Team section of the new-project form. */
    private void teamAttrs(HttpServletRequest req, java.util.List<Long> picked) {
        req.setAttribute("allEmployees", projectService.getMemberDao().activeEmployees());
        req.setAttribute("workload", projectService.getMemberDao().workload(null));
        req.setAttribute("pickedTeam", new java.util.HashSet<>(picked));
    }

    private static java.util.List<Long> longs(String[] raw) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        if (raw != null) for (String v : raw) { Long x = ValidationUtil.parseLong(v); if (x != null) out.add(x); }
        return out;
    }

    private void view(HttpServletRequest req, HttpServletResponse resp, User actor, long id) throws ServletException, IOException {
        Project p = projectService.getProjectDao().findById(id).orElse(null);
        if (p == null) { resp.sendError(404); return; }
        if (!projectService.canView(actor, p)) { resp.sendError(403); return; }
        req.setAttribute("project", p);
        req.setAttribute("activities", projectService.getLogDao().recentForEntity("PROJECT", id, 20));
        req.setAttribute("members", projectService.getMemberDao().members(id));
        req.setAttribute("canManage", projectService.canManage(actor, p));
        if (projectService.canManage(actor, p)) {
            java.util.List<com.checklist.model.User> members = projectService.getMemberDao().members(id);
            java.util.Set<Long> memberIds = new java.util.HashSet<>();
            for (com.checklist.model.User m : members) memberIds.add(m.getId());
            req.setAttribute("memberIds", memberIds);
            req.setAttribute("allEmployees", projectService.getMemberDao().activeEmployees());
            req.setAttribute("workload", projectService.getMemberDao().workload(id));
        }
        req.setAttribute("projectCalls", callService.getDao().forProject(id));
        req.setAttribute("canUploadCall", actor.getRole() == com.checklist.model.Role.MANAGER && projectService.canManage(actor, p) && !p.isArchived());
        if (actor.getRole() == com.checklist.model.Role.MANAGER) {
            req.setAttribute("uploadProject", p);
            req.setAttribute("today", java.time.LocalDate.now().toString());
            req.setAttribute("maxMb", com.checklist.ai.AiSettings.maxUploadMb());
        }
        if (p.getClientUserId() != null) projectService.getUserDao().findById(p.getClientUserId()).ifPresent(cu -> req.setAttribute("clientAccount", cu));
        com.checklist.dao.ChecklistItemDao itemDao = new com.checklist.dao.ChecklistItemDao();
        java.util.List<com.checklist.model.ChecklistItem> clItems = itemDao.forProject(id);
        req.setAttribute("checklistItems", clItems);
        req.setAttribute("checklistStatuses", com.checklist.model.ChecklistStatus.values());
        java.util.Set<Long> applied = new java.util.HashSet<>();
        for (com.checklist.model.ChecklistItem ci : clItems) if (ci.getTemplateId() != null) applied.add(ci.getTemplateId());
        req.setAttribute("appliedTemplateIds", applied);
        int[] prog = itemDao.progress(id, false);
        req.setAttribute("progress", prog);
        req.setAttribute("progressPercent", com.checklist.dao.ChecklistItemDao.percent(prog));
        if (projectService.canManage(actor, p)) req.setAttribute("templates", new com.checklist.dao.TemplateDao().findActive());
        req.setAttribute("archiveReasons", com.checklist.model.ArchiveReason.values());
        req.getRequestDispatcher("/WEB-INF/views/manager/project-view.jsp").forward(req, resp);
    }

    private void editForm(HttpServletRequest req, HttpServletResponse resp, User actor, long id) throws ServletException, IOException {
        Project p = projectService.getProjectDao().findById(id).orElse(null);
        if (p == null) { resp.sendError(404); return; }
        if (!projectService.canManage(actor, p)) { resp.sendError(403); return; }
        req.setAttribute("mode", "edit");
        req.setAttribute("formAction", req.getContextPath() + "/manager/projects/" + id + "/edit");
        req.setAttribute("projectId", id);
        req.setAttribute("projectCode", p.getProjectCode());
        req.setAttribute("savedStatus", p.getStatus());
        req.setAttribute("managers", projectService.getUserDao().findManagers());
        req.setAttribute("clients", projectService.getUserDao().findActiveByRole(com.checklist.model.Role.CLIENT));
        Map<String, String> form = new HashMap<>();
        form.put("clientUserId", p.getClientUserId() == null ? "" : String.valueOf(p.getClientUserId()));
        form.put("projectName", p.getProjectName());
        form.put("description", p.getDescription());
        form.put("projectCategory", p.getProjectCategory());
        form.put("clientName", p.getClientName());
        form.put("clientContactPerson", p.getClientContactPerson());
        form.put("clientEmail", p.getClientEmail());
        form.put("clientPhone", p.getClientPhone());
        form.put("startDate", p.getStartDate() == null ? "" : p.getStartDate().toString());
        form.put("expectedCompletionDate", p.getExpectedCompletionDate() == null ? "" : p.getExpectedCompletionDate().toString());
        form.put("deadline", p.getDeadline() == null ? "" : p.getDeadline().toString());
        form.put("managerId", String.valueOf(p.getManagerId()));
        form.put("department", p.getDepartment());
        form.put("priority", p.getPriority().name());
        form.put("status", p.getStatus().name());
        req.setAttribute("form", form);
        req.getRequestDispatcher("/WEB-INF/views/manager/project-form.jsp").forward(req, resp);
    }

    private Map<String, String> paramMap(HttpServletRequest req) {
        Map<String, String> m = new HashMap<>();
        for (String k : List.of("projectName","description","projectCategory","clientName","clientContactPerson","clientEmail","clientPhone",
                "startDate","expectedCompletionDate","deadline","managerId","department","priority","status","clientUserId")) {
            m.put(k, req.getParameter(k));
        }
        return m;
    }
}
