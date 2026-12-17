package com.checklist.controller;

import com.checklist.dao.ChecklistItemDao;
import com.checklist.dao.ProjectDao;
import com.checklist.model.Project;
import com.checklist.model.ProjectStatus;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(name = "ClientDashboardServlet", urlPatterns = {"/client/dashboard"})
public class ClientDashboardServlet extends HttpServlet {
    private final ProjectDao projectDao = new ProjectDao();
    private final ChecklistItemDao itemDao = new ChecklistItemDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        long uid = user.getId();
        String company = user.getCompanyName();

        req.setAttribute("activeNav", "dashboard");
        req.setAttribute("companyName", company);
        req.setAttribute("totalProjects", projectDao.countAllForClient(uid, company));
        req.setAttribute("activeProjects", projectDao.countByStatusForClient(uid, company, ProjectStatus.IN_PROGRESS));
        req.setAttribute("completedProjects", projectDao.countByStatusForClient(uid, company, ProjectStatus.COMPLETED));
        req.setAttribute("onHoldProjects", projectDao.countByStatusForClient(uid, company, ProjectStatus.ON_HOLD));

        List<Project> recent = projectDao.recentForClient(uid, company, 6);
        req.setAttribute("recentProjects", recent);
        // Client view of progress: only client-visible checklist items count. Projects with none show "No checklist yet".
        Map<Long, Integer> progress = new HashMap<>();
        for (Project p : recent) {
            int[] pr = itemDao.progress(p.getId(), true);
            if (pr[0] > 0) progress.put(p.getId(), ChecklistItemDao.percent(pr));
        }
        req.setAttribute("progressMap", progress);
        req.getRequestDispatcher("/WEB-INF/views/client/dashboard.jsp").forward(req, resp);
    }
}
