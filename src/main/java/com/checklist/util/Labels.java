package com.checklist.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One spelling for every status shown on a page: "In Progress", not "IN_PROGRESS" or "IN PROGRESS".
 * Older activity rows were written with raw codes, so pages pass text through here when they show it.
 */
public final class Labels {
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    static {
        for (var s : com.checklist.model.ProjectStatus.values()) LABELS.put(s.name(), s.getLabel());
        for (var s : com.checklist.model.ChecklistStatus.values()) LABELS.putIfAbsent(s.name(), s.getLabel());
        for (var s : com.checklist.model.ProjectPriority.values()) LABELS.put(s.name(), s.getLabel());
        LABELS.put("ACTIVE", "Active");
        LABELS.put("INACTIVE", "Inactive");
        LABELS.put("ADMIN", "Admin");
        LABELS.put("MANAGER", "Manager");
        LABELS.put("EMPLOYEE", "Employee");
        LABELS.put("CLIENT", "Client");
    }
    // Upper-case codes only (written as IN_PROGRESS or IN PROGRESS), longest first, as whole words.
    private static final String ALT = LABELS.keySet().stream().sorted((a, b) -> b.length() - a.length())
            .map(k -> k.replace("_", "[_ ]")).collect(java.util.stream.Collectors.joining("|"));
    private static final Pattern CODES = Pattern.compile("(?<![A-Za-z0-9_])(" + ALT + ")(?![A-Za-z0-9_])");

    private static final Pattern PHRASE = Pattern.compile(
            "(?i:\\b(from|to|status:?|previous status:?)\\s+)(" + ALT + ")(?![A-Za-z0-9_])");

    private Labels() {}

    /**
     * For free text such as activity lines: only replaces a code right after "from", "to" or "status",
     * so a project named "GST CLIENT ONBOARDING" is shown as typed.
     */
    public static String phrases(String s) {
        if (s == null || s.isEmpty()) return s == null ? "" : s;
        Matcher m = PHRASE.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String code = m.group(2);
            String label = LABELS.get(code.replace(' ', '_'));
            String whole = m.group();
            String rep = label == null ? whole : whole.substring(0, whole.length() - code.length()) + label;
            m.appendReplacement(out, Matcher.quoteReplacement(rep));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Label for an enum or a code. In "MANAGER, EMP003, ACTIVE" each part that is a whole code is replaced; other text is kept. */
    public static String status(Object o) {
        if (o == null) return "";
        if (o instanceof com.checklist.model.ProjectStatus s) return s.getLabel();
        if (o instanceof com.checklist.model.ChecklistStatus s) return s.getLabel();
        if (o instanceof com.checklist.model.ProjectPriority p) return p.getLabel();
        String[] parts = o.toString().split(", ", -1);
        for (int i = 0; i < parts.length; i++) {
            String key = parts[i].trim().replace(' ', '_');
            if (LABELS.containsKey(key) && key.equals(key.toUpperCase())) parts[i] = LABELS.get(key);
        }
        return String.join(", ", parts);
    }

    public static String text(String s) {
        if (s == null || s.isEmpty()) return s == null ? "" : s;
        Matcher m = CODES.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String label = LABELS.get(m.group(1).replace(' ', '_'));
            m.appendReplacement(out, Matcher.quoteReplacement(label == null ? m.group(1) : label));
        }
        m.appendTail(out);
        return out.toString();
    }
}
