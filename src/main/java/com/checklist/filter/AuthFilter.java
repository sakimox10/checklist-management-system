package com.checklist.filter;

import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.dao.UserDao;
import com.checklist.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebFilter("/*")
public class AuthFilter implements Filter {
    private final UserDao userDao = new UserDao();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        com.checklist.util.AuditContext.setIp(request.getRemoteAddr());
        try {
            filter(request, response, chain);
        } finally {
            com.checklist.util.AuditContext.clear();
        }
    }

    private void filter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());
        if (path.isEmpty()) path = "/";

        boolean isPublic = path.equals("/login") || path.equals("/forgot-password") || path.equals("/reset-password") || path.startsWith("/assets/") || path.equals("/error");
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute(AuthService.SESSION_USER);

        if (isPublic) {
            // if logged in and hitting login/forgot-password page, redirect to dashboard
            if (user != null && (path.equals("/login") || path.equals("/forgot-password") || path.equals("/reset-password"))) {
                resp.sendRedirect(ctx + dashboardFor(user.getRole()));
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if (user == null) {
            resp.sendRedirect(ctx + "/login");
            return;
        }
        // Reload from the database so deactivation and role changes take effect at once,
        // not only after the user signs out.
        User fresh = userDao.findById(user.getId()).orElse(null);
        if (fresh == null || !fresh.isActive()) {
            session.invalidate();
            resp.sendRedirect(ctx + "/login?inactive=1");
            return;
        }
        fresh.setPasswordHash(null); // no need to keep the hash in the session
        session.setAttribute(AuthService.SESSION_USER, fresh);
        user = fresh;

        // role-based access
        if (path.startsWith("/admin") && user.getRole() != Role.ADMIN) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to access the admin area.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        boolean adminOnProjects = user.getRole() == Role.ADMIN && path.startsWith("/manager/projects");
        if (path.startsWith("/manager") && user.getRole() != Role.MANAGER && !adminOnProjects) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to access the manager area.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        if (path.startsWith("/employee") && user.getRole() != Role.EMPLOYEE) {
            // keep strict: employee area only for employee
            resp.sendRedirect(ctx + dashboardFor(user.getRole()));
            return;
        }
        if (path.startsWith("/client") && user.getRole() != Role.CLIENT) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to access the client area.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        // Internal checklist pages are never open to clients
        if (path.startsWith("/checklist") && user.getRole() == Role.CLIENT) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to view internal checklist pages.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        // Central Audit Logs: Admin (everything) and Manager (own team/projects) only
        if (path.startsWith("/audit-logs") && user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to view audit logs.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        // Review Queue: reviewers only (Admin, Manager)
        if (path.startsWith("/reviews") && user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "Only managers and administrators can open the review queue.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        // Client calls: managers (and admins, read only). Employees see approved requirements on their project page; clients never.
        if ((path.equals("/calls") || path.startsWith("/calls/")) && user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "Only managers and administrators can open client calls.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }

        chain.doFilter(request, response);
    }

    public static String dashboardFor(Role role) {
        return switch (role) {
            case ADMIN -> "/admin/dashboard";
            case MANAGER -> "/manager/dashboard";
            case EMPLOYEE -> "/employee/home";
            case CLIENT -> "/client/dashboard";
        };
    }
}
