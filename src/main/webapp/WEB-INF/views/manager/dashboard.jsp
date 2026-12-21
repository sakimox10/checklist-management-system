<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Manager Dashboard | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Manager</span><span>/</span><span>Dashboard</span></div>
                <h1>Dashboard</h1>
                <p>Track your projects, status, and upcoming deadlines.</p>
            </div>
            <div class="topbar-right">
                <div class="topbar-date">
                    <strong>Welcome, <c:out value="${sessionScope.authUser.fullName}"/></strong>
                    <span>${pageContext.request.getAttribute("jakarta.servlet.forward.request_uri") != null ? '' : ''}<%= java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")) %></span>
                </div>
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/manager/projects/new">Create new project</a>
            </div>
        </header>

        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card calls-count" id="callsWaiting">
                <span><strong>${callsWaiting}</strong> call${callsWaiting == 1 ? '' : 's'} waiting for review</span>
                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/calls">Open client calls</a>
            </div>

            <div class="stats-grid">
                <div class="stat-card">
                    <div class="stat-top"><div class="stat-label">Total Projects</div><div class="stat-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 7h18"/><path d="M3 12h18"/><path d="M3 17h18"/></svg></div></div>
                    <div class="stat-value">${totalProjects}</div>
                    <div class="stat-note">All owned projects</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top"><div class="stat-label">Active Projects</div><div class="stat-icon blue"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg></div></div>
                    <div class="stat-value">${activeProjects}</div>
                    <div class="stat-note">In progress</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top"><div class="stat-label">Completed Projects</div><div class="stat-icon green"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div></div>
                    <div class="stat-value">${completedProjects}</div>
                    <div class="stat-note">Successfully completed</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top"><div class="stat-label">On Hold</div><div class="stat-icon amber"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><line x1="9" y1="9" x2="9" y2="15"/><line x1="15" y1="9" x2="15" y2="15"/></svg></div></div>
                    <div class="stat-value">${onHoldProjects}</div>
                    <div class="stat-note">Temporarily paused</div>
                </div>
                <div class="stat-card">
                    <div class="stat-top"><div class="stat-label">Not Started</div><div class="stat-icon slate"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5"/></svg></div></div>
                    <div class="stat-value">${notStartedProjects}</div>
                    <div class="stat-note">Awaiting start</div>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Recent Projects</h3>
                            <p>Projects you own, most recently created.</p>
                        </div>
                        <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/manager/projects">View all</a>
                    </div>
                    <div class="card-body compact">
                        <c:choose>
                            <c:when test="${empty recentProjects}">
                                <div class="empty-state">
                                    <div class="empty-icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M12 18v-6"/><path d="M9 15h6"/></svg></div>
                                    <h4>No projects yet</h4>
                                    <p>Create your first project to start tracking compliance work.</p>
                                    <div style="margin-top:16px;"><a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/manager/projects/new">Create new project</a></div>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="table-wrap">
                                    <table>
                                        <thead><tr><th>Project</th><th>Client</th><th>Status</th><th>Deadline</th></tr></thead>
                                        <tbody>
                                        <c:forEach var="p" items="${recentProjects}">
                                            <tr>
                                                <td>
                                                    <a class="table-link" href="${pageContext.request.contextPath}/manager/projects/${p.id}"><c:out value="${p.projectName}"/></a>
                                                    <div class="small muted"><c:out value="${p.projectCode}"/></div>
                                                </td>
                                                <td><c:out value="${p.clientName}"/></td>
                                                <td><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span></td>
                                                <td><c:out value="${cms:when(p.deadline)}"/></td>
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
                            <h3>Project Status Overview</h3>
                            <p>Current distribution of your projects.</p>
                        </div>
                    </div>
                    <div class="card-body">
                        <c:set var="totalSafe" value="${totalProjects == 0 ? 1 : totalProjects}" />
                        <div class="dist-list">
                            <div class="dist-row"><div class="dist-label">Not Started</div><div class="dist-track"><div class="dist-fill slate" style="width:${(notStartedProjects * 100) / totalSafe}%"></div></div><div class="dist-value">${notStartedProjects}</div></div>
                            <div class="dist-row"><div class="dist-label">In Progress</div><div class="dist-track"><div class="dist-fill" style="width:${(activeProjects * 100) / totalSafe}%"></div></div><div class="dist-value">${activeProjects}</div></div>
                            <div class="dist-row"><div class="dist-label">On Hold</div><div class="dist-track"><div class="dist-fill amber" style="width:${(onHoldProjects * 100) / totalSafe}%"></div></div><div class="dist-value">${onHoldProjects}</div></div>
                            <div class="dist-row"><div class="dist-label">Completed</div><div class="dist-track"><div class="dist-fill green" style="width:${(completedProjects * 100) / totalSafe}%"></div></div><div class="dist-value">${completedProjects}</div></div>
                            <div class="dist-row"><div class="dist-label">Cancelled</div><div class="dist-track"><div class="dist-fill slate" style="width:${(cancelledProjects * 100) / totalSafe}%"></div></div><div class="dist-value">${cancelledProjects}</div></div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="grid-2 equal">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Upcoming Deadlines</h3>
                            <p>Active projects ordered by nearest deadline.</p>
                        </div>
                    </div>
                    <div class="card-body compact">
                        <c:choose>
                            <c:when test="${empty upcomingDeadlines}">
                                <div class="empty-state" style="padding:32px 20px;">
                                    <h4>No upcoming deadlines</h4>
                                    <p>Deadlines for active projects will appear here.</p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="table-wrap">
                                    <table>
                                        <thead><tr><th>Project</th><th>Status</th><th>Deadline</th></tr></thead>
                                        <tbody>
                                        <c:forEach var="p" items="${upcomingDeadlines}">
                                            <tr>
                                                <td><a class="table-link" href="${pageContext.request.contextPath}/manager/projects/${p.id}"><c:out value="${p.projectName}"/></a></td>
                                                <td><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span></td>
                                                <td><c:out value="${cms:when(p.deadline)}"/></td>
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
                            <h3>Recent Project Activity</h3>
                            <p>Latest updates across your projects.</p>
                        </div>
                    </div>
                    <div class="card-body compact">
                        <c:choose>
                            <c:when test="${empty recentActivity}">
                                <div class="empty-state" style="padding:32px 20px;">
                                    <h4>No activity yet</h4>
                                    <p>Project actions will appear here as you work.</p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <ul class="activity-list">
                                    <c:forEach var="a" items="${recentActivity}">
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
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
