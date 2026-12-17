package com.checklist.controller;

import com.checklist.filter.AuthFilter;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "LoginServlet", urlPatterns = {"/login"})
public class LoginServlet extends HttpServlet {
    private final AuthService authService = new AuthService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute(AuthService.SESSION_USER) != null) {
            User u = (User) session.getAttribute(AuthService.SESSION_USER);
            resp.sendRedirect(req.getContextPath() + AuthFilter.dashboardFor(u.getRole()));
            return;
        }
        if ("1".equals(req.getParameter("inactive"))) {
            req.setAttribute("errorMessage", "Your session ended because the account is inactive.");
        }
        if ("1".equals(req.getParameter("logout"))) {
            req.setAttribute("successMessage", "You have been signed out securely.");
        }
        // read remembered email
        String remembered = null;
        if (req.getCookies() != null) {
            for (Cookie c : req.getCookies()) {
                if ("rememberEmail".equals(c.getName())) { remembered = c.getValue(); break; }
            }
        }
        req.setAttribute("rememberedEmail", remembered);
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        String remember = req.getParameter("remember");

        AuthService.AuthResult result = authService.authenticate(email, password);
        if (!result.success) {
            req.setAttribute("errorMessage", result.message);
            req.setAttribute("emailValue", email);
            req.setAttribute("rememberedEmail", email);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
            return;
        }

        // session fixation protection
        HttpSession old = req.getSession(false);
        if (old != null) old.invalidate();
        HttpSession session = req.getSession(true);
        session.setAttribute(AuthService.SESSION_USER, result.user);
        session.setMaxInactiveInterval(30 * 60);

        Cookie c = new Cookie("rememberEmail", "on".equals(remember) ? result.user.getEmail() : "");
        c.setHttpOnly(true);
        c.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
        c.setMaxAge("on".equals(remember) ? 60 * 60 * 24 * 14 : 0);
        resp.addCookie(c);

        resp.sendRedirect(req.getContextPath() + AuthFilter.dashboardFor(result.user.getRole()));
    }
}
