package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.PasswordResetTokenDao;
import com.checklist.dao.UserDao;
import com.checklist.model.User;
import com.checklist.util.PasswordUtil;
import com.checklist.util.ValidationUtil;

/** Changes to a person's own account from the Settings page (every role, clients included). */
public class AccountService {
    public static final String MSG_WEAK = "Password must be at least 8 characters and include upper, lower, number, and special character.";

    private final UserDao users = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final AuditService audit = new AuditService();
    private final AlertService alerts = new AlertService();

    public static class Result {
        public final boolean ok; public final String message;
        Result(boolean ok, String m) { this.ok = ok; this.message = m; }
    }

    /** Current password, new password and confirmation. Passwords are never logged or written to the audit log. */
    public Result changePassword(User actor, String current, String next, String confirm) {
        if (actor == null) return new Result(false, "Please sign in again.");
        User u = users.findById(actor.getId()).orElse(null);
        if (u == null || !u.isActive()) return new Result(false, "Please sign in again.");
        if (ValidationUtil.isBlank(current) || ValidationUtil.isBlank(next) || ValidationUtil.isBlank(confirm))
            return new Result(false, "Fill in your current password, the new password and the confirmation.");
        if (!PasswordUtil.verify(current, u.getPasswordHash())) {
            audit.entry(u, "PASSWORD_CHANGE_FAILED", AuditService.M_AUTH).record("USER", u.getId()).result("FAILED")
                    .details("Current password was wrong").write();
            return new Result(false, "Your current password is not correct.");
        }
        if (!next.equals(confirm)) return new Result(false, "The new password and the confirmation do not match.");
        if (!PasswordUtil.isStrong(next)) return new Result(false, MSG_WEAK);
        if (next.equals(current)) return new Result(false, "Choose a new password that is different from your current one.");
        users.updatePasswordHash(u.getId(), PasswordUtil.hash(next));
        new PasswordResetTokenDao().invalidateOpen(u.getId()); // old emailed reset links stop working
        logDao.log(u.getId(), "PASSWORD_CHANGED", "USER", u.getId(), "Changed own password in Settings");
        audit.entry(u, "PASSWORD_CHANGED", AuditService.M_AUTH).record("USER", u.getId())
                .details("Changed own password in Settings").write();
        alerts.passwordChanged(u);
        return new Result(true, "Your password was changed. Use the new one next time you sign in.");
    }
}
