package com.checklist.controller;

import com.checklist.dao.UserDao;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet(name = "ProfileServlet", urlPatterns = {"/profile"})
public class ProfileServlet extends HttpServlet {
    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User sessionUser = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        User fresh = userDao.findById(sessionUser.getId()).orElse(sessionUser);
        req.setAttribute("profileUser", fresh);
        req.setAttribute("activeNav", "profile");
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/profile.jsp").forward(req, resp);
    }
}
