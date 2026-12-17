package com.checklist.service;

import com.checklist.dao.ChecklistItemDao;
import com.checklist.dao.DocumentDao;
import com.checklist.dao.ProjectMemberDao;
import com.checklist.model.*;
import com.checklist.util.ValidationUtil;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

/**
 * Evidence documents with versions. Files are stored outside the web application under UPLOAD_DIR
 * (environment variable or -DUPLOAD_DIR, default ~/checklist-uploads) with random names; the original
 * name is kept only in MySQL. Every upload and download is permission-checked here.
 */
public class DocumentService {
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of(
            "pdf", "application/pdf", "doc", "application/msword",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xls", "application/vnd.ms-excel", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "csv", "text/csv", "txt", "text/plain", "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DocumentDao dao = new DocumentDao();
    private final ChecklistItemDao items = new ChecklistItemDao();
    private final ChecklistService checklist = new ChecklistService();
    private final ProjectMemberDao members = new ProjectMemberDao();
    private final AuditService audit = new AuditService();

    public static class Result {
        public final boolean ok; public final String message; public final Long id;
        Result(boolean ok, String m, Long id) { this.ok = ok; this.message = m; this.id = id; }
        public static Result ok(String m, Long id) { return new Result(true, m, id); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    /** An uploaded file as received from the request. */
    public record Upload(String fileName, long size, InputStream in) {}

    public DocumentDao getDao() { return dao; }

    public static Path storageDir() {
        String d = System.getenv("UPLOAD_DIR");
        if (ValidationUtil.isBlank(d)) d = System.getProperty("UPLOAD_DIR");
        if (ValidationUtil.isBlank(d)) d = System.getProperty("user.home") + File.separator + "checklist-uploads";
        return Paths.get(d).toAbsolutePath().normalize();
    }

    // ---------- permissions ----------

    /** May this internal user add evidence to the item? */
    public boolean canUpload(User u, ChecklistItem i, Project p) {
        if (u == null || i == null || p == null || p.isArchived()) return false;
        if (i.getStatus() == ChecklistStatus.APPROVED || i.getStatus() == ChecklistStatus.COMPLETED || i.getStatus() == ChecklistStatus.NOT_APPLICABLE) return false;
        if (checklist.canManage(u, p)) return true;
        return u.getRole() == Role.EMPLOYEE && u.getId().equals(i.getAssignedTo()) && i.getStatus().isWorkable()
                && members.isMember(p.getId(), u.getId());
    }

    /** Download rule for internal users. Clients use canClientDownload. */
    public boolean canDownload(User u, ChecklistDocument d, ChecklistItem i, Project p) {
        if (u == null || d == null || i == null || p == null) return false;
        if (u.getRole() == Role.ADMIN) return true;
        if (u.getRole() == Role.MANAGER) return u.getId().equals(p.getManagerId());
        if (u.getRole() == Role.EMPLOYEE) {
            if (p.isArchived() || !members.isMember(p.getId(), u.getId())) return false;
            return u.getId().equals(i.getAssignedTo()) || dao.uploadedVersion(d.getId(), u.getId());
        }
        return false;
    }

    public boolean canClientDownload(User u, ChecklistDocument d, ChecklistItem i, Project p) {
        return u != null && u.getRole() == Role.CLIENT && d != null && i != null && p != null && !p.isArchived()
                && u.getId().equals(p.getClientUserId()) && d.getProjectId().equals(p.getId())
                && d.isClientVisible() && i.isClientVisible() && i.getStatus().isDone();
    }

    /** Documents on the item that this user may see. */
    public List<ChecklistDocument> visibleOnItem(User u, ChecklistItem i) {
        Project p = checklist.project(i.getProjectId());
        List<ChecklistDocument> out = new ArrayList<>();
        for (ChecklistDocument d : dao.forItem(i.getId())) if (canDownload(u, d, i, p)) out.add(d);
        return out;
    }

    // ---------- upload ----------

    public Result upload(User actor, long itemId, String title, boolean clientVisible, Upload file) {
        ChecklistItem i = items.findById(itemId);
        if (i == null) return Result.fail("Checklist item not found.");
        Project p = checklist.project(i.getProjectId());
        if (!canUpload(actor, i, p)) return fail(actor, i, "You can't add documents to this item right now.", file);
        title = ValidationUtil.trim(title);
        if (ValidationUtil.isBlank(title)) title = file == null ? null : baseName(file.fileName());
        if (ValidationUtil.isBlank(title)) return Result.fail("Give the document a title.");
        if (title.length() > 255) return Result.fail("Document title must be 255 characters or fewer.");
        boolean visible = clientVisible && checklist.canManage(actor, p); // only managers decide client visibility
        Stored s;
        try { s = store(file); } catch (IllegalArgumentException e) { return fail(actor, i, e.getMessage(), file); }
        catch (IOException e) { return Result.fail("The file could not be saved. Please try again."); }
        long docId;
        try { docId = dao.create(itemId, p.getId(), title, visible, actor.getId(), s.version); }
        catch (RuntimeException e) { deleteQuietly(s.path); throw e; }
        audit.entry(actor, "DOCUMENT_UPLOADED", AuditService.M_DOCUMENTS).record("DOCUMENT", docId).project(p.getId())
                .change(null, title + " v1 (" + s.version.getOriginalName() + ", " + s.version.getSizeText() + ")")
                .details("Item: " + i.getTitle() + "; SHA-256 " + s.version.getSha256()).write();
        return Result.ok("Document uploaded.", docId);
    }

    public Result newVersion(User actor, long documentId, Upload file) {
        ChecklistDocument d = dao.findById(documentId);
        if (d == null) return Result.fail("Document not found.");
        ChecklistItem i = items.findById(d.getItemId());
        Project p = checklist.project(d.getProjectId());
        if (!canUpload(actor, i, p) || !canDownload(actor, d, i, p)) return fail(actor, i, "You can't replace this document right now.", file);
        Stored s;
        try { s = store(file); } catch (IllegalArgumentException e) { return fail(actor, i, e.getMessage(), file); }
        catch (IOException e) { return Result.fail("The file could not be saved. Please try again."); }
        int no;
        try { no = dao.addVersion(documentId, actor.getId(), s.version); }
        catch (RuntimeException e) { deleteQuietly(s.path); throw e; }
        audit.entry(actor, "DOCUMENT_VERSION_UPLOADED", AuditService.M_DOCUMENTS).record("DOCUMENT", documentId).project(p.getId())
                .change("v" + d.getCurrentVersion(), "v" + no + " (" + s.version.getOriginalName() + ", " + s.version.getSizeText() + ")")
                .details("Item: " + i.getTitle() + "; SHA-256 " + s.version.getSha256()).write();
        return Result.ok("Version " + no + " uploaded. Earlier versions are kept.", documentId);
    }

    public Result setClientVisible(User actor, long documentId, boolean visible) {
        ChecklistDocument d = dao.findById(documentId);
        if (d == null) return Result.fail("Document not found.");
        Project p = checklist.project(d.getProjectId());
        if (!checklist.canManage(actor, p)) return Result.fail("Only the project's manager or an admin can change client visibility.");
        if (p.isArchived()) return Result.fail("This project is archived.");
        if (d.isClientVisible() == visible) return Result.ok(UserService.MSG_NO_CHANGES, documentId);
        dao.setClientVisible(documentId, visible);
        audit.entry(actor, "DOCUMENT_VISIBILITY_CHANGED", AuditService.M_DOCUMENTS).record("DOCUMENT", documentId).project(p.getId())
                .change(d.isClientVisible() ? "Visible to client" : "Internal", visible ? "Visible to client" : "Internal").details(d.getTitle()).write();
        return Result.ok(visible ? "The client can see this document once the item is approved." : "The document is internal only now.", documentId);
    }

    /** Records a download in the audit log (who, which version). */
    public void auditDownload(User actor, ChecklistDocument d, DocumentVersion v) {
        audit.entry(actor, "DOCUMENT_DOWNLOADED", AuditService.M_DOCUMENTS).record("DOCUMENT", d.getId()).project(d.getProjectId())
                .details(d.getTitle() + " v" + v.getVersionNo()).write();
    }

    /** Opens the stored file for a version, refusing anything outside the storage folder. */
    public Path fileFor(DocumentVersion v) throws IOException {
        Path base = storageDir();
        Path f = base.resolve(v.getStoredName()).normalize();
        if (!f.startsWith(base) || !v.getStoredName().matches("^[a-f0-9]{32}\\.[a-z]{3,4}$")) throw new IOException("Invalid stored name");
        if (!Files.isRegularFile(f)) throw new FileNotFoundException("Stored file is missing");
        return f;
    }

    // ---------- storage ----------

    private record Stored(DocumentVersion version, Path path) {}

    private Stored store(Upload file) throws IOException {
        if (file == null || file.size() <= 0 || ValidationUtil.isBlank(file.fileName())) throw new IllegalArgumentException("Choose a file to upload.");
        if (file.size() > MAX_BYTES) throw new IllegalArgumentException("Files must be 10 MB or smaller.");
        String original = baseName(file.fileName());
        String ext = extension(original);
        if (!TYPES.containsKey(ext)) throw new IllegalArgumentException("This file type isn't allowed. Use PDF, Word, Excel, CSV, text, PNG or JPG.");
        Path base = storageDir();
        Files.createDirectories(base);
        byte[] rnd = new byte[16];
        RANDOM.nextBytes(rnd);
        String stored = HexFormat.of().formatHex(rnd) + "." + ext;
        Path target = base.resolve(stored).normalize();
        if (!target.startsWith(base)) throw new IOException("Invalid storage path");
        Path tmp = Files.createTempFile(base, "up-", ".part");
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); } catch (Exception e) { throw new IOException(e); }
        long total = 0;
        byte[] head = new byte[16];
        int headLen = 0;
        try (InputStream in = file.in(); OutputStream out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_BYTES) throw new IllegalArgumentException("Files must be 10 MB or smaller.");
                if (headLen < head.length) { int c = Math.min(n, head.length - headLen); System.arraycopy(buf, 0, head, headLen, c); headLen += c; }
                md.update(buf, 0, n);
                out.write(buf, 0, n);
            }
        } catch (IllegalArgumentException | IOException e) { deleteQuietly(tmp); throw e; }
        if (total == 0) { deleteQuietly(tmp); throw new IllegalArgumentException("The file is empty."); }
        if (!contentMatches(ext, Arrays.copyOf(head, headLen))) {
            deleteQuietly(tmp);
            throw new IllegalArgumentException("The file's contents don't match its ." + ext + " extension.");
        }
        Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
        DocumentVersion v = new DocumentVersion();
        v.setOriginalName(original);
        v.setStoredName(stored);
        v.setContentType(TYPES.get(ext));
        v.setSizeBytes(total);
        v.setSha256(HexFormat.of().formatHex(md.digest()));
        return new Stored(v, target);
    }

    /** Magic-byte check so a renamed program or web page can't pass as a document. */
    static boolean contentMatches(String ext, byte[] h) {
        switch (ext) {
            case "pdf": return starts(h, 0x25, 0x50, 0x44, 0x46);                       // %PDF
            case "png": return starts(h, 0x89, 0x50, 0x4E, 0x47);
            case "jpg": case "jpeg": return starts(h, 0xFF, 0xD8, 0xFF);
            case "docx": case "xlsx": return starts(h, 0x50, 0x4B, 0x03, 0x04);         // ZIP container
            case "doc": case "xls": return starts(h, 0xD0, 0xCF, 0x11, 0xE0);           // OLE2
            case "txt": case "csv":
                for (byte b : h) { int c = b & 0xFF; if (c == 0) return false; }
                String s = new String(h, java.nio.charset.StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT).trim();
                return !(s.startsWith("<!doctype") || s.startsWith("<html") || s.startsWith("<script") || s.startsWith("mz"));
            default: return false;
        }
    }

    private static boolean starts(byte[] h, int... sig) {
        if (h.length < sig.length) return false;
        for (int k = 0; k < sig.length; k++) if ((h[k] & 0xFF) != sig[k]) return false;
        return true;
    }

    /** Strips any folder part a browser may send and control characters. */
    static String baseName(String name) {
        if (name == null) return null;
        String n = name.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (n.length() > 200) n = n.substring(n.length() - 200);
        return n;
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private Result fail(User actor, ChecklistItem i, String message, Upload file) {
        if (actor != null && i != null) {
            audit.entry(actor, "DOCUMENT_UPLOAD_REJECTED", AuditService.M_DOCUMENTS).record("CHECKLIST_ITEM", i.getId()).project(i.getProjectId())
                    .result("FAILED").reason(message).details(file == null ? null : "File: " + baseName(file.fileName())).write();
        }
        return Result.fail(message);
    }

    private static void deleteQuietly(Path p) { try { if (p != null) Files.deleteIfExists(p); } catch (IOException ignored) { } }
}
