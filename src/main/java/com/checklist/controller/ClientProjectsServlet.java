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
            req.setAttribute("project", opt.get());
            req.getRequestDispatcher("/WEB-INF/views/client/project-view.jsp").forward(req, resp);
            return;
        }
        resp.sendError(404);
    }
}
