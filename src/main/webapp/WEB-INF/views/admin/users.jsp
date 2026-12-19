<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>User Management | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/admin/dashboard">Admin</a><span>/</span><span>User Management</span></div>
                <h1>User Management</h1>
                <p>Manage user accounts, roles, and access status.</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/admin/users/new">Add user</a>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>All Users</h3>
                        <p>Search and manage application users.</p>
                    </div>
                    <div class="muted small">${totalCount} user(s)</div>
                </div>
                <div class="lt-bar">
                    <ui:listtools action="${pageContext.request.contextPath}/admin/users" q="${q}" sort="${sort}" placeholder="Search name, email, department">
                        <jsp:attribute name="filters">
                            <ui:filter name="role" label="Role" value="${roleFilter}">
                                <option value="ADMIN">Admin</option><option value="MANAGER">Manager</option><option value="EMPLOYEE">Employee</option><option value="CLIENT">Client</option>
                            </ui:filter>
                            <ui:filter name="status" label="Status" value="${statusFilter}">
                                <option value="active">Active</option><option value="inactive">Inactive</option>
                            </ui:filter>
                        </jsp:attribute>
                    </ui:listtools>
                </div>
                <div class="card-body compact">
                    <c:choose>
                        <c:when test="${empty users}">
                            <div class="empty-state">
                                <div class="empty-icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg></div>
                                <h4>No users found</h4>
                                <p>Try adjusting your filters, or add a new user.</p>
                                <div style="margin-top:16px;"><a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/admin/users/new">Add user</a></div>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                    <tr>
                                        <th>User ID</th>
                                        <th>Full Name</th>
                                        <th>Email</th>
                                        <th>Department</th>
                                        <th>Designation</th>
                                        <th>Role</th>
                                        <th>Status</th>
                                        <th>Created</th>
                                        <th>Actions</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    <c:forEach var="u" items="${users}">
                                        <tr>
                                            <td>#<c:out value="${u.id}"/></td>
                                            <td>
                                                <a class="table-link" href="${pageContext.request.contextPath}/admin/users/${u.id}"><c:out value="${u.fullName}"/></a>
                                                <c:if test="${not empty u.employeeId}"><div class="small muted"><c:out value="${u.employeeId}"/></div></c:if>
                                            </td>
                                            <td><c:out value="${u.email}"/></td>
                                            <td><c:out value="${u.department}"/></td>
                                            <td><c:out value="${u.designation}"/></td>
                                            <td><span class="badge badge-${fn:toLowerCase(u.role.name())}"><c:out value="${u.role.label()}"/></span></td>
                                            <td><span class="badge ${u.active ? 'badge-active' : 'badge-inactive'}">${u.active ? 'Active' : 'Inactive'}</span></td>
                                            <td><c:out value="${u.createdAt}"/></td>
                                            <td>
                                                <c:set var="rt" value="/admin/users?q=${fn:escapeXml(q)}&role=${fn:escapeXml(roleFilter)}&status=${fn:escapeXml(statusFilter)}&sort=${fn:escapeXml(sort)}"/>
                                                <div class="action-menu" data-action-menu>
                                                    <button type="button" class="kebab-btn" aria-haspopup="true" aria-expanded="false" aria-label="Actions for <c:out value='${u.fullName}'/>" data-action-menu-toggle>
                                                        <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/></svg>
                                                    </button>
                                                    <div class="action-menu-list" role="menu">
                                                        <a role="menuitem" href="${pageContext.request.contextPath}/admin/users/${u.id}">View</a>
                                                        <a role="menuitem" href="${pageContext.request.contextPath}/admin/users/${u.id}/edit">Edit</a>
                                                        <c:choose>
                                                            <c:when test="${u.active}">
                                                                <button type="button" role="menuitem" class="danger"
                                                                        data-deactivate="${pageContext.request.contextPath}/admin/users/${u.id}/status"
                                                                        data-user-name="<c:out value='${u.fullName}'/>"
                                                                        data-return-to="${rt}">Deactivate</button>
                                                            </c:when>
                                                            <c:otherwise>
                                                                <button type="button" role="menuitem"
                                                                        data-confirm="Activate this user? They will be able to sign in again."
                                                                        data-confirm-title="Activate user"
                                                                        data-confirm-label="Activate"
                                                                        data-confirm-danger="false"
                                                                        data-action="${pageContext.request.contextPath}/admin/users/${u.id}/status"
                                                                        data-active="true"
                                                                        data-return-to="${rt}">Activate</button>
                                                            </c:otherwise>
                                                        </c:choose>
                                                    </div>
                                                </div>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="table-meta">
                    <span>Showing ${totalCount} user(s)</span>
                    <span class="muted">Manage access and roles from this list.</span>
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
