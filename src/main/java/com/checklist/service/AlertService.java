package com.checklist.service;

import com.checklist.dao.NotificationPrefDao;
import com.checklist.dao.UserDao;
import com.checklist.model.AlertType;
import com.checklist.model.ChecklistItem;
import com.checklist.model.Project;
import com.checklist.model.User;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Alert emails (task assigned, submitted for review, changes requested, approved, and a few more).
 * - Nothing is sent until SMTP is set in config/local.env (MailService.isConfigured()); the app works the same without it.
 * - Each person can switch every alert off in Settings, and only gets alerts meant for their role.
 * - Emails go out on a background thread, so a slow mail server never slows a page down. A failed email is only logged.
 * - Nobody gets an email about something they did themselves.
 */
public class AlertService {
    private static final Logger LOG = Logger.getLogger(AlertService.class.getName());
    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "cms-alert-mail");
        t.setDaemon(true);
        return t;
    });

    private final NotificationPrefDao prefs = new NotificationPrefDao();
    private final UserDao users = new UserDao();
    private final MailService mail;

    public AlertService() { this(new MailService()); }
    public AlertService(MailService mail) { this.mail = mail; }

    public boolean emailConfigured() { return mail.isConfigured(); }

    public NotificationPrefDao getPrefs() { return prefs; }

    /** True when the person would get this alert (right role and not switched off). */
    public boolean isOn(User u, AlertType t) {
        return u != null && t.appliesTo(u.getRole()) && prefs.isEnabled(u.getId(), t.name());
    }

    public Map<String, Boolean> saved(long userId) { return prefs.saved(userId); }

    /** Saves the switches shown to this person; anything not in their role's list is ignored. Returns how many changed. */
    public int savePrefs(User u, Collection<String> turnedOn) {
        int changed = 0;
        for (AlertType t : AlertType.forRole(u.getRole())) {
            boolean want = turnedOn.contains(t.name());
            if (prefs.isEnabled(u.getId(), t.name()) != want) {
                prefs.set(u.getId(), t.name(), want);
                changed++;
            }
        }
        return changed;
    }

    /** Queues one alert email. Safe to call anywhere: it never throws and never blocks on the mail server. */
    public void send(AlertType type, Long recipientId, User actor, String subject, String what, String path) {
        if (recipientId == null) return;
        if (actor != null && recipientId.equals(actor.getId())) return;
        try {
            if (!mail.isConfigured()) return;
            User r = users.findById(recipientId).orElse(null);
            if (r == null || !r.isActive() || r.getEmail() == null || r.getEmail().isBlank()) return;
            if (!isOn(r, type)) return;
            String body = "Hi " + r.getFullName() + ",\n\n" + what + "\n\n"
                    + (path == null ? "" : "Open it here:\n" + PasswordResetService.baseUrl() + path + "\n\n")
                    + "You get this email because \"" + type.getLabel() + "\" is on in your Settings. "
                    + "You can turn it off here:\n" + PasswordResetService.baseUrl() + "/settings\n";
            String to = r.getEmail();
            String subj = "[Checklist] " + subject;
            long rid = r.getId();
            SENDER.submit(() -> {
                try { mail.send(to, subj, body); }
                catch (MailService.MailException e) { LOG.warning("Alert email " + type + " to user id " + rid + " failed: " + e.getMessage()); }
                catch (RuntimeException e) { LOG.warning("Alert email " + type + " to user id " + rid + " failed: " + e); }
            });
        } catch (RuntimeException e) {
            LOG.warning("Alert " + type + " skipped: " + e.getMessage());
        }
    }

    public void sendAll(AlertType type, Collection<Long> recipientIds, User actor, String subject, String what, String path) {
        if (recipientIds == null) return;
        for (Long id : new LinkedHashSet<>(recipientIds)) send(type, id, actor, subject, what, path);
    }

    // ---------- the alerts themselves ----------

    static String itemLine(Project p, ChecklistItem i) {
        return "Project: " + (p == null ? "" : p.getProjectName() + " (" + p.getProjectCode() + ")") + "\nItem: " + i.getTitle();
    }

    public void itemAssigned(User actor, Project p, ChecklistItem i, Collection<Long> newPeople) {
        sendAll(AlertType.ITEM_ASSIGNED, newPeople, actor, "Assigned to you: " + i.getTitle(),
                (actor == null ? "Your manager" : actor.getFullName()) + " assigned a checklist item to you.\n\n" + itemLine(p, i)
                        + (i.getDueDate() == null ? "" : "\nDue: " + com.checklist.util.Dates.day(i.getDueDate())),
                "/checklist/items/" + i.getId());
    }

    public void itemSubmitted(User actor, Project p, ChecklistItem i) {
        send(AlertType.ITEM_SUBMITTED, p == null ? null : p.getManagerId(), actor, "Ready for review: " + i.getTitle(),
                actor.getFullName() + " submitted a checklist item for your review.\n\n" + itemLine(p, i),
                "/checklist/items/" + i.getId());
    }

    public void changesRequested(User actor, Project p, ChecklistItem i, String comment) {
        sendAll(AlertType.CHANGES_REQUESTED, i.getAssigneeIds(), actor, "Changes requested: " + i.getTitle(),
                actor.getFullName() + " asked for changes on your work.\n\n" + itemLine(p, i)
                        + (comment == null || comment.isBlank() ? "" : "\nComment: " + comment)
                        + "\n\nUpload a new version, then submit it again.",
                "/checklist/items/" + i.getId());
    }

    public void itemApproved(User actor, Project p, ChecklistItem i) {
        sendAll(AlertType.ITEM_APPROVED, i.getAssigneeIds(), actor, "Approved: " + i.getTitle(),
                actor.getFullName() + " approved your work.\n\n" + itemLine(p, i),
                "/checklist/items/" + i.getId());
    }

    public void clientChanges(User client, Project p, String documentTitle, String comment) {
        send(AlertType.CLIENT_CHANGES, p == null ? null : p.getManagerId(), client, "Client asked for changes: " + documentTitle,
                client.getFullName() + " asked for changes on a shared document.\n\nProject: "
                        + (p == null ? "" : p.getProjectName() + " (" + p.getProjectCode() + ")") + "\nDocument: " + documentTitle
                        + (comment == null || comment.isBlank() ? "" : "\nComment: " + comment),
                p == null ? null : "/manager/projects/" + p.getId());
    }

    public void documentShared(User actor, Project p, String documentTitle) {
        if (p == null || p.getClientUserId() == null || p.isArchived()) return;
        send(AlertType.DOCUMENT_SHARED, p.getClientUserId(), actor, "New document to check: " + documentTitle,
                "A new document is ready for you to view, then accept or ask for changes.\n\nProject: " + p.getProjectName()
                        + "\nDocument: " + documentTitle,
                "/client/projects/" + p.getId());
    }

    public void callDraftReady(Long managerId, long callId, String callTitle) {
        send(AlertType.CALL_DRAFT_READY, managerId, null, "Call draft ready: " + callTitle,
                "The transcript and requirements draft for \"" + callTitle + "\" are ready. Check the draft, edit it if needed, then approve it.",
                "/calls/" + callId);
    }

    public void passwordChanged(User u) {
        send(AlertType.PASSWORD_CHANGED, u.getId(), null, "Your password was changed",
                "The password for your Checklist Management System account was just changed.\n\n"
                        + "If you did this, you don't need to do anything. If you didn't, use \"Forgot password\" on the sign-in page "
                        + "to choose a new one, and tell your administrator.",
                "/login");
    }

    /** Waits until queued emails are handed to the mail server (used when the app stops). */
    public static void shutdown() {
        SENDER.shutdown();
        try { SENDER.awaitTermination(10, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
