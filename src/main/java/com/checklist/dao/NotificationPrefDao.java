package com.checklist.dao;

import java.util.HashMap;
import java.util.Map;

/** Each person's email alert switches (user_notification_prefs). No row means the alert is on. */
public class NotificationPrefDao {

    public boolean isEnabled(long userId, String key) {
        Boolean b = JdbcHelper.one("SELECT enabled FROM user_notification_prefs WHERE user_id=? AND alert_key=?",
                rs -> rs.getBoolean(1), userId, key);
        return b == null || b;
    }

    /** Saved switches for the user (only those they changed). */
    public Map<String, Boolean> saved(long userId) {
        Map<String, Boolean> m = new HashMap<>();
        for (Object[] r : JdbcHelper.list("SELECT alert_key, enabled FROM user_notification_prefs WHERE user_id=?",
                rs -> new Object[]{rs.getString(1), rs.getBoolean(2)}, userId)) {
            m.put((String) r[0], (Boolean) r[1]);
        }
        return m;
    }

    public void set(long userId, String key, boolean enabled) {
        JdbcHelper.update("INSERT INTO user_notification_prefs (user_id, alert_key, enabled) VALUES (?,?,?) " +
                "ON DUPLICATE KEY UPDATE enabled=VALUES(enabled)", userId, key, enabled);
    }
}
