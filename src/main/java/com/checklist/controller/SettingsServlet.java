package com.checklist.controller;

import com.checklist.model.AlertType;
import com.checklist.model.User;
import com.checklist.service.AccountService;
import com.checklist.service.AlertService;
import com.checklist.service.AuditService;
import com.checklist.service.AuthService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;

/** Settings for every role: change password, and email alerts on or off. Personal details stay on the Profile page. */
@WebServlet(name = "SettingsServlet", urlPatterns = {"/settings", "/settings/password", "/settings/alerts"})
public class SettingsServlet extends HttpServlet {
    private final AccountService accounts = new AccountService();
    private final AlertService alerts = new AlertService();
    private final AuditService audit = new AuditService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!"/settings".equals(req.getServletPath())) { resp.sendRedirect(req.getContextPath() + "/settings"); return; }
        User u = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        req.setAttribute("activeNav", "settings");
        List<AlertType> types = AlertType.forRole(u.getRole());
        Map<String, Boolean> saved = alerts.saved(u.getId());
        Map<String, Boolean> on = new LinkedHashMap<>();
        for (AlertType t : types) on.put(t.name(), saved.getOrDefault(t.name(), true));
        req.setAttribute("alertTypes", types);
        req.setAttribute("alertOn", on);
        req.setAttribute("emailConfigured", alerts.emailConfigured());
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/settings.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        String sp = req.getServletPath();
        if ("/settings/password".equals(sp)) {
            AccountService.Result r = accounts.changePassword(u, req.getParameter("currentPassword"),
                    req.getParameter("newPassword"), req.getParameter("confirmPassword"));
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            resp.sendRedirect(req.getContextPath() + "/settings#password");
            return;
        }
        if ("/settings/alerts".equals(sp)) {
            String[] raw = req.getParameterValues("alert");
            Set<String> wanted = new HashSet<>(raw == null ? List.of() : Arrays.asList(raw));
            List<String> before = new ArrayList<>();
            for (AlertType t : AlertType.forRole(u.getRole())) if (alerts.isOn(u, t)) before.add(t.getLabel());
            int changed = alerts.savePrefs(u, wanted);
            if (changed == 0) {
                FlashUtil.set(req.getSession(), "info", "No changes detected. Nothing to update.");
            } else {
                List<String> after = new ArrayList<>();
                for (AlertType t : AlertType.forRole(u.getRole())) if (alerts.isOn(u, t)) after.add(t.getLabel());
                audit.entry(u, "EMAIL_ALERTS_CHANGED", AuditService.M_USERS).record("USER", u.getId())
                        .change(before.isEmpty() ? "All off" : String.join(", ", before), after.isEmpty() ? "All off" : String.join(", ", after))
                        .write();
                FlashUtil.set(req.getSession(), "success", "Email alert settings saved.");
            }
            resp.sendRedirect(req.getContextPath() + "/settings#alerts");
            return;
        }
        resp.sendError(404);
    }
}
