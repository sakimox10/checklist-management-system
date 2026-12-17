package com.checklist.util;

/** Per-request details (client IP) used by the audit log. Set and cleared by AuthFilter. */
public final class AuditContext {
    private static final ThreadLocal<String> IP = new ThreadLocal<>();
    private AuditContext() {}
    public static void setIp(String ip) { IP.set(ip); }
    public static String ip() { return IP.get(); }
    public static void clear() { IP.remove(); }
}
