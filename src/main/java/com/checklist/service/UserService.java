package com.checklist.service;

import com.checklist.dao.ActivityLogDao;
import com.checklist.dao.UserDao;
import com.checklist.dao.UserStatusHistoryDao;
import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.util.PasswordUtil;
import com.checklist.util.ValidationUtil;

import java.util.*;

public class UserService {
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final UserStatusHistoryDao historyDao = new UserStatusHistoryDao();
    private final AuditService audit = new AuditService();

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
        if (u.getEmployeeId() != null) userDao.registerEmployeeId(u.getEmployeeId(), id);
        audit.entry(actor, "USER_CREATED", AuditService.M_USERS).record("USER", id)
                .change(null, u.getRole().name() + (u.getEmployeeId() != null ? ", " + u.getEmployeeId() : "") + (u.isActive() ? ", ACTIVE" : ", INACTIVE"))
                .details("Created user " + u.getFullName() + " (" + u.getEmail() + ")").write();
        String msg = "User created successfully.";
        if (u.getEmployeeId() != null) msg = "User created successfully. Assigned Employee ID: " + u.getEmployeeId() + ".";
        logDao.log(actor.getId(), "USER_CREATED", "USER", id, "Created user " + u.getFullName() + " (" + u.getRole() + (u.getEmployeeId() != null ? ", " + u.getEmployeeId() : "") + ")");
        return Result.ok(msg, id);
    }

    public static final String MSG_NO_CHANGES = "No changes detected. Nothing to update.";
    public static final String MSG_SAVED = "Changes saved successfully.";
    public static final String MSG_DUP_EMP_ID = "This Employee ID already exists. Please enter a different ID.";

    /**
     * Admin edit. Full name, email and role are locked and ignored even if posted.
     * Editable: phone, department, designation, company (clients) and Employee ID (employees only).
     * Account status is changed only through activate/deactivate.
     */
    public Result update(User actor, long id, Map<String, String> p) {
        Optional<User> existingOpt = userDao.findById(id);
        if (existingOpt.isEmpty()) return Result.fail("User not found.");
        User ex = existingOpt.get();

        String phone = blankToNull(ValidationUtil.trim(p.get("phone")));
        String department = ValidationUtil.trim(p.get("department"));
        String designation = ValidationUtil.trim(p.get("designation"));
        String companyName = blankToNull(ValidationUtil.trim(p.get("companyName")));
        String employeeId = blankToNull(ValidationUtil.trim(p.get("employeeId")));

        if (!ValidationUtil.isPhone(phone)) return Result.fail("Phone number format is invalid.");
        if (ValidationUtil.isBlank(department)) return Result.fail("Department is required.");
        if (ValidationUtil.isBlank(designation)) return Result.fail(ex.getRole() == Role.CLIENT ? "Designation/contact title is required." : "Designation is required.");
        if (ex.getRole() == Role.CLIENT) {
            if (companyName == null) return Result.fail("Company / client name is required for client accounts.");
        } else {
            companyName = ex.getCompanyName(); // not editable for internal roles
        }

        if (ex.getRole() == Role.EMPLOYEE) {
            if (employeeId == null) return Result.fail("Employee ID is required for employees.");
            employeeId = employeeId.toUpperCase();
            if (!employeeId.matches("^EMP\\d{3,}$")) return Result.fail("Employee ID must look like EMP001 (EMP followed by at least 3 digits).");
        } else {
            employeeId = ex.getEmployeeId(); // other roles never get one; keep stored value untouched
        }

        Map<String, String[]> diffs = new LinkedHashMap<>();
        diff(diffs, "Phone", ex.getPhone(), phone);
        diff(diffs, "Department", ex.getDepartment(), department);
        diff(diffs, "Designation", ex.getDesignation(), designation);
        diff(diffs, "Company", ex.getCompanyName(), companyName);
        boolean idChanged = !Objects.equals(blankToNull(ex.getEmployeeId()), employeeId);
        if (diffs.isEmpty() && !idChanged) return Result.ok(MSG_NO_CHANGES, id);

        if (idChanged && userDao.employeeIdTaken(employeeId, id)) return Result.fail(MSG_DUP_EMP_ID);
        try {
            userDao.updateEditableFields(id, phone, department, designation, companyName, employeeId);
        } catch (UserDao.DuplicateEmployeeIdException e) {
            return Result.fail(MSG_DUP_EMP_ID);
        }
        if (idChanged) {
            if (ex.getEmployeeId() != null) userDao.retireEmployeeId(ex.getEmployeeId());
            userDao.registerEmployeeId(employeeId, id);
            audit.entry(actor, "EMPLOYEE_ID_CHANGED", AuditService.M_EMPLOYEES).record("USER", id)
                    .change(ex.getEmployeeId(), employeeId).details("Employee ID changed for " + ex.getFullName()).write();
            logDao.log(actor.getId(), "EMPLOYEE_ID_CHANGED", "USER", id,
                    "Changed Employee ID of " + ex.getFullName() + " from " + ex.getEmployeeId() + " to " + employeeId);
        }
        if (!diffs.isEmpty()) {
            StringBuilder prev = new StringBuilder(), next = new StringBuilder();
            for (Map.Entry<String, String[]> d : diffs.entrySet()) {
                if (prev.length() > 0) { prev.append("; "); next.append("; "); }
                prev.append(d.getKey()).append(": ").append(d.getValue()[0] == null ? "(blank)" : d.getValue()[0]);
                next.append(d.getKey()).append(": ").append(d.getValue()[1] == null ? "(blank)" : d.getValue()[1]);
            }
            boolean emp = ex.getRole() == Role.EMPLOYEE;
            audit.entry(actor, emp ? "EMPLOYEE_UPDATED" : "USER_UPDATED", emp ? AuditService.M_EMPLOYEES : AuditService.M_USERS)
                    .record("USER", id).change(prev.toString(), next.toString())
                    .details("Updated details of " + ex.getFullName()).write();
            logDao.log(actor.getId(), "USER_UPDATED", "USER", id, "Updated user " + ex.getFullName());
        }
        return Result.ok(MSG_SAVED, id);
    }

    private static final Set<String> MEANINGLESS = Set.of("test", "testing", "ok", "okay", "hi", "hello", "na", "n/a",
            "none", "nil", "abc", "xyz", "asdf", "qwerty", "reason", "no reason", "deactivate", "deactivated", "done", "yes", "no", "nothing");

    /** Returns an error message, or null when the reason is acceptable. */
    public static String validateReason(String raw) {
        String r = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (r.isEmpty()) return "Please enter a reason for deactivation.";
        if (MEANINGLESS.contains(r.toLowerCase().replaceAll("[^a-z/ ]", "").trim()))
            return "Please enter a meaningful reason for deactivation.";
        if (r.length() < 15) return "The reason must be at least 15 characters long.";
        String[] words = r.split(" ");
        int realWords = 0;
        Set<String> distinct = new HashSet<>();
        for (String w : words) {
            String letters = w.replaceAll("[^\\p{L}]", "").toLowerCase();
            if (letters.length() >= 2 && !letters.matches("(.)\\1+")) { realWords++; distinct.add(letters); }
        }
        if (realWords < 2 || distinct.size() < 2) return "Please enter a meaningful reason for deactivation (at least two real words).";
        long uniqueChars = r.toLowerCase().chars().filter(Character::isLetter).distinct().count();
        if (uniqueChars < 5) return "Please enter a meaningful reason for deactivation.";
        return null;
    }

    public Result deactivate(User actor, long id, String reason) {
        Optional<User> opt = userDao.findById(id);
        if (opt.isEmpty()) return Result.fail("User not found.");
        User u = opt.get();
        if (!u.isActive()) return Result.fail("This account is already inactive.");
        if (actor.getId().equals(u.getId())) return Result.fail("You cannot deactivate your own account.");
        if (u.getRole() == Role.ADMIN && userDao.countActiveByRole(Role.ADMIN) <= 1) return Result.fail("Cannot deactivate the last administrator.");
        String err = validateReason(reason);
        if (err != null) return Result.fail(err);
        String clean = reason.trim();
        historyDao.changeStatus(id, false, clean, actor.getId());
        audit.entry(actor, "USER_DEACTIVATED", AuditService.M_USERS).record("USER", id)
                .change("ACTIVE", "INACTIVE").reason(clean).details("Deactivated " + u.getFullName()).write();
        logDao.log(actor.getId(), "USER_DEACTIVATED", "USER", id, "Deactivated user " + u.getFullName());
        return Result.ok("User deactivated successfully.", id);
    }

    public Result activate(User actor, long id) {
        Optional<User> opt = userDao.findById(id);
        if (opt.isEmpty()) return Result.fail("User not found.");
        User u = opt.get();
        if (u.isActive()) return Result.fail("This account is already active.");
        historyDao.changeStatus(id, true, null, actor.getId());
        audit.entry(actor, "USER_ACTIVATED", AuditService.M_USERS).record("USER", id)
                .change("INACTIVE", "ACTIVE").details("Activated " + u.getFullName()).write();
        logDao.log(actor.getId(), "USER_ACTIVATED", "USER", id, "Activated user " + u.getFullName());
        return Result.ok("User activated successfully.", id);
    }

    private static void diff(Map<String, String[]> out, String label, String a, String b) {
        String x = blankToNull(a), y = blankToNull(b);
        if (!Objects.equals(x, y)) out.put(label, new String[]{x, y});
    }

    private static String blankToNull(String v) { return v == null || v.trim().isEmpty() ? null : v.trim(); }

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

    public UserStatusHistoryDao getHistoryDao() { return historyDao; }
    public UserDao getUserDao() { return userDao; }
    public ActivityLogDao getLogDao() { return logDao; }
}
