package com.checklist.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class FlashUtil {
    private FlashUtil() {}

    public static void set(HttpSession session, String type, String message) {
        session.setAttribute("flashType", type);
        session.setAttribute("flashMessage", message);
    }

    public static void moveToRequest(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return;
        Object type = session.getAttribute("flashType");
        Object msg = session.getAttribute("flashMessage");
        if (msg != null) {
            request.setAttribute("flashType", type);
            request.setAttribute("flashMessage", msg);
            session.removeAttribute("flashType");
            session.removeAttribute("flashMessage");
        }
    }
}
