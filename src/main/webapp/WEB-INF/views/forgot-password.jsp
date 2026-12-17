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
            <p>Use the recovery code provided by your administrator to set a new password for your account.</p>
            <div class="brand-features">
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 22s8-3 8-10V7l-8-4-8 4v5c0 7 8 10 8 10z"/></svg>
                    </div>
                    <div><strong>Admin-issued recovery code.</strong> <span style="color:#c5cbda;">Codes are generated securely and shown only once.</span></div>
                </div>
                <div class="brand-feature">
                    <div class="bf-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg>
                    </div>
                    <div><strong>Time-limited.</strong> <span style="color:#c5cbda;">Recovery codes expire and can be used once.</span></div>
                </div>
            </div>
        </div>

        <div class="brand-footer">
            Internal operations portal. Authorized personnel only.
        </div>
    </section>

    <section class="login-panel" aria-label="Reset password">
        <div class="login-card">
            <div class="login-card-header">
                <div class="eyebrow">Account recovery</div>
                <h2>Reset your password</h2>
                <p>Enter your registered email, recovery code, and a new password.</p>
            </div>

            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <form method="post" action="${pageContext.request.contextPath}/forgot-password" data-loading data-validate novalidate>
                <input type="hidden" name="_csrf" value="${csrfToken}">

                <div class="form-group">
                    <label class="form-label" for="email">Registered email address <span class="req">*</span></label>
                    <input class="form-control" type="email" id="email" name="email" autocomplete="username"
                           placeholder="you@company.com" value="<c:out value='${emailValue}'/>" data-required>
                    <div class="field-error"></div>
                </div>

                <div class="form-group">
                    <label class="form-label" for="recoveryCode">Recovery code <span class="req">*</span></label>
                    <input class="form-control" type="text" id="recoveryCode" name="recoveryCode" autocomplete="one-time-code"
                           placeholder="Enter the code from your administrator" data-required>
                    <div class="field-error"></div>
                    <div class="form-hint">Ask your administrator to generate a recovery code for your account.</div>
                </div>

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

                <button type="submit" class="btn btn-primary btn-block" data-loading-btn data-loading-text="Resetting password...">Reset password</button>
            </form>

            <p class="login-note" style="margin-top:16px;">
                <a href="${pageContext.request.contextPath}/login">Back to sign in</a>
            </p>
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
