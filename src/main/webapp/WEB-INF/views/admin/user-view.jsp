<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>User Details | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb">
                    <a href="${pageContext.request.contextPath}/admin/dashboard">Admin</a><span>/</span>
                    <a href="${pageContext.request.contextPath}/admin/users">User Management</a><span>/</span>
                    <span>User #${userRecord.id}</span>
                </div>
                <h1><c:out value="${userRecord.fullName}"/></h1>
                <p>User profile and account access details.</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin/users/${userRecord.id}/edit">Edit user</a>
                <form method="post" action="${pageContext.request.contextPath}/admin/users/${userRecord.id}/status" style="display:inline;">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="active" value="${userRecord.active ? 'false' : 'true'}">
                    <input type="hidden" name="returnTo" value="/admin/users/${userRecord.id}">
                    <button type="submit" class="btn ${userRecord.active ? 'btn-danger' : 'btn-primary'}"
                            data-confirm="${userRecord.active ? 'Deactivate this user? They will no longer be able to sign in.' : 'Activate this user? They will be able to sign in again.'}"
                            data-confirm-title="${userRecord.active ? 'Deactivate user' : 'Activate user'}"
                            data-confirm-label="${userRecord.active ? 'Deactivate' : 'Activate'}"
                            data-confirm-danger="${userRecord.active ? 'true' : 'false'}"
                            data-active="${userRecord.active ? 'false' : 'true'}"
                            data-return-to="/admin/users/${userRecord.id}">
                        ${userRecord.active ? 'Deactivate' : 'Activate'}
                    </button>
                </form>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <c:if test="${not empty recoveryCodeOnce}">
                <div class="alert alert-warning" style="margin-bottom:16px;">
                    <div>
                        <strong>Recovery code (shown once):</strong>
                        <div style="font-size:20px; font-weight:700; letter-spacing:1px; margin:8px 0;"><c:out value="${recoveryCodeOnce}"/></div>
                        <div class="small muted">Share this code securely with the user. It expires in 15 minutes and can be used once. It will not be shown again.</div>
                    </div>
                </div>
            </c:if>

            <div class="detail-grid">
                <div>
                    <div class="detail-card">
                        <div class="card-header">
                            <div>
                                <h3>Account information</h3>
                                <p>Core user details and access configuration.</p>
                            </div>
                            <span class="badge ${userRecord.active ? 'badge-active' : 'badge-inactive'}">${userRecord.active ? 'Active' : 'Inactive'}</span>
                        </div>
                        <div class="detail-list">
                            <div class="detail-item"><div class="detail-label">User ID</div><div class="detail-value">#<c:out value="${userRecord.id}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Employee ID</div><div class="detail-value"><c:out value="${empty userRecord.employeeId ? '—' : userRecord.employeeId}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Full name</div><div class="detail-value"><c:out value="${userRecord.fullName}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Email address</div><div class="detail-value"><c:out value="${userRecord.email}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Phone number</div><div class="detail-value"><c:out value="${empty userRecord.phone ? '—' : userRecord.phone}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Role</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(userRecord.role.name())}"><c:out value="${userRecord.role.label()}"/></span></div></div>
                            <div class="detail-item"><div class="detail-label">Department</div><div class="detail-value"><c:out value="${userRecord.department}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Designation</div><div class="detail-value"><c:out value="${userRecord.designation}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Company / client</div><div class="detail-value"><c:out value="${empty userRecord.companyName ? '—' : userRecord.companyName}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Account created</div><div class="detail-value"><c:out value="${userRecord.createdAt}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Last updated</div><div class="detail-value"><c:out value="${userRecord.updatedAt}"/></div></div>
                        </div>
                    </div>
                </div>

                <div>
                    <div class="detail-card" style="margin-bottom:16px;">
                        <div class="card-header">
                            <div>
                                <h3>Password recovery</h3>
                                <p>Generate a one-time recovery code for this user.</p>
                            </div>
                        </div>
                        <div class="card-body">
                            <p class="small muted" style="margin-top:0;">Use this when a user forgot their password. The code is shown only once, expires in 15 minutes, and is invalid after use.</p>
                            <form method="post" action="${pageContext.request.contextPath}/admin/users/${userRecord.id}/recovery-code">
                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                <button type="submit" class="btn btn-secondary">Generate recovery code</button>
                            </form>
                        </div>
                    </div>
                    <div class="detail-card">
                        <div class="card-header">
                            <div>
                                <h3>Recent activity</h3>
                                <p>Actions related to this account.</p>
                            </div>
                        </div>
                        <div class="card-body compact">
                            <c:choose>
                                <c:when test="${empty activities}">
                                    <div class="empty-state" style="padding:28px 20px;">
                                        <h4>No activity recorded</h4>
                                        <p>Updates to this user will appear here.</p>
                                    </div>
                                </c:when>
                                <c:otherwise>
                                    <ul class="activity-list">
                                        <c:forEach var="a" items="${activities}">
                                            <li class="activity-item">
                                                <div class="activity-dot"></div>
                                                <div>
                                                    <p class="activity-title"><c:out value="${a.description}"/></p>
                                                    <div class="activity-meta"><c:out value="${empty a.actorName ? 'System' : a.actorName}"/> &middot; <c:out value="${a.createdAt}"/></div>
                                                </div>
                                            </li>
                                        </c:forEach>
                                    </ul>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin/users">Back to user list</a>
                </div>
            </div>
        </main>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/confirm-modal.jspf" %>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
