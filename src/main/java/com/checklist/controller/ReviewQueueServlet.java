package com.checklist.controller;

import com.checklist.dao.ChecklistItemDao;
import com.checklist.model.ChecklistItem;
import com.checklist.model.Role;
import com.checklist.model.User;
import com.checklist.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Review Queue: checklist items that employees have submitted and that wait for a reviewer.
 * A Manager sees items in the projects they manage; an Admin sees every project. Archived projects are left out.
 * The decision itself (approve / request changes) is taken on the item page, where ChecklistService
 * checks the reviewer's rights again, so this page only lists work.
 */
@WebServlet(name = "ReviewQueueServlet", urlPatterns = {"/reviews"})
public class ReviewQueueServlet extends HttpServlet {
    private final ChecklistItemDao items = new ChecklistItemDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = (User) req.getSession().getAttribute(AuthService.SESSION_USER);
        if (user == null || (user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER)) {
            resp.sendError(403);
            return;
        }
        List<ChecklistItem> queue = items.reviewQueue(user.getRole() == Role.ADMIN ? null : user.getId());
        long waiting = queue.stream().filter(i -> i.getStatus().name().equals("SUBMITTED")).count();
        req.setAttribute("queue", queue);
        req.setAttribute("waitingCount", waiting);
        req.setAttribute("inReviewCount", queue.size() - waiting);
        req.setAttribute("activeNav", "reviews");
        req.getRequestDispatcher("/WEB-INF/views/manager/reviews.jsp").forward(req, resp);
    }
}
