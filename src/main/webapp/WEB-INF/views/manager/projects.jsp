<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Project Management | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/manager/dashboard">Manager</a><span>/</span><span>Project Management</span></div>
                <h1>Project Management</h1>
                <p>Create, track, and manage your compliance projects.</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/manager/projects/new">Create new project</a>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>${archivedFilter == 'archived' ? 'Archived Projects' : (archivedFilter == 'all' ? 'All Projects' : (myOnly ? 'My Projects' : 'Projects'))}</h3>
                        <p>${archivedFilter == 'archived' ? 'Archived projects keep all their data and can be restored.' : 'Use the filter to show active, archived or all projects.'}</p>
                    </div>
                    <div class="muted small">${fn:length(projects)} project(s)</div>
                </div>
                <div class="lt-bar">
                    <ui:listtools action="${pageContext.request.contextPath}/manager/projects" q="${q}" sort="${sort}" placeholder="Search name, code or client" nameLabel="Name">
                        <jsp:attribute name="hidden">
                            <c:if test="${myOnly}"><input type="hidden" name="scope" value="my"></c:if>
                            <c:if test="${not empty deadlineFrom}"><input type="hidden" name="deadlineFrom" value="<c:out value='${deadlineFrom}'/>"></c:if>
                            <c:if test="${not empty deadlineTo}"><input type="hidden" name="deadlineTo" value="<c:out value='${deadlineTo}'/>"></c:if>
                        </jsp:attribute>
                        <jsp:attribute name="filters">
                            <ui:filter name="archived" label="Show" value="${archivedFilter}" defaultValue="active" noAll="true">
                                <option value="active">Active</option><option value="archived">Archived</option><option value="all">All</option>
                            </ui:filter>
                            <ui:filter name="status" label="Status" value="${statusFilter}">
                                <c:forEach var="st" items="${statuses}"><option value="${st.name()}">${st.label}</option></c:forEach>
                            </ui:filter>
                            <ui:filter name="priority" label="Priority" value="${priorityFilter}">
                                <c:forEach var="pr" items="${priorities}"><option value="${pr.name()}">${pr.label}</option></c:forEach>
                            </ui:filter>
                            <ui:filter name="client" label="Client" value="${clientFilter}">
                                <c:forEach var="cn" items="${clientNames}"><option value="<c:out value='${cn}'/>"><c:out value="${cn}"/></option></c:forEach>
                            </ui:filter>
                        </jsp:attribute>
                    </ui:listtools>
                </div>
                <div class="card-body compact">
                    <c:choose>
                        <c:when test="${empty projects}">
                            <div class="empty-state">
                                <div class="empty-icon"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg></div>
                                <h4>${archivedFilter == 'archived' ? 'No archived projects' : 'No projects found'}</h4>
                                <p>${archivedFilter == 'archived' ? 'Archived projects will appear here with restore action.' : 'Adjust filters or create a new project.'}</p>
                                <div style="margin-top:16px;"><a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/manager/projects/new">Create project</a></div>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                    <c:choose>
                                        <c:when test="${archivedFilter == 'archived'}">
                                            <tr>
                                                <th>Project ID</th>
                                                <th>Project Name</th>
                                                <th>Client / Company</th>
                                                <th>Assigned Manager</th>
                                                <th>Previous Status</th>
                                                <th>Archived Date/Time</th>
                                                <th>Archived By</th>
                                                <th>Reason</th>
                                                <th>Actions</th>
                                            </tr>
                                        </c:when>
                                        <c:otherwise>
                                            <tr>
                                                <th>Code</th>
                                                <th>Project Name</th>
                                                <th>Client</th>
                                                <th>Manager</th>
                                                <th>Department</th>
                                                <th>Priority</th>
                                                <th>Status</th>
                                                <th>Deadline</th>
                                                <th>Updated</th>
                                                <th>Actions</th>
                                            </tr>
                                        </c:otherwise>
                                    </c:choose>
                                    </thead>
                                    <tbody>
                                    <c:forEach var="p" items="${projects}">
                                        <c:choose>
                                            <c:when test="${archivedFilter == 'archived'}">
                                                <tr>
                                                    <td><span class="muted"><c:out value="${p.projectCode}"/></span></td>
                                                    <td>
                                                        <a class="table-link" href="${pageContext.request.contextPath}/manager/projects/${p.id}"><c:out value="${p.projectName}"/></a>
                                                        <span class="badge badge-archived" style="margin-left:6px;">Archived</span>
                                                    </td>
                                                    <td><c:out value="${p.clientName}"/></td>
                                                    <td><c:out value="${p.managerName}"/></td>
                                                    <td>
                                                        <c:choose>
                                                            <c:when test="${not empty p.previousStatus}"><span class="badge badge-${fn:toLowerCase(p.previousStatus.name())}"><c:out value="${p.previousStatus.label}"/></span></c:when>
                                                            <c:otherwise><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span> <span class="muted small">(current)</span></c:otherwise>
                                                        </c:choose>
                                                    </td>
                                                    <td><c:out value="${cms:when(p.archivedAt)}"/></td>
                                                    <td><c:out value="${empty p.archivedByName ? '-' : p.archivedByName}"/></td>
                                                    <td class="archive-reason-cell"><c:out value="${empty p.archiveReason ? '-' : p.archiveReasonText}"/></td>
                                                    <td>
                                                        <div class="action-menu" data-action-menu>
                                                            <button type="button" class="kebab-btn" aria-haspopup="true" aria-expanded="false" aria-label="Actions for <c:out value='${p.projectName}'/>" data-action-menu-toggle>
                                                                <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/></svg>
                                                            </button>
                                                            <div class="action-menu-list" role="menu">
                                                            <a role="menuitem" href="${pageContext.request.contextPath}/manager/projects/${p.id}">View</a>
                                                            
                                                        </div>
                                                        </div>
                                                    </td>
                                                </tr>
                                            </c:when>
                                            <c:otherwise>
                                                <tr>
                                                    <td><span class="muted"><c:out value="${p.projectCode}"/></span></td>
                                                    <td>
                                                        <a class="table-link" href="${pageContext.request.contextPath}/manager/projects/${p.id}"><c:out value="${p.projectName}"/></a>
                                                        <c:if test="${p.archived}"><span class="badge badge-archived" style="margin-left:6px;">Archived</span></c:if>
                                                    </td>
                                                    <td><c:out value="${p.clientName}"/></td>
                                                    <td><c:out value="${p.managerName}"/></td>
                                                    <td><c:out value="${p.department}"/></td>
                                                    <td><span class="badge badge-${fn:toLowerCase(p.priority.name())}"><c:out value="${p.priority.label}"/></span></td>
                                                    <td><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span></td>
                                                    <td><c:out value="${cms:when(p.deadline)}"/></td>
                                                    <td><c:out value="${cms:when(p.updatedAt)}"/></td>
                                                    <td>
                                                        <div class="action-menu" data-action-menu>
                                                            <button type="button" class="kebab-btn" aria-haspopup="true" aria-expanded="false" aria-label="Actions for <c:out value='${p.projectName}'/>" data-action-menu-toggle>
                                                                <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/></svg>
                                                            </button>
                                                            <div class="action-menu-list" role="menu">
                                                            <a role="menuitem" href="${pageContext.request.contextPath}/manager/projects/${p.id}">View</a>
                                                            
                                                        </div>
                                                        </div>
                                                    </td>
                                                </tr>
                                            </c:otherwise>
                                        </c:choose>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="table-meta"><span>Showing ${fn:length(projects)} project(s)</span><span class="muted">${archivedFilter == 'archived' ? 'Archived Projects section (separate view). Restore preserves project status and all related records.' : 'Use the filter (Show: Archived) or Archived Projects in the menu to see archived projects.'}</span></div>
            </div>
        </main></main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
