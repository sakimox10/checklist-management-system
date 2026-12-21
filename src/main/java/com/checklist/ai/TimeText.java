package com.checklist.ai;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Call times shown as 03:12 (or 1:02:05 past an hour), and read back from drafts. */
public final class TimeText {
    private TimeText() {}
    public static final Pattern TAG = Pattern.compile("\\[(\\d{1,2}:)?(\\d{1,2}):(\\d{2})\\]");

    public static String format(double seconds) {
        long t = Math.max(0, (long) Math.floor(seconds));
        long h = t / 3600, m = (t % 3600) / 60, s = t % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    /** "03:12", "1:02:05", "192" or "192.5" to seconds; null when it isn't a time. */
    public static Double parse(String t) {
        if (t == null) return null;
        t = t.trim().replace("[", "").replace("]", "");
        if (t.isEmpty()) return null;
        Matcher m = Pattern.compile("^(?:(\\d{1,2}):)?(\\d{1,3}):(\\d{2})(?:[.,]\\d+)?$").matcher(t);
        if (m.matches()) {
            int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
            int min = Integer.parseInt(m.group(2)), sec = Integer.parseInt(m.group(3));
            if (sec > 59) return null;
            return (double) (h * 3600 + min * 60 + sec);
        }
        try { double d = Double.parseDouble(t); return d >= 0 ? d : null; } catch (NumberFormatException e) { return null; }
    }

    /** Seconds of a [mm:ss] tag found in a draft line. */
    public static int tagSeconds(Matcher m) {
        int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1).replace(":", ""));
        return h * 3600 + Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3));
    }
}
