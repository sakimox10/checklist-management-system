package com.checklist.controller;

import com.checklist.dao.ActivityLogDao;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "LogoutServlet", urlPatterns = {"/logout"})
public class LogoutServlet extends HttpServlet {
    private final ActivityLogDao logDao = new ActivityLogDao();
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            User u = (User) session.getAttribute(AuthService.SESSION_USER);
            if (u != null) {
                logDao.log(u.getId(), "LOGOUT", "USER", u.getId(), "User logged out");
                new com.checklist.service.AuditService().entry(u, "LOGOUT", com.checklist.service.AuditService.M_AUTH)
                        .record("USER", u.getId()).details("Signed out").write();
            }
            session.invalidate();
        }
        resp.sendRedirect(req.getContextPath() + "/login?logout=1");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // no-op GET to avoid accidental logout via link prefetch; redirect to login
        resp.sendRedirect(req.getContextPath() + "/login");
    }
}
