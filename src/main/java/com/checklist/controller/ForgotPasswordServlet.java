package com.checklist.controller;

import com.checklist.service.PasswordResetService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

/** Step 1 of email password recovery: ask for the email address and send a one-time link. Public page. */
@WebServlet(name = "ForgotPasswordServlet", urlPatterns = {"/forgot-password"})
public class ForgotPasswordServlet extends HttpServlet {
    private final PasswordResetService resetService = new PasswordResetService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        FlashUtil.moveToRequest(req);
        req.setAttribute("emailConfigured", resetService.emailConfigured());
        req.getRequestDispatcher("/WEB-INF/views/forgot-password.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = req.getParameter("email");
        PasswordResetService.Result r = resetService.requestReset(email);
        req.setAttribute("emailConfigured", resetService.emailConfigured());
        if (r.ok) {
            req.setAttribute("successMessage", r.message);
            req.setAttribute("requestDone", true);
        } else {
            req.setAttribute("errorMessage", r.message);
            req.setAttribute("emailValue", email);
        }
        req.getRequestDispatcher("/WEB-INF/views/forgot-password.jsp").forward(req, resp);
    }
}
