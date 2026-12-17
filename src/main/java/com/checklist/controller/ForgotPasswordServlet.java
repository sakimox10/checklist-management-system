package com.checklist.controller;

import com.checklist.service.PasswordResetService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "ForgotPasswordServlet", urlPatterns = {"/forgot-password"})
public class ForgotPasswordServlet extends HttpServlet {
    private final PasswordResetService resetService = new PasswordResetService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/forgot-password.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = req.getParameter("email");
        String code = req.getParameter("recoveryCode");
        String password = req.getParameter("newPassword");
        String confirm = req.getParameter("confirmPassword");

        PasswordResetService.Result r = resetService.resetPassword(email, code, password, confirm);
        if (!r.ok) {
            req.setAttribute("errorMessage", r.message);
            req.setAttribute("emailValue", email);
            req.getRequestDispatcher("/WEB-INF/views/forgot-password.jsp").forward(req, resp);
            return;
        }
        FlashUtil.set(req.getSession(), "success", r.message);
        resp.sendRedirect(req.getContextPath() + "/login");
    }
}
