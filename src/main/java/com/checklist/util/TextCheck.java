package com.checklist.util;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Junk-text check shared by every reason and comment box (user, template and step deactivation,
 * archive "Other", manager and client "Request changes"). The browser runs the same rules in app.js
 * (CmsText.check), so the message on the page and from the server is the same.
 *
 * Rules: at least 15 characters; at least 3 real words separated by spaces (2+ letters, 3 different);
 * no word longer than 20 letters; words of 4+ letters need a vowel; no letter repeated 3+ times in a row.
 * Short abbreviations such as GST, PAN or TDS are fine.
 */
public final class TextCheck {
    public static final int MIN_LENGTH = 15;
    public static final int MIN_WORDS = 3;
    public static final int MAX_WORD = 20;

    private static final Set<String> MEANINGLESS = Set.of("test", "testing", "ok", "okay", "hi", "hello", "na", "n/a",
            "none", "nil", "abc", "xyz", "asdf", "qwerty", "reason", "no reason", "deactivate", "deactivated", "done",
            "yes", "no", "nothing", "comment", "changes", "change");
    private static final Pattern VOWEL = Pattern.compile("[aeiouy\\u00e0-\\u00ff]");
    private static final Pattern RUN = Pattern.compile("(\\p{L})\\1\\1");

    private TextCheck() {}

    /** Returns an error message, or null when the text reads as a real sentence. {@code what} is e.g. "reason" or "comment". */
    public static String check(String raw, String what) {
        String w = (what == null || what.isBlank()) ? "reason" : what;
        String r = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (r.isEmpty()) return "Please enter a " + w + ".";
        if (MEANINGLESS.contains(r.toLowerCase(Locale.ROOT).replaceAll("[^a-z/ ]", "").trim()))
            return "Please enter a meaningful " + w + ".";
        if (r.length() < MIN_LENGTH) return "The " + w + " must be at least " + MIN_LENGTH + " characters long.";
        if (RUN.matcher(r.toLowerCase(Locale.ROOT)).find())
            return "Please enter a meaningful " + w + " (no letter repeated again and again).";
        int real = 0;
        Set<String> distinct = new HashSet<>();
        for (String token : r.split(" ")) {
            String letters = token.replaceAll("[^\\p{L}]", "").toLowerCase(Locale.ROOT);
            if (letters.length() > MAX_WORD) return "Please enter a meaningful " + w + " (one word is too long, use spaces between words).";
            if (letters.length() >= 4 && !VOWEL.matcher(letters).find()) return "Please enter a meaningful " + w + " (use real words).";
            if (letters.length() >= 2) { real++; distinct.add(letters); }
        }
        if (real < MIN_WORDS || distinct.size() < MIN_WORDS)
            return "Please enter a meaningful " + w + " (at least " + MIN_WORDS + " real words).";
        return null;
    }
}
