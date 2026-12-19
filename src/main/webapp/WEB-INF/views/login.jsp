<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Sign in | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="login-page">
    <section class="login-brand" aria-label="Product overview">
        <div class="brand-mark">
            <div class="brand-icon">C</div>
            <div>
                <div class="brand-name">Checklist Management System</div>
                <div class="brand-sub">Compliance &amp; Quality Operations Portal</div>
            </div>
        </div>

        <div class="brand-hero">
            <div class="brand-kicker">Enterprise compliance workspace</div>
            <h1>Clarity and control for quality operations.</h1>
            <p>A secure, structured workspace for managing users, projects, and compliance activities with confidence and accountability.</p>
            <div class="brand-features">
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 22s8-3 8-10V7l-8-4-8 4v5c0 7 8 10 8 10z"/></svg>
                    </div>
                    <div><strong>Role-based access.</strong> <span style="color:#c5cbda;">Secure, permission-aware workflows for every team member.</span></div>
                </div>
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                    </div>
                    <div><strong>Operational visibility.</strong> <span style="color:#c5cbda;">Track project status, ownership, and activity in one place.</span></div>
                </div>
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                    </div>
                    <div><strong>Accountable records.</strong> <span style="color:#c5cbda;">Clear audit-friendly activity for key management actions.</span></div>
                </div>
            </div>
        </div>

        <div class="brand-footer">
            Internal operations portal. Authorized personnel only.
        </div>
    </section>

    <section class="login-panel" aria-label="Sign in">
        <div class="login-card">
            <div class="login-card-header">
                <div class="eyebrow">Welcome back</div>
                <h2>Sign in to your account</h2>
                <p>Enter your credentials to access the portal.</p>
            </div>

            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <form method="post" action="${pageContext.request.contextPath}/login" data-loading data-validate novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">

                <div class="form-group">
                    <label class="form-label" for="email">Email address <span class="req">*</span></label>
                    <input class="form-control" type="email" id="email" name="email" autocomplete="username"
                           placeholder="you@company.com" value="<c:out value='${not empty emailValue ? emailValue : rememberedEmail}'/>" data-required>
                    <div class="field-error"></div>
                </div>

                <div class="form-group">
                    <label class="form-label" for="password">Password <span class="req">*</span></label>
                    <div class="input-wrap">
                        <input class="form-control" type="password" id="password" name="password" autocomplete="current-password"
                               placeholder="Enter your password" data-required>
                        <button type="button" class="toggle-password" data-toggle-password="password" aria-label="Show password">Show</button>
                    </div>
                    <div class="field-error"></div>
                </div>

                <div class="login-meta">
                    <label class="remember">
                        <input type="checkbox" name="remember" value="on" <c:if test="${not empty rememberedEmail}">checked</c:if>>
                        <span>Remember me</span>
                    </label>
                    <a class="link-muted" href="${pageContext.request.contextPath}/forgot-password">Forgot password?</a>
                </div>

               

                <button type="submit" class="btn btn-primary btn-block" data-loading-btn data-loading-text="Signing in...">Sign in</button>
            </form>

            
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
