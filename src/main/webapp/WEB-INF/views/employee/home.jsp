<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Employee Home | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Employee</span><span>/</span><span>Home</span></div>
                <h1>Welcome, <c:out value="${sessionScope.authUser.fullName}"/></h1>
                <p>Your account is active. Employee workspace modules will be available in a future release.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card" style="max-width: 860px;">
                <div class="card-header">
                    <div>
                        <h3>Employee Workspace</h3>
                        <p>This release includes secure sign-in and profile access for employees.</p>
                    </div>
                    <span class="badge badge-active">Account active</span>
                </div>
                <div class="card-body">
                    <div class="empty-state" style="padding:28px 10px;">
                        <div class="empty-icon">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        </div>
                        <h4>No employee modules enabled yet</h4>
                        <p>Checklist execution, document uploads, and review tasks are planned for later phases. For now, you can view your profile and sign out securely.</p>
                        <div style="margin-top:16px;">
                            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/profile">View profile</a>
                        </div>
                    </div>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
