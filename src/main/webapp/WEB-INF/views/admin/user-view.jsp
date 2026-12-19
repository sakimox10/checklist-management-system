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
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin/users/${userRecord.id}/edit">Edit</a>
                <c:choose>
                    <c:when test="${userRecord.active}">
                        <button type="button" class="btn btn-danger"
                                data-deactivate="${pageContext.request.contextPath}/admin/users/${userRecord.id}/status"
                                data-user-name="<c:out value='${userRecord.fullName}'/>"
                                data-return-to="/admin/users/${userRecord.id}">Deactivate</button>
                    </c:when>
                    <c:otherwise>
                        <button type="button" class="btn btn-primary"
                                data-confirm="Activate this user? They will be able to sign in again."
                                data-confirm-title="Activate user" data-confirm-label="Activate" data-confirm-danger="false"
                                data-action="${pageContext.request.contextPath}/admin/users/${userRecord.id}/status"
                                data-active="true" data-return-to="/admin/users/${userRecord.id}">Activate</button>
                    </c:otherwise>
                </c:choose>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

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
                            <div class="detail-item"><div class="detail-label">Account created</div><div class="detail-value"><c:out value="${cms:when(userRecord.createdAt)}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Last updated</div><div class="detail-value"><c:out value="${cms:when(userRecord.updatedAt)}"/></div></div>
                        </div>
                    </div>
                </div>

                <div>
                    <div class="detail-card" style="margin-bottom:16px;">
                        <div class="card-header">
                            <div>
                                <h3>Status history</h3>
                                <p>Every deactivation and activation, with the reason and who did it.</p>
                            </div>
                        </div>
                        <div class="card-body">
                            <c:choose>
                                <c:when test="${empty statusHistory}">
                                    <p class="small muted" style="margin:0;">No status changes recorded for this account.</p>
                                </c:when>
                                <c:otherwise>
                                    <ul class="history-list">
                                        <c:forEach var="h" items="${statusHistory}">
                                            <li>
                                                <span class="badge ${h.action == 'DEACTIVATED' ? 'badge-inactive' : 'badge-active'}">${h.action == 'DEACTIVATED' ? 'Deactivated' : 'Activated'}</span>
                                                <span class="small muted">&nbsp;by <c:out value="${h.performedByName}"/> &middot; <c:out value="${h.performedAtText}"/></span>
                                                <c:if test="${not empty h.reason}"><div class="history-reason"><c:out value="${h.reason}"/></div></c:if>
                                            </li>
                                        </c:forEach>
                                    </ul>
                                </c:otherwise>
                            </c:choose>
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
                                                    <p class="activity-title"><c:out value="${cms:phrases(a.description)}"/></p>
                                                    <div class="activity-meta"><c:out value="${empty a.actorName ? 'System' : a.actorName}"/> &middot; <c:out value="${cms:when(a.createdAt)}"/></div>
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
<%@ include file="/WEB-INF/views/common/deactivate-modal.jspf" %>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
