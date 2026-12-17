package com.checklist.filter;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

@WebFilter("/*")
public class CsrfFilter implements Filter {
    public static final String CSRF_ATTR = "csrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(CSRF_ATTR);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(CSRF_ATTR, token);
        }
        req.setAttribute(CSRF_ATTR, token);

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/assets/")) {
            chain.doFilter(request, response);
            return;
        }

        if (!SAFE.contains(req.getMethod().toUpperCase())) {
            String formToken = req.getParameter("_csrf");
            if (formToken == null || !formToken.equals(token)) {
                resp.setStatus(403);
                req.setAttribute("errorMessage", "Your session token is invalid or expired. Please refresh and try again.");
                req.getRequestDispatcher("/WEB-INF/views/error-403.jsp").forward(req, resp);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
