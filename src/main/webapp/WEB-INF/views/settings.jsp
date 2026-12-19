<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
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
                <p>Application preferences and account settings.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card" style="max-width: 900px;">
                <div class="card-header">
                    <div>
                        <h3>Settings</h3>
                        <p>Current release configuration.</p>
                    </div>
                </div>
                <div class="card-body">
                    <div class="alert alert-info" style="margin-bottom:20px;">
                        <span>Personal settings (password change, notifications, preferences) are not available in this prototype release. Core account and project management features are fully available.</span>
                    </div>
                    <div class="detail-list" style="border:1px solid var(--line-light); border-radius:10px; overflow:hidden;">
                        <div class="detail-item">
                            <div class="detail-label">Application</div>
                            <div class="detail-value">Checklist Management System</div>
                        </div>
                        <div class="detail-item">
                            <div class="detail-label">Module scope</div>
                            <div class="detail-value">Login, User Management, Project Management</div>
                        </div>
                        <div class="detail-item">
                            <div class="detail-label">Session timeout</div>
                            <div class="detail-value">30 minutes of inactivity</div>
                        </div>
                        <div class="detail-item">
                            <div class="detail-label">Password policy</div>
                            <div class="detail-value">Minimum 8 characters with upper/lower case, number, and special character (enforced when creating users).</div>
                        </div>
                    </div>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
