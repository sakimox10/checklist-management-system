package com.checklist.controller;

import com.checklist.dao.ChecklistItemDao;
import com.checklist.dao.ProjectDao;
import com.checklist.model.ChecklistItem;
import com.checklist.model.ChecklistStatus;
import com.checklist.model.Project;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.ProjectService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Employee workspace. AuthFilter limits /employee/* to employees; project pages also require team membership. */
@WebServlet(name = "EmployeeHomeServlet", urlPatterns = {"/employee/home", "/employee/projects", "/employee/projects/*", "/employee/uploads"})
public class EmployeeHomeServlet extends HttpServlet {
    private final ChecklistItemDao items = new ChecklistItemDao();
    private final ProjectDao projectDao = new ProjectDao();
    private final ProjectService projectService = new ProjectService();
    private final com.checklist.service.DocumentService documents = new com.checklist.service.DocumentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        FlashUtil.moveToRequest(req);
        String sp = req.getServletPath();
        String path = req.getPathInfo();
        if ("/employee/home".equals(sp)) { home(req, resp, u); return; }
        if ("/employee/uploads".equals(sp)) {
            req.setAttribute("activeNav", "uploads");
            List<com.checklist.model.DocumentVersion> ups = new com.checklist.dao.DocumentDao().uploadedBy(u.getId());
            req.setAttribute("uploads", ups);
            Map<Long, String> upProjects = new LinkedHashMap<>();
            for (com.checklist.model.DocumentVersion v : ups) upProjects.putIfAbsent(v.getProjectId(), v.getProjectCode());
            req.setAttribute("uploadProjects", upProjects);
            req.getRequestDispatcher("/WEB-INF/views/employee/uploads.jsp").forward(req, resp);
            return;
        }
        if (path == null || "/".equals(path)) {
            req.setAttribute("activeNav", "my-projects");
            req.setAttribute("projects", withProgress(projectDao.forMember(u.getId(), false)));
            req.getRequestDispatcher("/WEB-INF/views/employee/projects.jsp").forward(req, resp);
            return;
        }
        if (path.matches("^/\\d+$")) {
            Project p = projectDao.findById(Long.parseLong(path.substring(1))).orElse(null);
            if (p == null) { resp.sendError(404); return; }
            if (!projectService.canView(u, p)) { resp.sendError(403); return; }
            req.setAttribute("activeNav", "my-projects");
            req.setAttribute("project", p);
            // approved requirements from client calls (never the recording, transcript or unapproved drafts)
            java.util.List<java.util.Map<String, Object>> approved = new java.util.ArrayList<>();
            for (com.checklist.model.ClientCall cc : new com.checklist.dao.ClientCallDao().approvedForProject(p.getId())) {
                approved.add(java.util.Map.of("call", cc, "sections", CallsServlet.sections(cc)));
            }
            req.setAttribute("approvedCalls", approved);
            List<ChecklistItem> rows = items.forProject(p.getId());
            req.setAttribute("checklistItems", rows);
            // Items this employee may add a document to (same rule as the item page's upload form)
            Set<Long> uploadable = new HashSet<>();
            Map<Long, List<com.checklist.model.ChecklistDocument>> uploadDocs = new HashMap<>();
            Map<Long, Long> uploadAuto = new HashMap<>();
            for (ChecklistItem it : rows) {
                if (!it.isAssignee(u.getId()) || !documents.canUpload(u, it, p)) continue;
                uploadable.add(it.getId());
                if (it.getDocumentCount() > 0) {
                    List<com.checklist.model.ChecklistDocument> ds = documents.visibleOnItem(u, it);
                    if (!ds.isEmpty()) uploadDocs.put(it.getId(), ds);
                    com.checklist.model.ChecklistDocument auto = documents.versionTarget(u, it, null);
                    if (auto != null) uploadAuto.put(it.getId(), auto.getId());
                }
            }
            req.setAttribute("uploadableIds", uploadable);
            req.setAttribute("uploadDocs", uploadDocs);
            req.setAttribute("uploadAuto", uploadAuto);
            int[] prog = items.progress(p.getId(), false);
            req.setAttribute("progress", prog);
            req.setAttribute("progressPercent", ChecklistItemDao.percent(prog));
            req.getRequestDispatcher("/WEB-INF/views/employee/project-view.jsp").forward(req, resp);
            return;
        }
        resp.sendError(404);
    }

    private void home(HttpServletRequest req, HttpServletResponse resp, User u) throws ServletException, IOException {
        req.setAttribute("activeNav", "home");
        List<ChecklistItem> mine = items.assignedTo(u.getId());
        List<ChecklistItem> working = filter(mine, s -> s == ChecklistStatus.ASSIGNED || s == ChecklistStatus.IN_PROGRESS);
        List<ChecklistItem> changes = filter(mine, s -> s == ChecklistStatus.CHANGES_REQUESTED);
        List<ChecklistItem> submitted = filter(mine, ChecklistStatus::isInReview);
        List<ChecklistItem> done = filter(mine, ChecklistStatus::isDone);
        LocalDate soon = LocalDate.now().plusDays(7);
        List<ChecklistItem> deadlines = mine.stream()
                .filter(i -> !i.getStatus().isClosed() && i.getDueDate() != null && !i.getDueDate().isAfter(soon))
                .sorted(Comparator.comparing(ChecklistItem::getDueDate)).collect(Collectors.toList());
        req.setAttribute("assigned", filter(mine, s -> s == ChecklistStatus.ASSIGNED));
        req.setAttribute("inProgress", filter(mine, s -> s == ChecklistStatus.IN_PROGRESS));
        req.setAttribute("working", working);
        req.setAttribute("changesRequested", changes);
        req.setAttribute("submitted", submitted);
        req.setAttribute("completed", done);
        req.setAttribute("deadlines", deadlines);
        req.setAttribute("available", items.availableFor(u.getId()));
        req.setAttribute("myProjects", withProgress(projectDao.forMember(u.getId(), false)));
        req.getRequestDispatcher("/WEB-INF/views/employee/home.jsp").forward(req, resp);
    }

    private List<Map<String, Object>> withProgress(List<Project> projects) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Project p : projects) {
            int[] prog = items.progress(p.getId(), false);
            Map<String, Object> m = new HashMap<>();
            m.put("project", p);
            m.put("total", prog[0]);
            m.put("percent", ChecklistItemDao.percent(prog));
            out.add(m);
        }
        return out;
    }

    private static List<ChecklistItem> filter(List<ChecklistItem> l, java.util.function.Predicate<ChecklistStatus> f) {
        return l.stream().filter(i -> f.test(i.getStatus())).collect(Collectors.toList());
    }
}
