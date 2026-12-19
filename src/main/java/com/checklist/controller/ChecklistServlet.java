package com.checklist.controller;

import com.checklist.dao.AuditLogDao;
import com.checklist.model.*;
import com.checklist.service.AuthService;
import com.checklist.service.ChecklistService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Internal checklist pages and actions for admins, managers and employees. Clients are refused by AuthFilter
 * and again here; every action re-checks permissions in ChecklistService.
 */
@WebServlet(name = "ChecklistServlet", urlPatterns = {"/checklist/*"})
@MultipartConfig(maxFileSize = 25L * 1024 * 1024, maxRequestSize = 26L * 1024 * 1024, fileSizeThreshold = 1024 * 1024) // DocumentService enforces the real 10 MB limit with a clear message
public class ChecklistServlet extends HttpServlet {
    private final ChecklistService service = new ChecklistService();
    private final AuditLogDao auditDao = new AuditLogDao();
    private final com.checklist.service.DocumentService docs = new com.checklist.service.DocumentService();

    private static User user(HttpServletRequest req) { return (User) req.getSession().getAttribute(AuthService.SESSION_USER); }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = user(req);
        if (u == null || u.getRole() == Role.CLIENT) { resp.sendError(403); return; }
        String path = req.getPathInfo();
        if (path != null && path.matches("^/items/\\d+$")) { item(req, resp, u, Long.parseLong(path.substring(7))); return; }
        if (path != null && path.matches("^/documents/\\d+/download$")) { download(req, resp, u, Long.parseLong(path.split("/")[2])); return; }
        resp.sendError(404);
    }

    private void item(HttpServletRequest req, HttpServletResponse resp, User u, long id) throws ServletException, IOException {
        ChecklistItem i = service.getDao().findById(id);
        if (i == null) { resp.sendError(404); return; }
        if (!service.canViewItem(u, i)) { resp.sendError(403); return; }
        Project p = service.project(i.getProjectId());
        FlashUtil.moveToRequest(req);
        boolean manage = service.canManage(u, p);
        req.setAttribute("activeNav", u.getRole() == Role.EMPLOYEE ? "work" : "projects");
        req.setAttribute("item", i);
        req.setAttribute("project", p);
        req.setAttribute("canManage", manage);
        req.setAttribute("isReviewer", service.isReviewer(u, p));
        req.setAttribute("isHolder", i.isAssignee(u.getId()));
        req.setAttribute("comments", service.getDao().comments(id));
        req.setAttribute("reviews", service.getDao().reviews(id));
        if (u.getRole() != Role.EMPLOYEE) req.setAttribute("history", auditDao.forRecord("CHECKLIST_ITEM", id, 50));
        if (manage) req.setAttribute("members", new com.checklist.dao.ProjectMemberDao().members(p.getId()));
        java.util.List<ChecklistDocument> visibleDocs = docs.visibleOnItem(u, i);
        req.setAttribute("documents", visibleDocs);
        com.checklist.model.ChecklistDocument autoTarget = docs.versionTarget(u, i, null);
        req.setAttribute("autoVersionDocId", autoTarget == null ? null : autoTarget.getId());
        java.util.Set<Long> replaceable = new java.util.HashSet<>();
        for (ChecklistDocument d : visibleDocs) if (docs.canReplaceForClient(u, d, p)) replaceable.add(d.getId());
        req.setAttribute("clientReplaceIds", replaceable);
        req.setAttribute("canUpload", docs.canUpload(u, i, p));
        req.getRequestDispatcher("/WEB-INF/views/checklist/item.jsp").forward(req, resp);
    }

    private void download(HttpServletRequest req, HttpServletResponse resp, User u, long docId) throws IOException {
        ChecklistDocument d = docs.getDao().findById(docId);
        if (d == null) { resp.sendError(404); return; }
        ChecklistItem i = service.getDao().findById(d.getItemId());
        Project p = service.project(d.getProjectId());
        if (!docs.canDownload(u, d, i, p)) { resp.sendError(403); return; }
        Integer vno = null;
        try { if (req.getParameter("v") != null) vno = Integer.valueOf(req.getParameter("v")); } catch (NumberFormatException e) { resp.sendError(404); return; }
        DocumentVersion v = vno == null ? d.getLatest() : docs.getDao().version(docId, vno);
        if (v == null) { resp.sendError(404); return; }
        sendFile(resp, docs, v);
        docs.auditDownload(u, d, v);
    }

    /** Streams a stored file as an attachment, never inline. */
    static void sendFile(HttpServletResponse resp, com.checklist.service.DocumentService docs, DocumentVersion v) throws IOException {
        java.nio.file.Path f;
        try { f = docs.fileFor(v); } catch (IOException e) { resp.sendError(404); return; }
        resp.setContentType(v.getContentType());
        resp.setContentLengthLong(java.nio.file.Files.size(f));
        String ascii = v.getOriginalName().replaceAll("[^A-Za-z0-9._ -]", "_");
        String utf = java.net.URLEncoder.encode(v.getOriginalName(), java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
        resp.setHeader("Content-Disposition", "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + utf);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "no-store");
        resp.setHeader("Content-Security-Policy", "default-src 'none'; sandbox");
        java.nio.file.Files.copy(f, resp.getOutputStream());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = user(req);
        if (u == null || u.getRole() == Role.CLIENT) { resp.sendError(403); return; }
        String path = req.getPathInfo();
        if (path == null) { resp.sendError(404); return; }
        String ctx = req.getContextPath();

        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/projects/(\\d+)/(apply-template|items)$").matcher(path);
        if (m.matches()) {
            long pid = Long.parseLong(m.group(1));
            ChecklistService.Result r = "apply-template".equals(m.group(2))
                    ? service.applyTemplates(u, pid, longs(req.getParameterValues("templateId")), req.getParameter("dueDate"))
                    : service.addItem(u, pid, params(req));
            flash(req, r);
            resp.sendRedirect(ctx + "/manager/projects/" + pid + "#checklist");
            return;
        }

        m = java.util.regex.Pattern.compile("^/documents/(\\d+)/(versions|visibility)$").matcher(path);
        if (m.matches()) {
            long docId = Long.parseLong(m.group(1));
            ChecklistDocument d = docs.getDao().findById(docId);
            if (d == null) { resp.sendError(404); return; }
            com.checklist.service.DocumentService.Result dr = "versions".equals(m.group(2))
                    ? docs.newVersion(u, docId, upload(req))
                    : docs.setClientVisible(u, docId, "1".equals(req.getParameter("visible")));
            flashDoc(req, dr);
            resp.sendRedirect(ctx + "/checklist/items/" + d.getItemId() + "#documents");
            return;
        }
        m = java.util.regex.Pattern.compile("^/items/(\\d+)/documents$").matcher(path);
        if (m.matches()) {
            long itemId = Long.parseLong(m.group(1));
            com.checklist.service.DocumentService.Result dr = docs.upload(u, itemId, req.getParameter("title"),
                    "1".equals(req.getParameter("clientVisible")), upload(req), req.getParameter("versionOf"));
            flashDoc(req, dr);
            String back = localReturn(req);
            resp.sendRedirect(back != null ? ctx + back : ctx + "/checklist/items/" + itemId + "#documents");
            return;
        }

        m = java.util.regex.Pattern.compile("^/items/(\\d+)/([a-z-]+)$").matcher(path);
        if (!m.matches()) { resp.sendError(404); return; }
        long id = Long.parseLong(m.group(1));
        String action = m.group(2);
        ChecklistItem before = service.getDao().findById(id);
        if (before == null) { resp.sendError(404); return; }
        ChecklistService.Result r;
        switch (action) {
            case "edit" -> r = service.editItem(u, id, params(req));
            case "move-up" -> r = service.move(u, id, -1);
            case "move-down" -> r = service.move(u, id, 1);
            case "assign" -> r = service.assign(u, id, longs(req.getParameterValues("userId")));
            case "unassign" -> r = service.unassign(u, id);
            case "claim" -> r = service.claim(u, id);
            case "release" -> r = service.release(u, id);
            case "start" -> r = service.start(u, id);
            case "submit" -> r = service.submit(u, id, req.getParameter("note"));
            case "comment" -> r = service.comment(u, id, req.getParameter("body"));
            case "start-review" -> r = service.startReview(u, id);
            case "review" -> r = service.review(u, id, req.getParameter("decision"), req.getParameter("comment"));
            case "complete" -> r = service.complete(u, id);
            case "not-applicable" -> r = service.markNotApplicable(u, id, req.getParameter("reason"));
            case "reopen" -> r = service.reopen(u, id);
            default -> { resp.sendError(404); return; }
        }
        flash(req, r);
        resp.sendRedirect(returnTo(req, ctx, before));
    }

    private static com.checklist.service.DocumentService.Upload upload(HttpServletRequest req) throws IOException, ServletException {
        Part part;
        try { part = req.getPart("file"); }
        catch (IllegalStateException e) { return new com.checklist.service.DocumentService.Upload("too-large", Long.MAX_VALUE, java.io.InputStream.nullInputStream()); }
        if (part == null) return null;
        return new com.checklist.service.DocumentService.Upload(part.getSubmittedFileName(), part.getSize(), part.getInputStream());
    }

    private static void flashDoc(HttpServletRequest req, com.checklist.service.DocumentService.Result r) {
        boolean info = r.ok && r.message != null && r.message.startsWith("No changes");
        FlashUtil.set(req.getSession(), !r.ok ? "error" : info ? "info" : "success", r.message);
    }

    private static void flash(HttpServletRequest req, ChecklistService.Result r) {
        boolean info = r.ok && r.message != null && r.message.startsWith("No changes");
        FlashUtil.set(req.getSession(), !r.ok ? "error" : info ? "info" : "success", r.message);
    }

    /** Only local paths are accepted as return targets. */
    private static String returnTo(HttpServletRequest req, String ctx, ChecklistItem i) {
        String rt = localReturn(req);
        return rt != null ? ctx + rt : ctx + "/checklist/items/" + i.getId();
    }

    /** The returnTo parameter if it is a safe in-app path, otherwise null. */
    private static String localReturn(HttpServletRequest req) {
        String rt = req.getParameter("returnTo");
        if (rt != null && rt.matches("^/(manager|employee|checklist)/[A-Za-z0-9/_\\-?=&#]*$") && !rt.contains("//")) return rt;
        return null;
    }

    private static java.util.List<Long> longs(String[] raw) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        if (raw != null) for (String v : raw) { Long x = ValidationUtil.parseLong(v); if (x != null) out.add(x); }
        return out;
    }

    private static Map<String, String> params(HttpServletRequest req) {
        Map<String, String> m = new HashMap<>();
        for (String k : new String[]{"title", "section", "description", "priority", "dueDate", "evidenceRequired", "evidenceNotes", "clientVisible"})
            m.put(k, req.getParameter(k));
        return m;
    }
}
