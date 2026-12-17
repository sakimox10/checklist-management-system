package com.checklist.filter;

import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebFilter("/*")
public class AuthFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());
        if (path.isEmpty()) path = "/";

        boolean isPublic = path.equals("/login") || path.equals("/forgot-password") || path.startsWith("/assets/") || path.equals("/error");
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute(AuthService.SESSION_USER);

        if (isPublic) {
            // if logged in and hitting login/forgot-password page, redirect to dashboard
            if (user != null && (path.equals("/login") || path.equals("/forgot-password"))) {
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
        if (!user.isActive()) {
            session.invalidate();
            resp.sendRedirect(ctx + "/login?inactive=1");
            return;
        }

        // role-based access
        if (path.startsWith("/admin") && user.getRole() != Role.ADMIN) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to access the admin area.");
            req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
            return;
        }
        if (path.startsWith("/manager") && user.getRole() != Role.MANAGER) {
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
        // settings is internal/admin-manager-employee only; profile is allowed for all roles
        if (path.equals("/settings") && user.getRole() == Role.CLIENT) {
            resp.setStatus(403);
            req.setAttribute("errorMessage", "You do not have permission to access this page.");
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
