package com.checklist.ai;

import com.checklist.dao.ClientCallDao;
import com.checklist.model.CallStatus;
import com.checklist.model.ClientCall;
import com.checklist.service.AlertService;
import com.checklist.service.AuditService;
import com.checklist.service.CallService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Turns uploaded calls into a transcript and a requirements draft in the background, one call at a time,
 * so pages never wait for Whisper or Llama. If the app stops mid-way, the call goes back to "Waiting for AI".
 */
public final class CallProcessor {
    private static final Logger LOG = Logger.getLogger(CallProcessor.class.getName());
    private static volatile ExecutorService pool = newPool();

    private CallProcessor() {}

    private static ExecutorService newPool() {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "cms-call-ai");
            t.setDaemon(true);
            return t;
        });
    }

    public static void queue(long callId) {
        try { pool.submit(() -> process(callId)); }
        catch (RuntimeException e) { LOG.warning("Could not queue call " + callId + ": " + e.getMessage()); }
    }

    /** At startup: calls cut off by a restart go back to waiting, and are queued again when the AI is ready. */
    public static void resumeAfterRestart() {
        try {
            List<Long> ids = new ClientCallDao().resetInterrupted();
            if (!ids.isEmpty() && AiStatus.get().isReady()) for (Long id : ids) queue(id);
        } catch (RuntimeException e) {
            LOG.info("Client calls not resumed: " + e.getMessage());
        }
    }

    public static void shutdown() {
        pool.shutdownNow();
        try { pool.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static void process(long id) {
        ClientCallDao dao = new ClientCallDao();
        AuditService audit = new AuditService();
        ClientCall c = dao.findById(id);
        if (c == null) return;
        try {
            Transcript t;
            String whisperLabel = WhisperRunner.label();
            if (c.isHasTranscript()) {
                // the transcript is kept from an earlier run; only the draft is written again
                if (!dao.claim(id, CallStatus.DRAFTING, List.of(CallStatus.WAITING, CallStatus.FAILED, CallStatus.DRAFT_READY))) return;
                t = Transcript.fromSaved(c.getTranscriptJson());
            } else {
                if (!dao.claim(id, CallStatus.TRANSCRIBING, List.of(CallStatus.WAITING, CallStatus.FAILED, CallStatus.DRAFT_READY))) return;
                Path file = CallService.recordingPath(c);
                if (!Files.isRegularFile(file)) throw new IllegalStateException("The recording file is missing from the uploads folder.");
                WhisperRunner runner = new WhisperRunner();
                t = runner.transcribe(file);
                whisperLabel = runner.lastLabel();
                dao.saveTranscript(id, t.toJson(), (int) Math.round(t.duration()));
                if (!dao.claim(id, CallStatus.DRAFTING, List.of(CallStatus.TRANSCRIBING))) return;
            }
            Draft d = new DraftWriter().write(t, c.getClientName(), c.getCallDateText());
            if (dao.saveAiDraft(id, d.summary, Draft.lines(d.requirements), Draft.lines(d.documents), Draft.lines(d.dates),
                    Draft.lines(d.questions), AiSettings.ollamaModel() + " + " + whisperLabel)) {
                audit.entry(null, "CALL_DRAFT_WRITTEN", AuditService.M_CALLS).actorName("AI (on this computer)").record("CLIENT_CALL", id)
                        .project(c.getProjectId()).details("Transcript and requirements draft ready: " + c.getTitle()).write();
                new AlertService().callDraftReady(c.getManagerId(), id, c.getTitle());
            }
        } catch (WhisperRunner.WhisperException | OllamaClient.OllamaException | IllegalStateException e) {
            fail(dao, audit, c, e.getMessage());
        } catch (RuntimeException e) {
            LOG.warning("Call " + id + " failed: " + e);
            fail(dao, audit, c, "Something went wrong while processing this call: " + e.getMessage());
        }
    }

    private static void fail(ClientCallDao dao, AuditService audit, ClientCall c, String msg) {
        String m = msg == null ? "Unknown error" : (msg.length() > 990 ? msg.substring(0, 990) : msg);
        dao.setStatus(c.getId(), CallStatus.FAILED, m);
        AiStatus.forget();
        audit.entry(null, "CALL_AI_FAILED", AuditService.M_CALLS).actorName("AI (on this computer)").record("CLIENT_CALL", c.getId())
                .project(c.getProjectId()).result("FAILED").details(m).write();
    }
}
