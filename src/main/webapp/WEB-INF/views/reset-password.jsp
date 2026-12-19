<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Choose a new password | Checklist Management System</title>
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

    <section class="login-panel" aria-label="Choose a new password">
        <div class="login-card">
            <div class="login-card-header">
                <div class="eyebrow">Account recovery</div>
                <h2>Choose a new password</h2>
            </div>

            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <c:choose>
                <c:when test="${!tokenUsable}">
                    <p><a class="btn btn-primary btn-block" href="${pageContext.request.contextPath}/forgot-password">Request a new link</a></p>
                </c:when>
                <c:otherwise>
            <form method="post" action="${pageContext.request.contextPath}/reset-password" data-loading data-validate novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <input type="hidden" name="token" value="<c:out value='${token}'/>">
                <div class="form-group">
                    <label class="form-label" for="newPassword">New password <span class="req">*</span></label>
                    <div class="input-wrap">
                        <input class="form-control" type="password" id="newPassword" name="newPassword" autocomplete="new-password"
                               placeholder="Create a new password" data-required>
                        <button type="button" class="toggle-password" data-toggle-password="newPassword" aria-label="Show password">Show</button>
                    </div>
                    <div class="field-error"></div>
                </div>
                <div class="form-group">
                    <label class="form-label" for="confirmPassword">Confirm new password <span class="req">*</span></label>
                    <div class="input-wrap">
                        <input class="form-control" type="password" id="confirmPassword" name="confirmPassword" autocomplete="new-password"
                               placeholder="Re-enter the new password" data-required>
                        <button type="button" class="toggle-password" data-toggle-password="confirmPassword" aria-label="Show password">Show</button>
                    </div>
                    <div class="field-error"></div>
                    <div class="form-hint">Minimum 8 characters, including upper/lower case, a number, and a special character.</div>
                </div>
                <button type="submit" class="btn btn-primary btn-block" data-loading-btn data-loading-text="Saving...">Save new password</button>
            </form>
                </c:otherwise>
            </c:choose>

            <p class="login-note" style="margin-top:16px;">
                <a href="${pageContext.request.contextPath}/login">Back to sign in</a>
            </p>
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
