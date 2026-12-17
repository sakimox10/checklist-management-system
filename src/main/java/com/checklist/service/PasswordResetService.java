package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.UserDao;
import com.checklist.util.PasswordUtil;
import com.checklist.util.RecoveryCodeUtil;
import com.checklist.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.Optional;

public class PasswordResetService {
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    public static class Result {
        public final boolean ok;
        public final String message;
        public final String code; // only for one-time display
        public Result(boolean ok, String message, String code) { this.ok = ok; this.message = message; this.code = code; }
        public static Result ok(String m) { return new Result(true, m, null); }
        public static Result okCode(String m, String code) { return new Result(true, m, code); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    public Result generateRecoveryCode(com.checklist.model.User actor, long targetUserId) {
        Optional<com.checklist.model.User> opt = userDao.findById(targetUserId);
        if (opt.isEmpty()) return Result.fail("User not found.");
        com.checklist.model.User target = opt.get();
        if (!target.isActive()) return Result.fail("Cannot generate a recovery code for an inactive account. Activate the account first.");
        String code = RecoveryCodeUtil.generate();
        String hash = PasswordUtil.hash(code);
        LocalDateTime expires = LocalDateTime.now().plusMinutes(15);
        userDao.saveRecoveryCode(targetUserId, hash, expires);
        logDao.log(actor.getId(), "RECOVERY_CODE_GENERATED", "USER", targetUserId,
                "Generated password recovery code for " + target.getFullName() + " (" + target.getEmail() + ")");
        return Result.okCode("Recovery code generated. Share it securely with the user. It expires in 15 minutes and will not be shown again.", code);
    }

    public Result resetPassword(String email, String recoveryCode, String newPassword, String confirmPassword) {
        String normalizedEmail = ValidationUtil.trim(email);
        String code = RecoveryCodeUtil.normalize(recoveryCode);
        if (ValidationUtil.isBlank(normalizedEmail) || !ValidationUtil.isEmail(normalizedEmail)) {
            return Result.fail("Enter a valid registered email address.");
        }
        if (ValidationUtil.isBlank(code)) {
            return Result.fail("Recovery code is required.");
        }
        if (ValidationUtil.isBlank(newPassword) || ValidationUtil.isBlank(confirmPassword)) {
            return Result.fail("New password and confirmation are required.");
        }
        if (!newPassword.equals(confirmPassword)) {
            return Result.fail("Passwords do not match.");
        }
        if (!PasswordUtil.isStrong(newPassword)) {
            return Result.fail("Password must be at least 8 characters and include upper, lower, number, and special character.");
        }

        Optional<UserDao.RecoveryRecord> recOpt = userDao.findRecoveryByEmail(normalizedEmail.toLowerCase());
        // generic failure to avoid leaking account/code state
        String generic = "Invalid email or recovery code, or the code has expired. Contact an administrator for a new recovery code.";
        if (recOpt.isEmpty()) return Result.fail(generic);
        UserDao.RecoveryRecord rec = recOpt.get();
        if (!rec.active) return Result.fail("This account is inactive. Please contact an administrator.");
        if (rec.codeHash == null || rec.codeHash.isBlank() || rec.expiresAt == null) return Result.fail(generic);
        if (rec.expiresAt.isBefore(LocalDateTime.now())) {
            userDao.clearRecoveryCode(rec.userId);
            return Result.fail(generic);
        }
        if (!PasswordUtil.verify(code, rec.codeHash)) {
            return Result.fail(generic);
        }

        userDao.updatePasswordHash(rec.userId, PasswordUtil.hash(newPassword));
        userDao.clearRecoveryCode(rec.userId);
        logDao.log(rec.userId, "PASSWORD_RESET", "USER", rec.userId, "Password reset using recovery code");
        return Result.ok("Password reset successfully. You can now sign in with your new password.");
    }
}
