package com.checklist.controller;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.UserDao;
import com.checklist.model.Role;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "AdminDashboardServlet", urlPatterns = {"/admin/dashboard"})
public class AdminDashboardServlet extends HttpServlet {
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("activeNav", "dashboard");
        req.setAttribute("totalUsers", userDao.countAll());
        req.setAttribute("activeUsers", userDao.countActive());
        req.setAttribute("inactiveUsers", userDao.countInactive());
        req.setAttribute("totalManagers", userDao.countByRole(Role.MANAGER));
        req.setAttribute("totalEmployees", userDao.countByRole(Role.EMPLOYEE));
        req.setAttribute("totalAdmins", userDao.countByRole(Role.ADMIN));
        req.setAttribute("totalClients", userDao.countByRole(Role.CLIENT));
        req.setAttribute("recentUsers", userDao.recent(6));
        req.setAttribute("recentActivity", logDao.recentForUserActions("USER", 8));
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(req, resp);
    }
}
