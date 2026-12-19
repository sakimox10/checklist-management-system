package com.checklist.controller;

import com.checklist.model.ChecklistTemplate;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.TemplateService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Admin-only (AuthFilter guards /admin/*, and TemplateService checks the role again). */
@WebServlet(name = "AdminTemplatesServlet", urlPatterns = {"/admin/templates", "/admin/templates/*"})
public class AdminTemplatesServlet extends HttpServlet {
    private final TemplateService service = new TemplateService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("activeNav", "templates");
        FlashUtil.moveToRequest(req);
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) {
            String q = ValidationUtil.trim(req.getParameter("q"));
            String status = req.getParameter("status");
            req.setAttribute("q", q);
            req.setAttribute("statusFilter", status);
            String sort = ValidationUtil.trim(req.getParameter("sort"));
            req.setAttribute("sort", sort);
            req.setAttribute("templates", service.getDao().findAll(q, status, sort));
            req.getRequestDispatcher("/WEB-INF/views/admin/templates.jsp").forward(req, resp);
            return;
        }
        if (path.matches("^/\\d+$")) {
            ChecklistTemplate t = service.getDao().findFull(Long.parseLong(path.substring(1)), true);
            if (t == null) { resp.sendError(404); return; }
            req.setAttribute("template", t);
            req.getRequestDispatcher("/WEB-INF/views/admin/template-view.jsp").forward(req, resp);
            return;
        }
        resp.sendError(404);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User actor = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        String path = req.getPathInfo();
        String base = req.getContextPath() + "/admin/templates";
        if (path == null || "/".equals(path)) {
            TemplateService.Result r = service.create(actor, params(req));
            flash(req, r);
            resp.sendRedirect(r.ok ? base + "/" + r.id : base);
            return;
        }
        Matcher m = Pattern.compile("^/(\\d+)(/.*)?$").matcher(path);
        if (!m.matches()) { resp.sendError(404); return; }
        long tid = Long.parseLong(m.group(1));
        String rest = m.group(2) == null ? "" : m.group(2);
        TemplateService.Result r;
        Matcher mm;
        if ("/edit".equals(rest)) r = service.update(actor, tid, params(req));
        else if ("/activate".equals(rest)) r = service.setActive(actor, tid, true);
        else if ("/deactivate".equals(rest)) r = service.setActive(actor, tid, false, req.getParameter("reason"));
        else if ("/sections".equals(rest)) r = service.addSection(actor, tid, req.getParameter("name"));
        else if ((mm = Pattern.compile("^/sections/(\\d+)/rename$").matcher(rest)).matches())
            r = service.renameSection(actor, tid, Long.parseLong(mm.group(1)), req.getParameter("name"));
        else if ((mm = Pattern.compile("^/sections/(\\d+)/move-(up|down)$").matcher(rest)).matches())
            r = service.move(actor, tid, "section", Long.parseLong(mm.group(1)), "up".equals(mm.group(2)) ? -1 : 1);
        else if ("/items".equals(rest)) r = service.saveItem(actor, tid, null, params(req));
        else if ((mm = Pattern.compile("^/items/(\\d+)/edit$").matcher(rest)).matches())
            r = service.saveItem(actor, tid, Long.parseLong(mm.group(1)), params(req));
        else if ((mm = Pattern.compile("^/items/(\\d+)/(activate|deactivate)$").matcher(rest)).matches())
            r = service.setItemActive(actor, tid, Long.parseLong(mm.group(1)), "activate".equals(mm.group(2)), req.getParameter("reason"));
        else if ((mm = Pattern.compile("^/items/(\\d+)/move-(up|down)$").matcher(rest)).matches())
            r = service.move(actor, tid, "item", Long.parseLong(mm.group(1)), "up".equals(mm.group(2)) ? -1 : 1);
        else { resp.sendError(404); return; }
        flash(req, r);
        resp.sendRedirect(base + "/" + tid);
    }

    private static void flash(HttpServletRequest req, TemplateService.Result r) {
        boolean info = r.ok && r.message != null && r.message.startsWith("No changes");
        FlashUtil.set(req.getSession(), !r.ok ? "error" : info ? "info" : "success", r.message);
    }

    private static Map<String, String> params(HttpServletRequest req) {
        Map<String, String> m = new HashMap<>();
        for (String k : new String[]{"name", "description", "category", "sectionId", "title", "evidenceRequired", "evidenceNotes", "priority"})
            m.put(k, req.getParameter(k));
        return m;
    }
}
