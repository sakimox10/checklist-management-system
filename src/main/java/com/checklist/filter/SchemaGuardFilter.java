package com.checklist.filter;

import com.checklist.util.SchemaCheck;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Runs before every other filter (declared first in web.xml). If MySQL can't be reached, or the v2 migration
 * hasn't been run, every page shows a clear "setup needed" page instead of a generic error.
 */
public class SchemaGuardFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/assets/")) { chain.doFilter(request, response); return; }
        SchemaCheck.Status s = SchemaCheck.status();
        if (s.ok) { chain.doFilter(request, response); return; }
        HttpServletResponse resp = (HttpServletResponse) response;
        resp.setStatus(503);
        resp.setHeader("Cache-Control", "no-store");
        req.setAttribute("schemaStatus", s);
        req.getRequestDispatcher("/WEB-INF/views/setup-required.jsp").forward(req, resp);
    }
}
