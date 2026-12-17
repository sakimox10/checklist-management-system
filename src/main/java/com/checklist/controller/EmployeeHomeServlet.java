package com.checklist.controller;

import com.checklist.util.FlashUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet(name = "EmployeeHomeServlet", urlPatterns = {"/employee/home"})
public class EmployeeHomeServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("activeNav", "home");
        FlashUtil.moveToRequest(req);
        req.getRequestDispatcher("/WEB-INF/views/employee/home.jsp").forward(req, resp);
    }
}
