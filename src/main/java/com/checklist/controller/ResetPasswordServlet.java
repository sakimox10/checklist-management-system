package com.checklist.controller;

import com.checklist.service.PasswordResetService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

/** Step 2 of email password recovery: the emailed link opens this page to choose a new password. Public page. */
@WebServlet(name = "ResetPasswordServlet", urlPatterns = {"/reset-password"})
public class ResetPasswordServlet extends HttpServlet {
    private final PasswordResetService resetService = new PasswordResetService();

    private static void noLeak(HttpServletResponse resp) {
        // The token is in the URL: don't let it leak through the Referer header or caches.
        resp.setHeader("Referrer-Policy", "no-referrer");
        resp.setHeader("Cache-Control", "no-store");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        noLeak(resp);
        String token = req.getParameter("token");
        boolean usable = resetService.isUsable(token);
        req.setAttribute("tokenUsable", usable);
        if (usable) req.setAttribute("token", token);
        else req.setAttribute("errorMessage", PasswordResetService.MSG_BAD_LINK);
        req.getRequestDispatcher("/WEB-INF/views/reset-password.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        noLeak(resp);
        String token = req.getParameter("token");
        PasswordResetService.Result r = resetService.resetPassword(token, req.getParameter("newPassword"), req.getParameter("confirmPassword"));
        if (r.ok) {
            FlashUtil.set(req.getSession(), "success", r.message);
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        boolean usable = resetService.isUsable(token);
        req.setAttribute("tokenUsable", usable);
        if (usable) req.setAttribute("token", token);
        req.setAttribute("errorMessage", r.message);
        req.getRequestDispatcher("/WEB-INF/views/reset-password.jsp").forward(req, resp);
    }
}
