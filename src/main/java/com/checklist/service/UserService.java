package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.UserDao;
import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.util.PasswordUtil;
import com.checklist.util.ValidationUtil;

import java.util.*;

public class UserService {
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    public static class Result {
        public final boolean ok;
        public final String message;
        public final Long id;
        public Result(boolean ok, String message, Long id) { this.ok = ok; this.message = message; this.id = id; }
        public static Result ok(String m, Long id) { return new Result(true, m, id); }
        public static Result fail(String m) { return new Result(false, m, null); }
    }

    public Result create(User actor, Map<String, String> p) {
        User u = new User();
        String err = bind(u, p, true);
        if (err != null) return Result.fail(err);
        if (userDao.emailExists(u.getEmail(), null)) return Result.fail("A user with this email already exists.");
        if (ValidationUtil.isBlank(p.get("password"))) return Result.fail("Initial password is required.");
        if (!PasswordUtil.isStrong(p.get("password"))) return Result.fail("Password must be at least 8 characters and include upper, lower, number, and special character.");
        // Only employees receive Employee IDs; auto-generate only.
        if (u.getRole() == Role.EMPLOYEE) {
            u.setEmployeeId(userDao.nextEmployeeId());
        } else {
            u.setEmployeeId(null);
        }
        u.setPasswordHash(PasswordUtil.hash(p.get("password")));
        long id = userDao.create(u);
        String msg = "User created successfully.";
        if (u.getEmployeeId() != null) msg = "User created successfully. Assigned Employee ID: " + u.getEmployeeId() + ".";
        logDao.log(actor.getId(), "USER_CREATED", "USER", id, "Created user " + u.getFullName() + " (" + u.getRole() + (u.getEmployeeId() != null ? ", " + u.getEmployeeId() : "") + ")");
        return Result.ok(msg, id);
    }

    public Result update(User actor, long id, Map<String, String> p) {
        Optional<User> existingOpt = userDao.findById(id);
        if (existingOpt.isEmpty()) return Result.fail("User not found.");
        User existing = existingOpt.get();
        User u = new User();
        u.setId(existing.getId());
        u.setEmployeeId(existing.getEmployeeId()); // never editable
        u.setPasswordHash(existing.getPasswordHash());
        String err = bind(u, p, false);
        if (err != null) return Result.fail(err);
        // Employee ID rules: only employees have IDs; preserve existing valid EMP###; never manually changed.
        if (u.getRole() == Role.EMPLOYEE) {
            String cur = existing.getEmployeeId();
            if (cur != null && cur.matches("(?i)^EMP\\d{3,}$")) {
                u.setEmployeeId(cur.toUpperCase());
            } else if (cur == null || cur.isBlank()) {
                u.setEmployeeId(userDao.nextEmployeeId()); // assign missing ID safely
            } else {
                // legacy/bad format on an employee record: keep as-is to avoid data loss (migration handles known cases)
                u.setEmployeeId(cur);
            }
        } else {
            u.setEmployeeId(null);
        }
        if (userDao.emailExists(u.getEmail(), id)) return Result.fail("Another user with this email already exists.");
        // prevent removing last active admin
        if (existing.getRole() == Role.ADMIN && (u.getRole() != Role.ADMIN || !u.isActive())) {
            if (userDao.countByRole(Role.ADMIN) <= 1 && userDao.countActive() > 0) {
                if (existing.isActive()) return Result.fail("Cannot demote or deactivate the last active administrator.");
            }
        }
        u.setId(id);
        userDao.update(u);
        logDao.log(actor.getId(), "USER_UPDATED", "USER", id, "Updated user " + u.getFullName());
        return Result.ok("User updated successfully.", id);
    }

    public Result toggleStatus(User actor, long id, boolean active) {
        Optional<User> opt = userDao.findById(id);
        if (opt.isEmpty()) return Result.fail("User not found.");
        User u = opt.get();
        if (actor.getId().equals(u.getId()) && !active) return Result.fail("You cannot deactivate your own account.");
        if (u.getRole() == Role.ADMIN && !active && userDao.countByRole(Role.ADMIN) <= 1) {
            return Result.fail("Cannot deactivate the last administrator.");
        }
        userDao.updateStatus(id, active);
        logDao.log(actor.getId(), active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "USER", id,
                (active ? "Activated" : "Deactivated") + " user " + u.getFullName());
        return Result.ok("User " + (active ? "activated" : "deactivated") + " successfully.", id);
    }

    private String bind(User u, Map<String, String> p, boolean create) {
        String fullName = ValidationUtil.trim(p.get("fullName"));
        String email = ValidationUtil.trim(p.get("email"));
        String phone = ValidationUtil.trim(p.get("phone"));
        String department = ValidationUtil.trim(p.get("department"));
        String designation = ValidationUtil.trim(p.get("designation"));
        String companyName = ValidationUtil.trim(p.get("companyName"));
        String roleStr = ValidationUtil.trim(p.get("role"));
        String status = ValidationUtil.trim(p.get("status"));

        if (ValidationUtil.isBlank(fullName)) return "Full name is required.";
        if (ValidationUtil.isBlank(email) || !ValidationUtil.isEmail(email)) return "A valid email address is required.";
        if (!ValidationUtil.isPhone(phone)) return "Phone number format is invalid.";
        if (ValidationUtil.isBlank(roleStr)) return "Role is required.";
        Role role;
        try { role = Role.valueOf(roleStr); } catch (Exception e) { return "Invalid role selected."; }
        if (ValidationUtil.isBlank(department)) return "Department is required.";
        if (ValidationUtil.isBlank(designation)) return role == Role.CLIENT ? "Designation/contact title is required." : "Designation is required.";
        if (role == Role.CLIENT && ValidationUtil.isBlank(companyName)) return "Company / client name is required for client accounts.";
        if (role != Role.CLIENT) { companyName = null; }
        boolean active = "INACTIVE".equalsIgnoreCase(status) ? false : true;
        if (status != null && !status.isBlank() && !"ACTIVE".equalsIgnoreCase(status) && !"INACTIVE".equalsIgnoreCase(status)) {
            return "Invalid account status.";
        }

        u.setFullName(fullName);
        u.setEmail(email.toLowerCase());
        u.setPhone(phone);
        // employeeId is system-managed (employees only); never user-editable
        u.setDepartment(department);
        u.setDesignation(designation);
        u.setCompanyName(companyName);
        u.setRole(role);
        u.setActive(active);
        return null;
    }

    public UserDao getUserDao() { return userDao; }
    public ActivityLogDao getLogDao() { return logDao; }
}
