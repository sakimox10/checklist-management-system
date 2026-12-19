package com.checklist.controller;

import com.checklist.dao.AuditLogDao;
import com.checklist.model.AuditLog;
import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Central Audit Logs: read-only. Admin sees every record; a Manager sees their own actions and
 * records tied to projects they manage. Employees and Clients are refused (AuthFilter and here).
 * Separate from the per-project "Project Activity" section, which is unchanged.
 */
@WebServlet(name = "AuditLogsServlet", urlPatterns = {"/audit-logs"})
public class AuditLogsServlet extends HttpServlet {
    public static final int PAGE_SIZE = 10;
    private final AuditLogDao dao = new AuditLogDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        if (user == null || (user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER)) {
            resp.sendError(403);
            return;
        }
        AuditLogDao.Filter f = new AuditLogDao.Filter();
        f.scopeManagerId = user.getRole() == Role.MANAGER ? user.getId() : null;
        f.q = ValidationUtil.trim(req.getParameter("q"));
        f.module = ValidationUtil.trim(req.getParameter("module"));
        f.actorId = ValidationUtil.parseLong(req.getParameter("actor"));
        f.role = ValidationUtil.trim(req.getParameter("role"));
        f.action = ValidationUtil.trim(req.getParameter("action"));
        f.from = parseDate(req.getParameter("from"));
        f.to = parseDate(req.getParameter("to"));
        // "When" dropdown in the filter popup: today / last 7, 30 or 90 days
        String range = ValidationUtil.trim(req.getParameter("range"));
        if (range != null && range.matches("^(today|7d|30d|90d)$")) {
            LocalDate today = LocalDate.now();
            f.from = switch (range) { case "today" -> today; case "7d" -> today.minusDays(6); case "30d" -> today.minusDays(29); default -> today.minusDays(89); };
            f.to = null;
        } else range = null;
        f.sort = ValidationUtil.trim(req.getParameter("sort"));
        if (f.sort != null && !f.sort.matches("^(newest|oldest|name_asc|name_desc)$")) f.sort = null;
        String dateError = null;
        if (f.from != null && f.to != null && f.to.isBefore(f.from)) {
            dateError = "The 'to' date is before the 'from' date, so the date filter was ignored.";
            f.from = null; f.to = null;
        }

        int total = dao.count(f);
        int pages = Math.max(1, (int) Math.ceil(total / (double) PAGE_SIZE));
        int page = 1;
        try { page = Integer.parseInt(req.getParameter("page")); } catch (Exception ignored) { }
        if (page < 1) page = 1;
        if (page > pages) page = pages;
        int offset = (page - 1) * PAGE_SIZE;
        List<AuditLog> rows = dao.page(f, offset, PAGE_SIZE);

        // page number window: up to 7 numbers around the current page
        int start = Math.max(1, page - 3), end = Math.min(pages, start + 6);
        start = Math.max(1, end - 6);
        List<Integer> numbers = new ArrayList<>();
        for (int i = start; i <= end; i++) numbers.add(i);

        req.setAttribute("activeNav", "audit-logs");
        req.setAttribute("rows", rows);
        req.setAttribute("total", total);
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
        req.setAttribute("pageNumbers", numbers);
        req.setAttribute("fromRow", total == 0 ? 0 : offset + 1);
        req.setAttribute("toRow", offset + rows.size());
        req.setAttribute("modules", dao.distinctModules(f.scopeManagerId));
        req.setAttribute("actions", dao.distinctActions(f.scopeManagerId));
        req.setAttribute("actors", dao.distinctActors(f.scopeManagerId));
        req.setAttribute("q", f.q);
        req.setAttribute("moduleFilter", f.module);
        req.setAttribute("actorFilter", f.actorId == null ? "" : String.valueOf(f.actorId));
        req.setAttribute("roleFilter", f.role);
        req.setAttribute("actionFilter", f.action);
        req.setAttribute("fromFilter", f.from == null ? "" : f.from.toString());
        req.setAttribute("toFilter", f.to == null ? "" : f.to.toString());
        req.setAttribute("query", query(f, range));
        req.setAttribute("rangeFilter", range);
        req.setAttribute("sort", f.sort);
        req.setAttribute("scoped", f.scopeManagerId != null);
        if (dateError != null) req.setAttribute("infoMessage", dateError);
        req.getRequestDispatcher("/WEB-INF/views/audit-logs.jsp").forward(req, resp);
    }

    private static LocalDate parseDate(String v) {
        try { return v == null || v.isBlank() ? null : LocalDate.parse(v.trim()); } catch (Exception e) { return null; }
    }

    /** Filter part of the URL, reused by the pagination links. */
    private static String query(AuditLogDao.Filter f, String range) {
        StringBuilder b = new StringBuilder();
        add(b, "q", f.q); add(b, "module", f.module); add(b, "actor", f.actorId == null ? null : f.actorId.toString());
        add(b, "role", f.role); add(b, "action", f.action);
        if (range != null) add(b, "range", range);
        else { add(b, "from", f.from == null ? null : f.from.toString()); add(b, "to", f.to == null ? null : f.to.toString()); }
        add(b, "sort", f.sort);
        return b.toString();
    }

    private static void add(StringBuilder b, String k, String v) {
        if (v == null || v.isBlank()) return;
        b.append('&').append(k).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8));
    }
}
