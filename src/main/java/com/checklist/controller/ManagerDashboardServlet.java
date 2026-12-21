package com.checklist.controller;

import com.checklist.dao.ProjectDao;
import com.checklist.model.ProjectStatus;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.ProjectService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "ManagerDashboardServlet", urlPatterns = {"/manager/dashboard"})
public class ManagerDashboardServlet extends HttpServlet {
    private final ProjectDao projectDao = new ProjectDao();
    private final ProjectService projectService = new ProjectService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User actor = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        Long managerId = actor.getId();
        req.setAttribute("activeNav", "dashboard");
        req.setAttribute("totalProjects", projectDao.countAll(managerId));
        req.setAttribute("activeProjects", projectDao.countByStatus(managerId, ProjectStatus.IN_PROGRESS));
        req.setAttribute("completedProjects", projectDao.countByStatus(managerId, ProjectStatus.COMPLETED));
        req.setAttribute("onHoldProjects", projectDao.countByStatus(managerId, ProjectStatus.ON_HOLD));
        req.setAttribute("notStartedProjects", projectDao.countByStatus(managerId, ProjectStatus.NOT_STARTED));
        req.setAttribute("cancelledProjects", projectDao.countByStatus(managerId, ProjectStatus.CANCELLED));
        req.setAttribute("recentProjects", projectDao.recent(managerId, 6));
        req.setAttribute("recentUpdated", projectDao.recentlyUpdated(managerId, 5));
        req.setAttribute("upcomingDeadlines", projectDao.upcomingDeadlines(managerId, 5));
        req.setAttribute("callsWaiting", new com.checklist.dao.ClientCallDao().countWaitingReview(managerId));
        req.setAttribute("recentActivity", projectService.getLogDao().recentForManagerProjects(managerId, 8));
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/manager/dashboard.jsp").forward(req, resp);
    }
}
