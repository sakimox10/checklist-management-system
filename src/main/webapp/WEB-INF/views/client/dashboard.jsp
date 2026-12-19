<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Client Dashboard | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Client</span><span>/</span><span>Dashboard</span></div>
                <h1>Welcome, <c:out value="${sessionScope.authUser.fullName}"/></h1>
                <p>Track the progress of your company's projects and recent updates.</p>
            </div>
            <div class="topbar-right">
                <div class="topbar-pill"><span class="dot"></span><c:out value="${empty companyName ? 'Client account' : companyName}"/></div>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="stats-grid">
                <div class="stat-card accent-blue">
                    <div class="stat-top"><div class="stat-icon blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2"/><rect x="9" y="3" width="6" height="4" rx="1"/></svg></div><span class="stat-label">Total projects</span></div>
                    <div class="stat-value">${totalProjects}</div>
                    <div class="stat-note">Associated with your company</div>
                </div>
                <div class="stat-card accent-amber">
                    <div class="stat-top"><div class="stat-icon amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg></div><span class="stat-label">Active</span></div>
                    <div class="stat-value">${activeProjects}</div>
                    <div class="stat-note">Currently in progress</div>
                </div>
                <div class="stat-card accent-green">
                    <div class="stat-top"><div class="stat-icon green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="m9 12 2 2 4-4"/><circle cx="12" cy="12" r="9"/></svg></div><span class="stat-label">Completed</span></div>
                    <div class="stat-value">${completedProjects}</div>
                    <div class="stat-note">Successfully delivered</div>
                </div>
                <div class="stat-card accent-slate">
                    <div class="stat-top"><div class="stat-icon slate"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M10 9v6"/><path d="M14 9v6"/><circle cx="12" cy="12" r="9"/></svg></div><span class="stat-label">On hold</span></div>
                    <div class="stat-value">${onHoldProjects}</div>
                    <div class="stat-note">Awaiting action</div>
                </div>
            </div>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>Recent project updates</h3>
                        <p>Latest projects associated with <c:out value="${empty companyName ? 'your account' : companyName}"/>.</p>
                    </div>
                    <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/client/projects">View all projects</a>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead>
                        <tr><th>Project</th><th>Status</th><th>Checklist progress</th><th>Priority</th><th>Deadline</th><th>Last updated</th><th>Action</th></tr>
                        </thead>
                        <tbody>
                        <c:choose>
                            <c:when test="${empty recentProjects}">
                                <tr><td colspan="7"><div class="empty-state"><div class="empty-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2"/><rect x="9" y="3" width="6" height="4" rx="1"/></svg></div><h4>No projects yet</h4><p>Projects associated with your company will appear here.</p></div></td></tr>
                            </c:when>
                            <c:otherwise>
                                <c:forEach var="p" items="${recentProjects}">
                                    <tr>
                                        <td>
                                            <div class="cell-primary"><c:out value="${p.projectName}"/></div>
                                            <div class="cell-secondary"><c:out value="${p.projectCode}"/></div>
                                        </td>
                                        <td><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span></td>
                                        <td class="nowrap"><c:choose><c:when test="${progressMap[p.id] == null}"><span class="muted small">No checklist yet</span></c:when>
                                            <c:otherwise><div class="progress-bar" style="width:110px;display:inline-block;vertical-align:middle;"><span style="width:${progressMap[p.id]}%"></span></div> ${progressMap[p.id]}%</c:otherwise></c:choose></td>
                                        <td><span class="badge badge-${fn:toLowerCase(p.priority.name())}"><c:out value="${p.priority.label}"/></span></td>
                                        <td><c:out value="${cms:when(p.deadline)}"/></td>
                                        <td><c:out value="${cms:when(p.updatedAt)}"/></td>
                                        <td><a class="btn btn-ghost btn-sm" href="${pageContext.request.contextPath}/client/projects/${p.id}">View</a></td>
                                    </tr>
                                </c:forEach>
                            </c:otherwise>
                        </c:choose>
                        </tbody>
                    </table>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
