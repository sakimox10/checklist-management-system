package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.UserDao;
import com.checklist.model.User;
import com.checklist.util.PasswordUtil;

import java.util.Optional;

public class AuthService {
    public static final String SESSION_USER = "authUser";
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    public static class AuthResult {
        public final boolean success;
        public final String message;
        public final User user;
        public AuthResult(boolean success, String message, User user) {
            this.success = success; this.message = message; this.user = user;
        }
        public static AuthResult ok(User u) { return new AuthResult(true, null, u); }
        public static AuthResult fail(String m) { return new AuthResult(false, m, null); }
    }

    public AuthResult authenticate(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return AuthResult.fail("Email and password are required.");
        }
        Optional<User> opt = userDao.findByEmail(email.trim().toLowerCase());
        if (opt.isEmpty()) {
            return AuthResult.fail("Invalid email or password.");
        }
        User u = opt.get();
        if (!PasswordUtil.verify(password, u.getPasswordHash())) {
            return AuthResult.fail("Invalid email or password.");
        }
        if (!u.isActive()) {
            return AuthResult.fail("Your account is inactive. Please contact an administrator.");
        }
        logDao.log(u.getId(), "LOGIN", "USER", u.getId(), "User logged in");
        return AuthResult.ok(u);
    }
}
