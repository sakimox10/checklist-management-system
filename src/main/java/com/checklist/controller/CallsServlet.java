package com.checklist.controller;

import com.checklist.ai.AiStatus;
import com.checklist.ai.TimeText;
import com.checklist.ai.Transcript;
import com.checklist.model.ClientCall;
import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.service.CallService;
import com.checklist.util.FlashUtil;
import com.checklist.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The "Client calls" pages (Manager menu; Admin can view). Employees and clients never reach these pages. */
@WebServlet(name = "CallsServlet", urlPatterns = {"/calls", "/calls/*"})
@MultipartConfig(maxFileSize = 2L * 1024 * 1024 * 1024, maxRequestSize = 2L * 1024 * 1024 * 1024 + 65536, fileSizeThreshold = 1024 * 1024)
public class CallsServlet extends HttpServlet {
    private final CallService calls = new CallService();

    private static User user(HttpServletRequest req) { return (User) req.getSession().getAttribute(AuthService.SESSION_USER); }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = user(req);
        if (u == null || (u.getRole() != Role.ADMIN && u.getRole() != Role.MANAGER)) { resp.sendError(403); return; }
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) { list(req, resp, u); return; }
        Matcher m = Pattern.compile("^/(\\d+)(/recording|/status)?$").matcher(path);
        if (!m.matches()) { resp.sendError(404); return; }
        ClientCall c = calls.getDao().findById(Long.parseLong(m.group(1)));
        if (c == null) { resp.sendError(404); return; }
        if (!calls.canView(u, c)) { resp.sendError(403); return; }
        if ("/recording".equals(m.group(2))) { recording(req, resp, c); return; }
        if ("/status".equals(m.group(2))) {
            resp.setContentType("application/json;charset=UTF-8");
            resp.setHeader("Cache-Control", "no-store");
            resp.getWriter().write("{\"status\":\"" + c.getStatus().name() + "\"}");
            return;
        }
        view(req, resp, u, c);
    }

    private void list(HttpServletRequest req, HttpServletResponse resp, User u) throws ServletException, IOException {
        List<ClientCall> all = calls.listFor(u);
        req.setAttribute("calls", all);
        boolean working = false;
        for (ClientCall c : all) if (c.getStatus().isWorking()) { working = true; break; }
        req.setAttribute("anyWorking", working);
        req.setAttribute("ai", AiStatus.get());
        req.setAttribute("canUpload", calls.canUpload(u));
        if (calls.canUpload(u)) {
            req.setAttribute("clients", new com.checklist.dao.UserDao().findActiveByRole(Role.CLIENT));
            req.setAttribute("myProjects", calls.attachableProjects(u));
        }
        req.setAttribute("today", java.time.LocalDate.now().toString());
        req.setAttribute("maxMb", com.checklist.ai.AiSettings.maxUploadMb());
        req.setAttribute("activeNav", "calls");
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/calls/list.jsp").forward(req, resp);
    }

    private void view(HttpServletRequest req, HttpServletResponse resp, User u, ClientCall c) throws ServletException, IOException {
        req.setAttribute("call", c);
        req.setAttribute("segments", Transcript.fromSaved(c.getTranscriptJson()).getSegments());
        req.setAttribute("canEdit", calls.canEdit(u, c));
        req.setAttribute("ai", AiStatus.get());
        if (calls.canEdit(u, c) && c.getProjectId() == null) req.setAttribute("myProjects", calls.attachableProjects(u));
        req.setAttribute("sections", sections(c));
        req.setAttribute("activeNav", "calls");
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/calls/view.jsp").forward(req, resp);
    }

    /** The draft's parts for the read-only view: each line split into its text and its call time. */
    public static List<Map<String, Object>> sections(ClientCall c) {
        String[][] parts = {
                {"requirements", "Requirements", c.getDraftRequirements()},
                {"documents", "Documents the client must provide", c.getDraftDocuments()},
                {"dates", "Dates and deadlines", c.getDraftDates()},
                {"questions", "Open questions", c.getDraftQuestions()}};
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] p : parts) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("key", p[0]);
            s.put("title", p[1]);
            s.put("raw", p[2] == null ? "" : p[2]);
            List<Map<String, Object>> items = new ArrayList<>();
            if (p[2] != null) for (String line : p[2].split("\n")) {
                if (line.isBlank()) continue;
                Map<String, Object> it = new LinkedHashMap<>();
                Matcher tm = TimeText.TAG.matcher(line);
                List<Map<String, Object>> times = new ArrayList<>();
                while (tm.find()) times.add(Map.of("label", tm.group().substring(1, tm.group().length() - 1), "seconds", TimeText.tagSeconds(tm)));
                it.put("text", TimeText.TAG.matcher(line).replaceAll("").strip());
                it.put("times", times);
                items.add(it);
            }
            s.put("items", items);
            out.add(s);
        }
        return out;
    }

    /** Streams the recording, with byte ranges so Safari and Chrome can jump to a time. */
    private void recording(HttpServletRequest req, HttpServletResponse resp, ClientCall c) throws IOException {
        Path f;
        try { f = CallService.recordingPath(c); } catch (IllegalStateException e) { resp.sendError(404); return; }
        if (!Files.isRegularFile(f)) { resp.sendError(404, "The recording file is missing."); return; }
        long len = Files.size(f);
        String type = getServletContext().getMimeType(f.getFileName().toString());
        if (type == null) type = "application/octet-stream";
        resp.setContentType(type);
        resp.setHeader("Accept-Ranges", "bytes");
        resp.setHeader("Cache-Control", "private, no-store");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        String safeName = c.getOriginalFileName().replaceAll("[^A-Za-z0-9._ -]", "_");
        resp.setHeader("Content-Disposition", "inline; filename=\"" + safeName + "\"");
        long start = 0, end = len - 1;
        String range = req.getHeader("Range");
        if (range != null) {
            Matcher m = Pattern.compile("^bytes=(\\d*)-(\\d*)$").matcher(range.trim());
            if (!m.matches() || (m.group(1).isEmpty() && m.group(2).isEmpty())) {
                resp.setHeader("Content-Range", "bytes */" + len);
                resp.sendError(416);
                return;
            }
            if (m.group(1).isEmpty()) { start = Math.max(0, len - Long.parseLong(m.group(2))); }
            else {
                start = Long.parseLong(m.group(1));
                if (!m.group(2).isEmpty()) end = Math.min(len - 1, Long.parseLong(m.group(2)));
            }
            if (start >= len || start > end) {
                resp.setHeader("Content-Range", "bytes */" + len);
                resp.sendError(416);
                return;
            }
            resp.setStatus(206);
            resp.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + len);
        }
        long count = end - start + 1;
        resp.setContentLengthLong(count);
        try (InputStream in = Files.newInputStream(f); OutputStream out = resp.getOutputStream()) {
            in.skipNBytes(start);
            byte[] buf = new byte[64 * 1024];
            long left = count;
            int n;
            while (left > 0 && (n = in.read(buf, 0, (int) Math.min(buf.length, left))) > 0) {
                out.write(buf, 0, n);
                left -= n;
            }
        } catch (IOException ignored) {
            // the browser stopped reading (normal when it jumps to another time)
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User u = user(req);
        if (u == null || (u.getRole() != Role.ADMIN && u.getRole() != Role.MANAGER)) { resp.sendError(403); return; }
        String ctx = req.getContextPath();
        String path = req.getPathInfo();
        if (path == null || "/".equals(path)) {
            Map<String, String> f = new HashMap<>();
            for (String k : List.of("clientUserId", "clientName", "callDate", "title", "projectId")) f.put(k, req.getParameter(k));
            CallService.Result r = calls.upload(u, f, upload(req));
            FlashUtil.set(req.getSession(), r.ok ? "success" : "error", r.message);
            String back = req.getParameter("returnTo");
            if (!r.ok && back != null && back.matches("^/manager/projects/\\d+$")) { resp.sendRedirect(ctx + back + "#calls"); return; }
            resp.sendRedirect(ctx + (r.ok ? "/calls/" + r.id : "/calls"));
            return;
        }
        Matcher m = Pattern.compile("^/(\\d+)/(draft|approve|ai|attach)$").matcher(path);
        if (!m.matches()) { resp.sendError(404); return; }
        long id = Long.parseLong(m.group(1));
        ClientCall c = calls.getDao().findById(id);
        if (c == null) { resp.sendError(404); return; }
        if (!calls.canView(u, c)) { resp.sendError(403); return; }
        Map<String, String> f = new HashMap<>();
        for (String k : CallService.DRAFT_FIELDS) f.put(k, req.getParameter(k));
        CallService.Result r = switch (m.group(2)) {
            case "draft" -> calls.saveDraft(u, id, f);
            case "approve" -> calls.approve(u, id, f);
            case "ai" -> calls.startAi(u, id);
            default -> calls.attach(u, id, ValidationUtil.parseLong(req.getParameter("projectId")));
        };
        boolean info = r.ok && com.checklist.service.UserService.MSG_NO_CHANGES.equals(r.message);
        FlashUtil.set(req.getSession(), info ? "info" : (r.ok ? "success" : "error"), r.message);
        resp.sendRedirect(ctx + "/calls/" + id);
    }

    private static CallService.Upload upload(HttpServletRequest req) throws IOException, ServletException {
        Part part;
        try { part = req.getPart("file"); }
        catch (IllegalStateException e) { return new CallService.Upload("too-large.mp3", Long.MAX_VALUE, InputStream.nullInputStream()); }
        if (part == null) return null;
        return new CallService.Upload(part.getSubmittedFileName(), part.getSize(), part.getInputStream());
    }
}
