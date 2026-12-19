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
        // filter choices come from the rows themselves, so every option finds something
        java.util.Map<Long, String> projectsIn = new java.util.LinkedHashMap<>();
        java.util.Map<Long, String> people = new java.util.TreeMap<>();
        java.util.Map<Long, String> peopleNames = new java.util.HashMap<>();
        for (ChecklistItem i : queue) {
            projectsIn.putIfAbsent(i.getProjectId(), i.getProjectCode() + " · " + i.getProjectName());
            for (int k = 0; k < i.getAssigneeIds().size(); k++) peopleNames.put(i.getAssigneeIds().get(k), i.getAssigneeNames().get(k));
        }
        java.util.List<java.util.Map.Entry<Long, String>> peopleSorted = new java.util.ArrayList<>(peopleNames.entrySet());
        peopleSorted.sort(java.util.Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER));
        req.setAttribute("queueProjects", projectsIn);
        req.setAttribute("queuePeople", peopleSorted);
        java.util.List<com.checklist.model.ChecklistDocument> fb = new com.checklist.dao.DocumentDao().withClientFeedback(user.getRole() == Role.ADMIN ? null : user.getId());
        req.setAttribute("clientFeedback", fb);
        java.util.Map<Long, String> fbProjects = new java.util.LinkedHashMap<>();
        for (com.checklist.model.ChecklistDocument d : fb) fbProjects.putIfAbsent(d.getProjectId(), d.getProjectCode() + " · " + d.getProjectName());
        req.setAttribute("feedbackProjects", fbProjects);
        req.setAttribute("clientChangesCount", fb.stream().filter(com.checklist.model.ChecklistDocument::isClientChangesOpen).count());
        req.setAttribute("waitingCount", waiting);
        req.setAttribute("inReviewCount", queue.size() - waiting);
        req.setAttribute("activeNav", "reviews");
        req.getRequestDispatcher("/WEB-INF/views/manager/reviews.jsp").forward(req, resp);
    }
}
