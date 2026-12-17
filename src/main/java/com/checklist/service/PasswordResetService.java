package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.PasswordResetTokenDao;
import com.checklist.dao.UserDao;
import com.checklist.model.User;
import com.checklist.util.PasswordUtil;
import com.checklist.util.ValidationUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Email-based password recovery for every role (replaces the old admin-issued recovery codes).
 * - The link carries a random 256-bit token; only its SHA-256 hash is stored.
 * - A link works once and for 15 minutes; asking again cancels older links.
 * - The response never says whether an email address has an account.
 * - Tokens, links and passwords are never written to logs or audit records.
 */
public class PasswordResetService {
    public static final int EXPIRY_MINUTES = 15;
    public static final int MAX_REQUESTS_PER_WINDOW = 3;
    private static final Logger LOG = Logger.getLogger(PasswordResetService.class.getName());
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final String MSG_SENT = "If an account exists for that email address, we've sent a link to reset the password. The link works once and expires in 15 minutes.";
    public static final String MSG_NOT_CONFIGURED = "Password reset by email isn't set up on this server yet, so no email can be sent. Please contact your administrator.";
    public static final String MSG_BAD_LINK = "This reset link is invalid, already used or expired. Please request a new one.";

    private final UserDao userDao = new UserDao();
    private final PasswordResetTokenDao tokens = new PasswordResetTokenDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final AuditService audit = new AuditService();
    private final MailService mail;

    public PasswordResetService() { this(new MailService()); }
    public PasswordResetService(MailService mail) { this.mail = mail; }

    public static class Result {
        public final boolean ok;
        public final String message;
        public Result(boolean ok, String message) { this.ok = ok; this.message = message; }
        public static Result ok(String m) { return new Result(true, m); }
        public static Result fail(String m) { return new Result(false, m); }
    }

    public boolean emailConfigured() { return mail.isConfigured(); }

    /** Base URL used in emailed links. Set APP_BASE_URL in production; the request's Host header is never trusted. */
    public static String baseUrl() {
        String b = MailService.setting("APP_BASE_URL");
        if (b == null) b = "http://localhost:8080/checklist-management-system";
        return b.endsWith("/") ? b.substring(0, b.length() - 1) : b;
    }

    public Result requestReset(String emailInput) {
        String email = ValidationUtil.trim(emailInput);
        if (ValidationUtil.isBlank(email) || !ValidationUtil.isEmail(email)) return Result.fail("Enter a valid email address.");
        // Same answer whether or not the account exists. Only the server-wide "email not set up" case differs,
        // and that does not depend on the address entered.
        if (!mail.isConfigured()) {
            LOG.warning("Password reset requested but SMTP is not configured (set SMTP_HOST and SMTP_FROM). No email sent.");
            audit.entry(null, "PASSWORD_RESET_REQUESTED", AuditService.M_AUTH).actorName("Unauthenticated request")
                    .result("FAILED").details("Email not sent: SMTP is not configured on the server").write();
            return Result.fail(MSG_NOT_CONFIGURED);
        }
        Optional<User> opt = userDao.findByEmail(email.toLowerCase());
        if (opt.isEmpty() || !opt.get().isActive()) {
            // No account, or inactive: nothing is sent, nothing is revealed.
            return Result.ok(MSG_SENT);
        }
        User u = opt.get();
        if (tokens.recentCount(u.getId(), EXPIRY_MINUTES) >= MAX_REQUESTS_PER_WINDOW) {
            audit.entry(u, "PASSWORD_RESET_REQUESTED", AuditService.M_AUTH).record("USER", u.getId())
                    .result("FAILED").details("Too many reset requests in 15 minutes; no new email sent").write();
            return Result.ok(MSG_SENT);
        }
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        tokens.invalidateOpen(u.getId());
        tokens.create(u.getId(), sha256(token), EXPIRY_MINUTES);
        String link = baseUrl() + "/reset-password?token=" + token;
        String body = "Hi " + u.getFullName() + ",\n\n"
                + "We received a request to reset the password for your Checklist Management System account.\n\n"
                + "Open this link to choose a new password. It works once and expires in " + EXPIRY_MINUTES + " minutes:\n"
                + link + "\n\n"
                + "If you didn't ask for this, you can ignore this email; your password stays the same.\n";
        try {
            mail.send(u.getEmail(), "Reset your Checklist Management System password", body);
            audit.entry(u, "PASSWORD_RESET_REQUESTED", AuditService.M_AUTH).record("USER", u.getId())
                    .details("Reset link emailed; expires in " + EXPIRY_MINUTES + " minutes").write();
        } catch (MailService.MailException e) {
            tokens.invalidateOpen(u.getId());
            LOG.warning("Password reset email for user id " + u.getId() + " failed: " + e.getMessage());
            audit.entry(u, "PASSWORD_RESET_REQUESTED", AuditService.M_AUTH).record("USER", u.getId())
                    .result("FAILED").details("Reset email could not be sent").write();
            return Result.fail("We couldn't send the email just now. Please try again later or contact your administrator.");
        }
        return Result.ok(MSG_SENT);
    }

    /** True when the token can still be used (for showing the form). */
    public boolean isUsable(String token) {
        return validFormat(token) && tokens.findValid(sha256(token)) != null;
    }

    public Result resetPassword(String token, String newPassword, String confirmPassword) {
        if (!validFormat(token)) return Result.fail(MSG_BAD_LINK);
        PasswordResetTokenDao.TokenRow row = tokens.findValid(sha256(token));
        if (row == null) return Result.fail(MSG_BAD_LINK);
        if (ValidationUtil.isBlank(newPassword) || ValidationUtil.isBlank(confirmPassword)) return Result.fail("New password and confirmation are required.");
        if (!newPassword.equals(confirmPassword)) return Result.fail("Passwords do not match.");
        if (!PasswordUtil.isStrong(newPassword)) return Result.fail("Password must be at least 8 characters and include upper, lower, number, and special character.");
        Optional<User> opt = userDao.findById(row.userId);
        if (opt.isEmpty() || !opt.get().isActive()) return Result.fail(MSG_BAD_LINK);
        if (!tokens.consume(row.id)) return Result.fail(MSG_BAD_LINK);
        User u = opt.get();
        userDao.updatePasswordHash(u.getId(), PasswordUtil.hash(newPassword));
        tokens.invalidateOpen(u.getId());
        userDao.clearRecoveryCode(u.getId()); // retire any code left over from the old admin recovery-code flow
        logDao.log(u.getId(), "PASSWORD_RESET", "USER", u.getId(), "Password reset using an emailed link");
        audit.entry(u, "PASSWORD_RESET_COMPLETED", AuditService.M_AUTH).record("USER", u.getId())
                .details("Password changed using an emailed reset link").write();
        return Result.ok("Your password has been reset. You can now sign in with your new password.");
    }

    private static boolean validFormat(String token) {
        return token != null && token.matches("^[A-Za-z0-9_-]{43}$");
    }

    static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
