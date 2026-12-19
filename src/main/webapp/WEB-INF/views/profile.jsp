<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Profile | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Account</span><span>/</span><span>Profile</span></div>
                <h1>My Profile</h1>
                <p>Your account information.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="detail-card" style="max-width: 900px;">
                <div class="card-header">
                    <div class="flex items-center gap-16">
                        <div class="avatar lg light"><c:out value="${fn:substring(profileUser.fullName,0,1)}"/></div>
                        <div>
                            <h3 style="margin-bottom:4px;"><c:out value="${profileUser.fullName}"/></h3>
                            <p><c:out value="${profileUser.email}"/></p>
                        </div>
                    </div>
                    <span class="badge ${profileUser.active ? 'badge-active' : 'badge-inactive'}">${profileUser.active ? 'Active' : 'Inactive'}</span>
                </div>
                <div class="detail-list">
                    <div class="detail-item"><div class="detail-label">Full name</div><div class="detail-value"><c:out value="${profileUser.fullName}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Email</div><div class="detail-value"><c:out value="${profileUser.email}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Role</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(profileUser.role.name())}"><c:out value="${profileUser.role.label()}"/></span></div></div>
                    <div class="detail-item"><div class="detail-label">Employee ID</div><div class="detail-value"><c:out value="${empty profileUser.employeeId ? '—' : profileUser.employeeId}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Department</div><div class="detail-value"><c:out value="${profileUser.department}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Designation</div><div class="detail-value"><c:out value="${profileUser.designation}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Company / client</div><div class="detail-value"><c:out value="${empty profileUser.companyName ? '—' : profileUser.companyName}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Phone</div><div class="detail-value"><c:out value="${empty profileUser.phone ? '—' : profileUser.phone}"/></div></div>
                    <div class="detail-item"><div class="detail-label">Member since</div><div class="detail-value"><c:out value="${cms:when(profileUser.createdAt)}"/></div></div>
                </div>
            </div>
            <div class="alert alert-info" style="max-width:900px;">
                <span>Profile editing and password changes are not included in this release. Contact an administrator for account updates.</span>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
