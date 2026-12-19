package com.checklist.util;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * One place for how dates and times look on every page:
 * times as "19 Dec, 4:50 PM" (year added when it is not this year), dates as "19 Dec 2026".
 * Used by the models' *Text getters and by the JSP function cms:when(...).
 */
public final class Dates {
    private static final DateTimeFormatter TIME_THIS_YEAR = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_OTHER_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private Dates() {}

    public static String when(LocalDateTime t) {
        if (t == null) return "";
        return (t.getYear() == LocalDate.now().getYear() ? TIME_THIS_YEAR : TIME_OTHER_YEAR).format(t);
    }

    public static String day(LocalDate d) {
        return d == null ? "" : DAY.format(d);
    }

    /** Formats whatever a page hands over: LocalDateTime, LocalDate, Timestamp or a "2026-12-19 22:20:02" string. */
    public static String show(Object o) {
        if (o == null) return "";
        if (o instanceof LocalDateTime t) return when(t);
        if (o instanceof LocalDate d) return day(d);
        if (o instanceof Timestamp ts) return when(ts.toLocalDateTime());
        if (o instanceof java.util.Date d) return when(new Timestamp(d.getTime()).toLocalDateTime());
        String s = o.toString().trim();
        if (s.isEmpty()) return "";
        try {
            if (s.length() == 10) return day(LocalDate.parse(s));
            String iso = s.replace(' ', 'T');
            int dot = iso.indexOf('.');
            if (dot > 0) iso = iso.substring(0, dot);
            return when(LocalDateTime.parse(iso));
        } catch (RuntimeException e) {
            return s;
        }
    }
}
