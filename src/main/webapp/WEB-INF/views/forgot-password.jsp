<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Reset password | Checklist Management System</title>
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
            <div class="brand-kicker">Secure account recovery</div>
            <h1>Reset your password safely.</h1>
            <p>We email you a one-time link to choose a new password. It works for every role: Admin, Manager, Employee and Client.</p>
            <div class="brand-features">
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 22s8-3 8-10V7l-8-4-8 4v5c0 7 8 10 8 10z"/></svg>
                    </div>
                    <div><strong>Sent to your registered email.</strong> <span style="color:#c5cbda;">Nobody else sees the link.</span></div>
                </div>
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                    </div>
                    <div><strong>Time-limited.</strong> <span style="color:#c5cbda;">Each link works once and expires in 15 minutes.</span></div>
                </div>
            </div>
        </div>

        <div class="brand-footer">
            Internal operations portal. Authorized personnel only.
        </div>
    </section>

    <section class="login-panel" aria-label="Forgot password">
        <div class="login-card">
            <div class="login-card-header">
                <div class="eyebrow">Account recovery</div>
                <h2>Forgot your password?</h2>
                <p>Enter the email address of your account and we'll send you a reset link.</p>
            </div>

            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <c:if test="${!emailConfigured}">
                <div class="alert alert-info"><span>Password reset by email isn't set up on this server yet. Your administrator needs to add the SMTP settings.</span></div>
            </c:if>

            <c:if test="${!requestDone}">
            <form method="post" action="${pageContext.request.contextPath}/forgot-password" data-loading data-validate novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <div class="form-group">
                    <label class="form-label" for="email">Email address <span class="req">*</span></label>
                    <input class="form-control" type="email" id="email" name="email" autocomplete="username"
                           placeholder="you@company.com" value="<c:out value='${emailValue}'/>" data-required>
                    <div class="field-error"></div>
                </div>
                <button type="submit" class="btn btn-primary btn-block" data-loading-btn data-loading-text="Sending...">Send reset link</button>
            </form>
            </c:if>

            <p class="login-note" style="margin-top:16px;">
                <a href="${pageContext.request.contextPath}/login">Back to sign in</a>
            </p>
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
