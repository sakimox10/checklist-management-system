<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Admin Dashboard | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Admin</span><span>/</span><span>Dashboard</span></div>
                <h1>Dashboard</h1>
                <p>Overview of users, access, and recent account activity.</p>
            </div>
            <div class="topbar-right">
                <div class="topbar-date">
                    <strong>Welcome, <c:out value="${sessionScope.authUser.fullName}"/></strong>
                    <span>Administrator workspace</span>
                </div>
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/admin/users/new">Add user</a>
            </div>
        </header>

        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="stats-grid">
                <div class="stat-card">
                    <div class="stat-top">
                        <div>
                            <div class="stat-label">Total Users</div>
                        </div>
                        <div class="stat-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        </div>
                    </div>
                    <div class="stat-value">${totalUsers}</div>
                    <div class="stat-note">All registered accounts</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top">
                        <div class="stat-label">Active Users</div>
                        <div class="stat-icon green"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>
                    </div>
                    <div class="stat-value">${activeUsers}</div>
                    <div class="stat-note">Can sign in</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top">
                        <div class="stat-label">Inactive Users</div>
                        <div class="stat-icon slate"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><line x1="8" y1="12" x2="16" y2="12"/></svg></div>
                    </div>
                    <div class="stat-value">${inactiveUsers}</div>
                    <div class="stat-note">Access disabled</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top">
                        <div class="stat-label">Total Managers</div>
                        <div class="stat-icon blue"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 12h-6"/></svg></div>
                    </div>
                    <div class="stat-value">${totalManagers}</div>
                    <div class="stat-note">Project owners</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top">
                        <div class="stat-label">Total Employees</div>
                        <div class="stat-icon amber"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></div>
                    </div>
                    <div class="stat-value">${totalEmployees}</div>
                    <div class="stat-note">Standard users</div>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Recently Added Users</h3>
                            <p>Newest accounts created in the system.</p>
                        </div>
                        <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/admin/users">View all</a>
                    </div>
                    <div class="card-body compact">
                        <c:choose>
                            <c:when test="${empty recentUsers}">
                                <div class="empty-state">
                                    <div class="empty-icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg></div>
                                    <h4>No users yet</h4>
                                    <p>New users will appear here after they are added.</p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="table-wrap">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Name</th>
                                            <th>Role</th>
                                            <th>Status</th>
                                            <th>Created</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        <c:forEach var="u" items="${recentUsers}">
                                            <tr>
                                                <td>
                                                    <a class="table-link" href="${pageContext.request.contextPath}/admin/users/${u.id}"><c:out value="${u.fullName}"/></a>
                                                    <div class="small muted"><c:out value="${u.email}"/></div>
                                                </td>
                                                <td><span class="badge badge-${fn:toLowerCase(u.role.name())}"><c:out value="${u.role.label()}"/></span></td>
                                                <td>
                                                    <span class="badge ${u.active ? 'badge-active' : 'badge-inactive'}">${u.active ? 'Active' : 'Inactive'}</span>
                                                </td>
                                                <td><c:out value="${cms:when(u.createdAt)}"/></td>
                                            </tr>
                                        </c:forEach>
                                        </tbody>
                                    </table>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>

                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>User Role Distribution</h3>
                            <p>Account mix across roles.</p>
                        </div>
                    </div>
                    <div class="card-body">
                        <c:set var="totalSafe" value="${totalUsers == 0 ? 1 : totalUsers}" />
                        <div class="dist-list">
                            <div class="dist-row">
                                <div class="dist-label">Admins</div>
                                <div class="dist-track"><div class="dist-fill navy" style="width:${(totalAdmins * 100) / totalSafe}%"></div></div>
                                <div class="dist-value">${totalAdmins}</div>
                            </div>
                            <div class="dist-row">
                                <div class="dist-label">Managers</div>
                                <div class="dist-track"><div class="dist-fill" style="width:${(totalManagers * 100) / totalSafe}%"></div></div>
                                <div class="dist-value">${totalManagers}</div>
                            </div>
                            <div class="dist-row">
                                <div class="dist-label">Employees</div>
                                <div class="dist-track"><div class="dist-fill green" style="width:${(totalEmployees * 100) / totalSafe}%"></div></div>
                                <div class="dist-value">${totalEmployees}</div>
                            </div>
                            <div class="dist-row">
                                <div class="dist-label">Clients</div>
                                <div class="dist-track"><div class="dist-fill" style="width:${(totalClients * 100) / totalSafe}%"></div></div>
                                <div class="dist-value">${totalClients}</div>
                            </div>
                        </div>

                        <div style="margin-top:28px; padding-top:20px; border-top:1px solid var(--line-light);">
                            <h3 style="margin:0 0 14px; font-size:14px; color:var(--navy);">Account Status Overview</h3>
                            <div class="dist-list">
                                <div class="dist-row">
                                    <div class="dist-label">Active</div>
                                    <div class="dist-track"><div class="dist-fill green" style="width:${(activeUsers * 100) / totalSafe}%"></div></div>
                                    <div class="dist-value">${activeUsers}</div>
                                </div>
                                <div class="dist-row">
                                    <div class="dist-label">Inactive</div>
                                    <div class="dist-track"><div class="dist-fill slate" style="width:${(inactiveUsers * 100) / totalSafe}%"></div></div>
                                    <div class="dist-value">${inactiveUsers}</div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>Recent User Activity</h3>
                        <p>Latest account and access-related actions.</p>
                    </div>
                </div>
                <div class="card-body compact">
                    <c:choose>
                        <c:when test="${empty recentActivity}">
                            <div class="empty-state">
                                <div class="empty-icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg></div>
                                <h4>No activity yet</h4>
                                <p>User management activity will be shown here.</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <ul class="activity-list">
                                <c:forEach var="a" items="${recentActivity}">
                                    <li class="activity-item">
                                        <div class="activity-dot"></div>
                                        <div>
                                            <p class="activity-title"><c:out value="${cms:phrases(a.description)}"/></p>
                                            <div class="activity-meta">
                                                <c:out value="${empty a.actorName ? 'System' : a.actorName}"/> &middot; <c:out value="${cms:when(a.createdAt)}"/>
                                            </div>
                                        </div>
                                    </li>
                                </c:forEach>
                            </ul>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
