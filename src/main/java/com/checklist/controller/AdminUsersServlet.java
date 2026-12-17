package com.checklist.controller;

import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.PasswordResetService;
import com.checklist.service.UserService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet(name = "AdminUsersServlet", urlPatterns = {"/admin/users", "/admin/users/*"})
public class AdminUsersServlet extends HttpServlet {
    private final UserService userService = new UserService();
    private final PasswordResetService resetService = new PasswordResetService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getPathInfo();
        req.setAttribute("activeNav", "users");
        FlashUtil.moveToRequest(req);

        if (path == null || "/".equals(path)) {
            list(req, resp);
            return;
        }
        if ("/new".equals(path)) {
            req.setAttribute("mode", "create");
            req.setAttribute("formAction", req.getContextPath() + "/admin/users");
            req.getRequestDispatcher("/WEB-INF/views/admin/user-form.jsp").forward(req, resp);
            return;
        }
        if (path.matches("^/\\d+$")) {
            view(req, resp, Long.parseLong(path.substring(1)));
            return;
        }
        if (path.matches("^/\\d+/edit$")) {
            editForm(req, resp, Long.parseLong(path.split("/")[1]));
            return;
        }
        resp.sendError(404);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getPathInfo();
        User actor = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        if (path == null || "/".equals(path)) {
            // create
            Map<String, String> p = paramMap(req);
            UserService.Result r = userService.create(actor, p);
            if (!r.ok) {
                req.setAttribute("activeNav", "users");
                req.setAttribute("mode", "create");
                req.setAttribute("formAction", req.getContextPath() + "/admin/users");
                req.setAttribute("errorMessage", r.message);
                req.setAttribute("form", p);
                req.getRequestDispatcher("/WEB-INF/views/admin/user-form.jsp").forward(req, resp);
                return;
            }
            FlashUtil.set(req.getSession(), "success", r.message);
            resp.sendRedirect(req.getContextPath() + "/admin/users");
            return;
        }
        if (path.matches("^/\\d+/edit$")) {
            long id = Long.parseLong(path.split("/")[1]);
            Map<String, String> p = paramMap(req);
            UserService.Result r = userService.update(actor, id, p);
            if (!r.ok) {
                req.setAttribute("activeNav", "users");
                req.setAttribute("mode", "edit");
                req.setAttribute("formAction", req.getContextPath() + "/admin/users/" + id + "/edit");
                req.setAttribute("errorMessage", r.message);
                req.setAttribute("form", p);
                req.setAttribute("userId", id);
                req.getRequestDispatcher("/WEB-INF/views/admin/user-form.jsp").forward(req, resp);
                return;
            }
            FlashUtil.set(req.getSession(), "success", r.message);
            resp.sendRedirect(req.getContextPath() + "/admin/users/" + id);
            return;
        }
        if (path.matches("^/\\d+/status$")) {
            long id = Long.parseLong(path.split("/")[1]);
            boolean active = "true".equals(req.getParameter("active"));
            UserService.Result r = userService.toggleStatus(actor, id, active);
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            String returnTo = req.getParameter("returnTo");
            if (returnTo != null && returnTo.startsWith("/admin/users")) {
                resp.sendRedirect(req.getContextPath() + returnTo);
            } else {
                resp.sendRedirect(req.getContextPath() + "/admin/users");
            }
            return;
        }
        if (path.matches("^/\\d+/recovery-code$")) {
            long id = Long.parseLong(path.split("/")[1]);
            PasswordResetService.Result r = resetService.generateRecoveryCode(actor, id);
            if (r.ok) {
                req.getSession().setAttribute("recoveryCodeOnce", r.code);
                req.getSession().setAttribute("recoveryCodeForUserId", id);
                FlashUtil.set(req.getSession(), "success", r.message);
            } else {
                FlashUtil.set(req.getSession(), "error", r.message);
            }
            resp.sendRedirect(req.getContextPath() + "/admin/users/" + id);
            return;
        }
        resp.sendError(404);
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String q = ValidationUtil.trim(req.getParameter("q"));
        String role = ValidationUtil.trim(req.getParameter("role"));
        String status = ValidationUtil.trim(req.getParameter("status"));
        String sort = ValidationUtil.trim(req.getParameter("sort"));
        List<User> users = userService.getUserDao().findAll(q, role, status, sort);
        req.setAttribute("users", users);
        req.setAttribute("q", q);
        req.setAttribute("roleFilter", role);
        req.setAttribute("statusFilter", status);
        req.setAttribute("sort", sort == null ? "newest" : sort);
        req.setAttribute("totalCount", users.size());
        req.getRequestDispatcher("/WEB-INF/views/admin/users.jsp").forward(req, resp);
    }

    private void view(HttpServletRequest req, HttpServletResponse resp, long id) throws ServletException, IOException {
        User u = userService.getUserDao().findById(id).orElse(null);
        if (u == null) { resp.sendError(404); return; }
        req.setAttribute("userRecord", u);
        req.setAttribute("activities", userService.getLogDao().recentForEntity("USER", id, 10));
        HttpSession session = req.getSession(false);
        if (session != null) {
            Object code = session.getAttribute("recoveryCodeOnce");
            Object forId = session.getAttribute("recoveryCodeForUserId");
            if (code != null && forId instanceof Long && ((Long) forId) == id) {
                req.setAttribute("recoveryCodeOnce", code);
            }
            session.removeAttribute("recoveryCodeOnce");
            session.removeAttribute("recoveryCodeForUserId");
        }
        req.getRequestDispatcher("/WEB-INF/views/admin/user-view.jsp").forward(req, resp);
    }

    private void editForm(HttpServletRequest req, HttpServletResponse resp, long id) throws ServletException, IOException {
        User u = userService.getUserDao().findById(id).orElse(null);
        if (u == null) { resp.sendError(404); return; }
        req.setAttribute("mode", "edit");
        req.setAttribute("formAction", req.getContextPath() + "/admin/users/" + id + "/edit");
        req.setAttribute("userId", id);
        java.util.Map<String, String> form = new java.util.HashMap<>();
        form.put("fullName", u.getFullName());
        form.put("email", u.getEmail());
        form.put("phone", u.getPhone());
        form.put("employeeId", u.getEmployeeId());
        form.put("department", u.getDepartment());
        form.put("designation", u.getDesignation());
        form.put("companyName", u.getCompanyName());
        form.put("role", u.getRole().name());
        form.put("status", u.isActive() ? "ACTIVE" : "INACTIVE");
        req.setAttribute("form", form);
        req.getRequestDispatcher("/WEB-INF/views/admin/user-form.jsp").forward(req, resp);
    }

    private Map<String, String> paramMap(HttpServletRequest req) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (String k : java.util.List.of("fullName","email","phone","employeeId","department","designation","companyName","role","status","password")) {
            m.put(k, req.getParameter(k));
        }
        return m;
    }
}
