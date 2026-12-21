<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Settings | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Account</span><span>/</span><span>Settings</span></div>
                <h1>Settings</h1>
                <p>Change your password and choose which emails you get. Your details are on the <a href="${pageContext.request.contextPath}/profile">Profile</a> page.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="settings-grid">
                <div class="card" id="password">
                    <div class="card-header">
                        <div>
                            <h3>Change password</h3>
                            <p>You need your current password to set a new one.</p>
                        </div>
                    </div>
                    <div class="card-body">
                        <form method="post" action="${pageContext.request.contextPath}/settings/password" data-validate novalidate autocomplete="off">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <div class="form-group">
                                <label class="form-label" for="currentPassword">Current password <span class="req">*</span></label>
                                <div class="input-wrap">
                                    <input class="form-control" type="password" id="currentPassword" name="currentPassword" autocomplete="current-password" data-required>
                                    <button type="button" class="toggle-password" data-toggle-password="currentPassword" aria-label="Show password">Show</button>
                                </div>
                                <div class="field-error"></div>
                            </div>
                            <div class="form-group">
                                <label class="form-label" for="newPassword">New password <span class="req">*</span></label>
                                <div class="input-wrap">
                                    <input class="form-control" type="password" id="newPassword" name="newPassword" autocomplete="new-password" data-required>
                                    <button type="button" class="toggle-password" data-toggle-password="newPassword" aria-label="Show password">Show</button>
                                </div>
                                <div class="field-error"></div>
                            </div>
                            <div class="form-group">
                                <label class="form-label" for="confirmPassword">Confirm new password <span class="req">*</span></label>
                                <div class="input-wrap">
                                    <input class="form-control" type="password" id="confirmPassword" name="confirmPassword" autocomplete="new-password" data-required>
                                    <button type="button" class="toggle-password" data-toggle-password="confirmPassword" aria-label="Show password">Show</button>
                                </div>
                                <div class="field-error"></div>
                                <div class="form-hint">Minimum 8 characters, including upper/lower case, a number, and a special character.</div>
                            </div>
                            <button type="submit" class="btn btn-primary" data-loading-btn data-loading-text="Saving...">Change password</button>
                        </form>
                    </div>
                </div>

                <div class="card" id="alerts">
                    <div class="card-header">
                        <div>
                            <h3>Email alerts</h3>
                            <p>Emails go to <strong><c:out value="${sessionScope.authUser.email}"/></strong>. Turn off any you don't want.</p>
                        </div>
                    </div>
                    <div class="card-body">
                        <c:if test="${!emailConfigured}">
                            <div class="alert alert-info" style="margin-bottom:16px;"><span>Email isn't set up on this server yet, so no emails go out for now. Your choices are saved and will be used once it is.</span></div>
                        </c:if>
                        <form method="post" action="${pageContext.request.contextPath}/settings/alerts">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <ul class="switch-list">
                                <c:forEach var="t" items="${alertTypes}">
                                    <li>
                                        <label class="switch-row">
                                            <span class="switch-text">
                                                <span class="switch-title"><c:out value="${t.label}"/></span>
                                                <span class="small muted"><c:out value="${t.description}"/></span>
                                            </span>
                                            <input type="checkbox" class="switch-input" name="alert" value="${t.key}" ${alertOn[t.key] ? 'checked' : ''}>
                                            <span class="switch" aria-hidden="true"></span>
                                        </label>
                                    </li>
                                </c:forEach>
                            </ul>
                            <button type="submit" class="btn btn-primary" style="margin-top:16px;">Save email settings</button>
                        </form>
                    </div>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
