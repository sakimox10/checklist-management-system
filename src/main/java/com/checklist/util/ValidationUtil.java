package com.checklist.util;

import java.time.LocalDate;
import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[0-9+()\\-\\s]{7,20}$");

    private ValidationUtil() {}

    public static boolean isBlank(String v) { return v == null || v.trim().isEmpty(); }
    public static String trim(String v) { return v == null ? null : v.trim(); }
    public static boolean isEmail(String v) { return !isBlank(v) && EMAIL.matcher(v.trim()).matches(); }
    public static boolean isPhone(String v) { return isBlank(v) || PHONE.matcher(v.trim()).matches(); }

    public static LocalDate parseDate(String v) {
        if (isBlank(v)) return null;
        try { return LocalDate.parse(v.trim()); } catch (Exception e) { return null; }
    }

    public static Long parseLong(String v) {
        if (isBlank(v)) return null;
        try { return Long.parseLong(v.trim()); } catch (Exception e) { return null; }
    }

    public static String safe(String v) { return v == null ? "" : v; }
}
