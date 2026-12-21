package com.checklist.service;

import com.checklist.ai.AiSettings;
import com.checklist.ai.AiStatus;
import com.checklist.ai.CallProcessor;
import com.checklist.dao.ClientCallDao;
import com.checklist.dao.ProjectDao;
import com.checklist.dao.UserDao;
import com.checklist.model.*;
import com.checklist.util.TextCheck;
import com.checklist.util.ValidationUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/**
 * Client calls: a manager uploads a call recording, the local AI writes a transcript and a requirements draft,
 * the manager edits and approves it, then creates a project from it or adds it to an existing one.
 * Who sees what:
 *  - Manager: calls they uploaded and calls on projects they manage (can upload, edit, approve).
 *  - Admin: every call, read only.
 *  - Employee: only the approved draft, on the project page, and only on projects they are on.
 *  - Client: never (no recording, transcript or draft).
 * Recordings are kept after transcription.
 */
public class CallService {
    public static final Set<String> AUDIO_EXT = Set.of("mp3", "m4a", "wav", "mp4", "mov", "webm", "ogg", "oga", "opus", "aac", "flac", "amr", "3gp", "mkv", "mpeg", "mpga", "wma");

    private final ClientCallDao dao = new ClientCallDao();
    private final ProjectService projects = new ProjectService();
    private final ProjectDao projectDao = new ProjectDao();
    private final UserDao users = new UserDao();
    private final AuditService audit = new AuditService();

    public static class Result {
        public final boolean ok; public final String message; public final Long id;
        Result(boolean ok, String m, Long id) { this.ok = ok; this.message = m; this.id = id; }
        static Result ok(String m, Long id) { return new Result(true, m, id); }
        static Result fail(String m) { return new Result(false, m, null); }
    }

    public record Upload(String fileName, long size, InputStream in) {}

    public ClientCallDao getDao() { return dao; }

    // ---------- who may do what ----------

    public boolean canView(User u, ClientCall c) {
        if (u == null || c == null) return false;
        if (u.getRole() == Role.ADMIN) return true;
        if (u.getRole() != Role.MANAGER) return false;
        return u.getId().equals(c.getManagerId()) || u.getId().equals(c.getProjectManagerId());
    }

    /** Managers edit and approve their own calls; admins only look. */
    public boolean canEdit(User u, ClientCall c) {
        return u != null && u.getRole() == Role.MANAGER && canView(u, c);
    }

    public boolean canUpload(User u) { return u != null && u.getRole() == Role.MANAGER; }

    public List<ClientCall> listFor(User u) {
        if (u == null) return List.of();
        if (u.getRole() == Role.ADMIN) return dao.list(null);
        if (u.getRole() == Role.MANAGER) return dao.list(u.getId());
        return List.of();
    }

    /** Active projects this manager can attach a call to. */
    public List<Project> attachableProjects(User u) {
        if (u == null || u.getRole() != Role.MANAGER) return List.of();
        return projectDao.searchForUser(u.getId(), null, null, null, null, null, null, null, "active", "name_asc", null);
    }

    public static Path callsDir() { return com.checklist.service.DocumentService.storageDir().resolve("calls"); }

    public static Path recordingPath(ClientCall c) {
        Path dir = callsDir().normalize();
        Path p = dir.resolve(c.getStoredFileName()).normalize();
        if (!p.startsWith(dir)) throw new IllegalStateException("Bad recording path");
        return p;
    }

    // ---------- upload ----------

    public Result upload(User actor, Map<String, String> f, Upload file) {
        if (!canUpload(actor)) return Result.fail("Only managers can upload client calls.");
        Long projectId = ValidationUtil.parseLong(f.get("projectId"));
        Project p = null;
        if (projectId != null) {
            p = projectDao.findById(projectId).orElse(null);
            if (p == null || !projects.canManage(actor, p)) return Result.fail("You can only add calls to projects you manage.");
            if (p.isArchived()) return Result.fail("This project is archived. Restore it before adding calls.");
        }
        Long clientUserId = ValidationUtil.parseLong(f.get("clientUserId"));
        String clientName = ValidationUtil.trim(f.get("clientName"));
        if (clientUserId != null) {
            User cu = users.findById(clientUserId).orElse(null);
            if (cu == null || cu.getRole() != Role.CLIENT) return Result.fail("Choose a client account from the list.");
            if (ValidationUtil.isBlank(clientName)) clientName = ValidationUtil.isBlank(cu.getCompanyName()) ? cu.getFullName() : cu.getCompanyName();
        }
        if (p != null) {
            if (clientUserId == null) clientUserId = p.getClientUserId();
            if (ValidationUtil.isBlank(clientName)) clientName = p.getClientName();
        }
        if (ValidationUtil.isBlank(clientName)) return Result.fail("Enter the client's name or choose a client account.");
        if (clientName.length() > 160) return Result.fail("The client name must be 160 characters or fewer.");
        LocalDate date = ValidationUtil.parseDate(f.get("callDate"));
        if (date == null) return Result.fail("Enter the date of the call.");
        if (date.isAfter(LocalDate.now())) return Result.fail("The call date can't be in the future.");
        String title = ValidationUtil.trim(f.get("title"));
        if (ValidationUtil.isBlank(title)) title = "Call with " + clientName + " on " + com.checklist.util.Dates.day(date);
        if (title.length() > 200) return Result.fail("The title must be 200 characters or fewer.");

        if (file == null || file.fileName() == null || file.fileName().isBlank() || file.size() <= 0)
            return Result.fail("Choose the call recording to upload.");
        String name = Paths.get(file.fileName()).getFileName().toString();
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!AUDIO_EXT.contains(ext)) return Result.fail("That file type isn't supported. Upload an audio or video recording, such as MP3, M4A, WAV or MP4.");
        long max = AiSettings.maxUploadMb() * 1024L * 1024L;
        if (file.size() > max) return Result.fail("The recording is larger than " + AiSettings.maxUploadMb() + " MB.");
        if (name.length() > 255) name = name.substring(name.length() - 255);

        String stored = UUID.randomUUID() + "." + ext;
        Path target;
        try {
            Files.createDirectories(callsDir());
            target = callsDir().resolve(stored);
            Files.copy(file.in(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            return Result.fail("The recording could not be saved. Please try again.");
        }
        ClientCall c = new ClientCall();
        c.setTitle(title);
        c.setClientName(clientName);
        c.setClientUserId(clientUserId);
        c.setCallDate(date);
        c.setProjectId(p == null ? null : p.getId());
        c.setManagerId(p == null ? actor.getId() : p.getManagerId());
        c.setUploadedBy(actor.getId());
        c.setOriginalFileName(name);
        c.setStoredFileName(stored);
        c.setFileSize(file.size());
        c.setStatus(CallStatus.WAITING);
        long id;
        try { id = dao.create(c); }
        catch (RuntimeException e) { try { Files.deleteIfExists(target); } catch (IOException ignored) { } throw e; }
        audit.entry(actor, "CALL_UPLOADED", AuditService.M_CALLS).record("CLIENT_CALL", id).project(c.getProjectId())
                .change(null, title).details("Recording " + name + " (" + c.getFileSizeText() + ")").write();
        if (AiStatus.get().isReady()) {
            CallProcessor.queue(id);
            return Result.ok("Call uploaded. The transcript and draft are being written now; this page updates by itself.", id);
        }
        return Result.ok("Call uploaded. The AI isn't set up on this computer, so you can write the draft yourself, or press Start AI once it's set up.", id);
    }

    // ---------- AI ----------

    public Result startAi(User actor, long id) {
        ClientCall c = dao.findById(id);
        if (!canEdit(actor, c)) return Result.fail("You can't change this call.");
        if (c.getStatus() == CallStatus.APPROVED) return Result.fail("This draft is approved, so it can't be rewritten.");
        if (c.getStatus().isWorking()) return Result.ok("The AI is already working on this call.", id);
        AiStatus.forget();
        AiStatus s = AiStatus.get();
        if (!s.isReady()) return Result.fail("AI not set up: " + s.getProblem());
        dao.setStatus(id, c.getStatus(), null);
        CallProcessor.queue(id);
        audit.entry(actor, "CALL_AI_STARTED", AuditService.M_CALLS).record("CLIENT_CALL", id).project(c.getProjectId())
                .details(c.isHasTranscript() ? "Draft written again from the saved transcript" : "Transcript and draft started").write();
        return Result.ok("The AI is working on this call. This page updates by itself.", id);
    }

    // ---------- draft ----------

    public static final String[] DRAFT_FIELDS = {"summary", "requirements", "documents", "dates", "questions"};

    public Result saveDraft(User actor, long id, Map<String, String> f) {
        ClientCall c = dao.findById(id);
        if (!canEdit(actor, c)) return Result.fail("You can't change this call.");
        if (c.getStatus() == CallStatus.APPROVED) return Result.fail("This draft is approved and can't be changed.");
        if (c.getStatus().isWorking()) return Result.fail("The AI is still writing this draft. Wait until it's ready, then edit it.");
        String[] v = new String[5];
        for (int i = 0; i < 5; i++) {
            String s = f.get(DRAFT_FIELDS[i]);
            s = s == null ? "" : s.replace("\r\n", "\n").strip();
            if (i > 0) s = s.lines().map(String::strip).filter(l -> !l.isEmpty()).map(l -> l.replaceFirst("^[-*\u2022]\\s*", ""))
                    .reduce((a, b) -> a + "\n" + b).orElse("");
            if (s.length() > 20000) return Result.fail("Each part of the draft must be 20,000 characters or fewer.");
            v[i] = s.isEmpty() ? null : s;
        }
        boolean empty = Arrays.stream(v).allMatch(Objects::isNull);
        if (empty) return Result.fail("The draft is empty. Write at least a summary or one requirement.");
        boolean same = Objects.equals(v[0], blankNull(c.getDraftSummary())) && Objects.equals(v[1], blankNull(c.getDraftRequirements()))
                && Objects.equals(v[2], blankNull(c.getDraftDocuments())) && Objects.equals(v[3], blankNull(c.getDraftDates()))
                && Objects.equals(v[4], blankNull(c.getDraftQuestions()));
        if (same && c.getStatus() == CallStatus.DRAFT_READY) return Result.ok(UserService.MSG_NO_CHANGES, id);
        if (!dao.saveManualDraft(id, v[0], v[1], v[2], v[3], v[4], actor.getId(), List.of(CallStatus.WAITING, CallStatus.DRAFT_READY, CallStatus.FAILED)))
            return Result.fail("This call was changed a moment ago. Please refresh and try again.");
        audit.entry(actor, "CALL_DRAFT_EDITED", AuditService.M_CALLS).record("CLIENT_CALL", id).project(c.getProjectId())
                .details("Requirements draft saved: " + c.getTitle()).write();
        return Result.ok("Draft saved.", id);
    }

    /** Saves the form as it is on screen, then approves it. */
    public Result approve(User actor, long id, Map<String, String> f) {
        ClientCall c = dao.findById(id);
        if (!canEdit(actor, c)) return Result.fail("You can't change this call.");
        if (c.getStatus() == CallStatus.APPROVED) return Result.ok("This draft is already approved.", id);
        Result saved = saveDraft(actor, id, f);
        if (!saved.ok) return saved;
        c = dao.findById(id);
        if (ValidationUtil.isBlank(c.getDraftSummary()) && ValidationUtil.isBlank(c.getDraftRequirements()))
            return Result.fail("Add a summary or at least one requirement before approving.");
        String junk = TextCheck.check(ValidationUtil.isBlank(c.getDraftSummary()) ? c.getDraftRequirements() : c.getDraftSummary(), "summary");
        if (junk != null) return Result.fail(junk);
        if (!dao.approve(id, actor.getId())) return Result.fail("This call was changed a moment ago. Please refresh and try again.");
        audit.entry(actor, "CALL_DRAFT_APPROVED", AuditService.M_CALLS).record("CLIENT_CALL", id).project(c.getProjectId())
                .change("Draft ready", "Approved").details(c.getTitle()).write();
        if (c.getProjectId() != null) {
            projects.getLogDao().log(actor.getId(), "CALL_DRAFT_APPROVED", "PROJECT", c.getProjectId(), "Approved the requirements from \"" + c.getTitle() + "\"");
        }
        return Result.ok(c.getProjectId() == null ? "Draft approved. Now create a project from it, or add it to an existing project."
                : "Draft approved. The project team can see the requirements now.", id);
    }

    /** Adds an approved call to a project (from the call page, or right after creating a project from it). */
    public Result attach(User actor, long id, Long projectId) {
        ClientCall c = dao.findById(id);
        if (!canEdit(actor, c)) return Result.fail("You can't change this call.");
        if (c.getStatus() != CallStatus.APPROVED) return Result.fail("Approve the draft before adding it to a project.");
        if (c.getProjectId() != null) return Result.fail("This call already belongs to " + c.getProjectName() + ".");
        if (projectId == null) return Result.fail("Choose a project.");
        Project p = projectDao.findById(projectId).orElse(null);
        if (p == null || !projects.canManage(actor, p)) return Result.fail("You can only add calls to projects you manage.");
        if (p.isArchived()) return Result.fail("That project is archived.");
        if (!dao.attach(id, projectId)) return Result.fail("This call was changed a moment ago. Please refresh and try again.");
        audit.entry(actor, "CALL_ADDED_TO_PROJECT", AuditService.M_CALLS).record("CLIENT_CALL", id).project(projectId)
                .change(null, p.getProjectCode() + " " + p.getProjectName()).details(c.getTitle()).write();
        projects.getLogDao().log(actor.getId(), "CALL_ADDED_TO_PROJECT", "PROJECT", projectId, "Added the requirements from \"" + c.getTitle() + "\"");
        return Result.ok("Call added to " + p.getProjectName() + ". Its team can see the approved requirements.", projectId);
    }

    /** Form values for a new project made from an approved call. */
    public Map<String, String> projectPrefill(ClientCall c) {
        Map<String, String> m = new HashMap<>();
        m.put("projectName", c.getClientName() + " compliance project");
        StringBuilder d = new StringBuilder();
        if (!ValidationUtil.isBlank(c.getDraftSummary())) d.append(stripTimes(c.getDraftSummary()).strip());
        if (!ValidationUtil.isBlank(c.getDraftRequirements())) {
            if (d.length() > 0) d.append("\n\n");
            d.append("Requirements:");
            for (String l : c.getDraftRequirements().split("\n")) d.append("\n- ").append(stripTimes(l).strip());
        }
        m.put("description", d.length() > 5000 ? d.substring(0, 5000) : d.toString());
        m.put("clientName", c.getClientName());
        if (c.getClientUserId() != null) {
            m.put("clientUserId", String.valueOf(c.getClientUserId()));
            users.findById(c.getClientUserId()).ifPresent(cu -> {
                m.put("clientContactPerson", cu.getFullName());
                m.put("clientEmail", cu.getEmail());
                m.put("clientPhone", cu.getPhone());
                if (!ValidationUtil.isBlank(cu.getCompanyName())) m.put("clientName", cu.getCompanyName());
            });
        }
        m.put("startDate", LocalDate.now().toString());
        return m;
    }

    static String stripTimes(String s) { return s == null ? "" : s.replaceAll("\\s*\\[(\\d{1,2}:)?\\d{1,2}:\\d{2}\\]", ""); }
    private static String blankNull(String s) { return s == null || s.isBlank() ? null : s.strip(); }
}
