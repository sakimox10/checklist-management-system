package com.checklist.controller;

import com.checklist.dao.ProjectDao;
import com.checklist.model.Project;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@WebServlet(name = "ClientProjectsServlet", urlPatterns = {"/client/projects", "/client/projects/*"})
public class ClientProjectsServlet extends HttpServlet {
    private final ProjectDao projectDao = new ProjectDao();
    private final com.checklist.dao.ChecklistItemDao itemDao = new com.checklist.dao.ChecklistItemDao();
    private final com.checklist.dao.DocumentDao docDao = new com.checklist.dao.DocumentDao();
    private final com.checklist.service.DocumentService docService = new com.checklist.service.DocumentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getPathInfo();
        req.setAttribute("activeNav", "projects");
        FlashUtil.moveToRequest(req);
        User user = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        long uid = user.getId();
        String company = user.getCompanyName();

        if (path == null || "/".equals(path)) {
            String q = ValidationUtil.trim(req.getParameter("q"));
            String status = ValidationUtil.trim(req.getParameter("status"));
            String sort = ValidationUtil.trim(req.getParameter("sort"));
            List<Project> projects = projectDao.searchForUser(null, uid, company, q, status, null, null, null, "active", sort);
            req.setAttribute("projects", projects);
            req.setAttribute("q", q);
            req.setAttribute("statusFilter", status);
            req.setAttribute("sort", sort == null ? "newest" : sort);
            req.setAttribute("totalCount", projects.size());
            req.getRequestDispatcher("/WEB-INF/views/client/projects.jsp").forward(req, resp);
            return;
        }
        if (path.matches("^/\\d+$")) {
            long id = Long.parseLong(path.substring(1));
            Optional<Project> opt = projectDao.findByIdForClient(id, uid, company);
            if (opt.isEmpty()) {
                // either not found or not owned by this client - do not leak existence
                resp.setStatus(403);
                req.setAttribute("errorMessage", "You do not have permission to view this project.");
                req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
                return;
            }
            Project pr = opt.get();
            req.setAttribute("project", pr);
            // Client view: client-visible items only, status only (no assignee names, comments or review notes)
            List<com.checklist.model.ChecklistItem> items = itemDao.forClient(id);
            int[] prog = itemDao.progress(id, true);
            req.setAttribute("clientItems", items);
            req.setAttribute("progress", prog);
            req.setAttribute("progressPercent", com.checklist.dao.ChecklistItemDao.percent(prog));
            req.setAttribute("clientDocuments", docDao.forClient(id));
            List<com.checklist.model.ChecklistItem> timeline = new java.util.ArrayList<>();
            for (com.checklist.model.ChecklistItem it : items) if (it.getStatus().isDone() && it.getReviewedAt() != null) timeline.add(it);
            timeline.sort(java.util.Comparator.comparing(com.checklist.model.ChecklistItem::getReviewedAt).reversed());
            req.setAttribute("timeline", timeline);
            req.getRequestDispatcher("/WEB-INF/views/client/project-view.jsp").forward(req, resp);
            return;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/(\\d+)/documents/(\\d+)$").matcher(path);
        if (m.matches()) {
            long pid = Long.parseLong(m.group(1));
            Optional<Project> opt = projectDao.findByIdForClient(pid, uid, company);
            com.checklist.model.ChecklistDocument d = docDao.findById(Long.parseLong(m.group(2)));
            com.checklist.model.ChecklistItem it = d == null ? null : itemDao.findById(d.getItemId());
            if (opt.isEmpty() || d == null || !docService.canClientDownload(user, d, it, opt.get())) {
                resp.setStatus(403);
                req.setAttribute("errorMessage", "You do not have permission to download this document.");
                req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
                return;
            }
            // clients always receive the latest approved version
            ChecklistServlet.sendFile(resp, docService, d.getLatest());
            docService.auditDownload(user, d, d.getLatest());
            return;
        }
        resp.sendError(404);
    }
}
