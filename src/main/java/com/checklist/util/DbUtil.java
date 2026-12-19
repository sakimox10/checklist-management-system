package com.checklist.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DbUtil {
    private static final Properties PROPS = new Properties();
    private static final String URL;
    private static final String USERNAME;
    private static final String PASSWORD;

    static {
        try (InputStream in = DbUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                throw new IllegalStateException("db.properties not found on classpath");
            }
            PROPS.load(in);
            String envUrl = System.getenv("DB_URL");
            String envUser = System.getenv("DB_USERNAME");
            String envPass = System.getenv("DB_PASSWORD");
            URL = withAppTimeZone(firstNonBlank(envUrl, PROPS.getProperty("db.url")),
                    firstNonBlank(System.getenv("DB_TIME_ZONE"), PROPS.getProperty("db.timeZone")));
            USERNAME = firstNonBlank(envUser, PROPS.getProperty("db.username"));
            PASSWORD = envPass != null ? envPass : PROPS.getProperty("db.password", "");
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (IOException | ClassNotFoundException e) {
            throw new ExceptionInInitializerError("Failed to initialize database configuration: " + e.getMessage());
        }
    }

    private DbUtil() {}

    /**
     * Times were showing 5 hours 30 minutes ahead: db.url said serverTimezone=UTC while MySQL runs on India time.
     * MySQL stores times as plain clock times (CURRENT_TIMESTAMP is the server's local time), so the driver must read
     * them in the same zone the server writes them in. The app and MySQL run on the same computer, so we tell the
     * driver to use this computer's zone (LOCAL) and drop any serverTimezone / connectionTimeZone from the URL.
     * Stored data is not changed. To force another zone, set db.timeZone (or DB_TIME_ZONE), e.g. Asia/Kolkata.
     */
    static String withAppTimeZone(String url, String zone) {
        if (url == null) return null;
        String z = (zone == null || zone.isBlank()) ? "LOCAL" : zone.trim();
        int q = url.indexOf('?');
        String base = q < 0 ? url : url.substring(0, q);
        StringBuilder query = new StringBuilder();
        if (q >= 0) {
            for (String part : url.substring(q + 1).split("&")) {
                if (part.isBlank()) continue;
                String key = part.split("=", 2)[0].trim();
                if (key.equalsIgnoreCase("serverTimezone") || key.equalsIgnoreCase("connectionTimeZone")
                        || key.equalsIgnoreCase("forceConnectionTimeZoneToSession")) continue;
                query.append(part).append('&');
            }
        }
        query.append("connectionTimeZone=").append(z);
        return base + "?" + query;
    }

    private static String firstNonBlank(String a, String b) {
        return (a != null && !a.isBlank()) ? a : b;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USERNAME, PASSWORD);
    }
}
