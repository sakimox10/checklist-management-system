<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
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
                        <h3>${myOnly ? 'My Projects' : 'All Projects'}</h3>
                        <p>Manage active projects. Archived projects are kept in a separate Archived Projects section.</p>
                    </div>
                    <div class="muted small">${fn:length(projects)} project(s)</div>
                </div>
                <div class="card-body" style="padding-bottom:0;">
                    <div class="row-actions" style="gap:8px; flex-wrap:wrap; margin-bottom:4px;">
                        <a class="btn ${archivedFilter == 'active' ? 'btn-primary' : 'btn-secondary'} btn-sm" href="${pageContext.request.contextPath}/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=active">Active Projects</a>
                        <a class="btn ${archivedFilter == 'archived' ? 'btn-primary' : 'btn-secondary'} btn-sm" href="${pageContext.request.contextPath}/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=archived">Archived Projects</a>
                        <a class="btn ${archivedFilter == 'all' ? 'btn-primary' : 'btn-secondary'} btn-sm" href="${pageContext.request.contextPath}/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=all">All Projects</a>
                    </div>
                </div>
                <div class="filter-bar">
                    <form method="get" action="${pageContext.request.contextPath}/manager/projects">
                        <input type="hidden" name="scope" value="${myOnly ? 'my' : 'all'}">
                        <input type="hidden" name="archived" value="${empty archivedFilter ? 'active' : archivedFilter}">
                        <div class="filter-grid">
                            <div class="filter-group">
                                <label for="q">Search</label>
                                <input class="form-control" type="text" id="q" name="q" value="<c:out value='${q}'/>" placeholder="Name, code, client">
                            </div>
                            <div class="filter-group">
                                <label for="status">Status</label>
                                <select class="form-select" id="status" name="status">
                                    <option value="">All statuses</option>
                                    <c:forEach var="s" items="${statuses}">
                                        <option value="${s.name()}" ${statusFilter == s.name() ? 'selected' : ''}>${s.label}</option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="priority">Priority</label>
                                <select class="form-select" id="priority" name="priority">
                                    <option value="">All priorities</option>
                                    <c:forEach var="p" items="${priorities}">
                                        <option value="${p.name()}" ${priorityFilter == p.name() ? 'selected' : ''}>${p.label}</option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="deadlineFrom">Deadline from</label>
                                <input class="form-control" type="date" id="deadlineFrom" name="deadlineFrom" value="<c:out value='${deadlineFrom}'/>">
                            </div>
                            <div class="filter-group">
                                <label for="deadlineTo">Deadline to</label>
                                <input class="form-control" type="date" id="deadlineTo" name="deadlineTo" value="<c:out value='${deadlineTo}'/>">
                            </div>
                            <div class="filter-group">
                                <label for="sort">Sort</label>
                                <select class="form-select" id="sort" name="sort">
                                    <option value="newest" ${sort == 'newest' ? 'selected' : ''}>Newest</option>
                                    <option value="oldest" ${sort == 'oldest' ? 'selected' : ''}>Oldest</option>
                                    <option value="deadline" ${sort == 'deadline' ? 'selected' : ''}>Deadline</option>
                                </select>
                            </div>
                            <div class="filter-actions">
                                <button type="submit" class="btn btn-primary btn-sm">Apply</button>
                                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=${empty archivedFilter ? 'active' : archivedFilter}">Clear</a>
                            </div>
                        </div>
                    </form>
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
                                                    <td><c:out value="${p.archivedAt}"/></td>
                                                    <td><c:out value="${empty p.archivedByName ? '-' : p.archivedByName}"/></td>
                                                    <td>
                                                        <div class="row-actions">
                                                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/manager/projects/${p.id}">View</a>
                                                            <c:if test="${sessionScope.authUser.role.name() == 'ADMIN' || sessionScope.authUser.id == p.managerId}">
                                                                <form method="post" action="${pageContext.request.contextPath}/manager/projects/${p.id}/restore" style="display:inline;">
                                                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                                                    <input type="hidden" name="returnTo" value="/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=archived">
                                                                    <button type="submit" class="btn btn-primary btn-sm"
                                                                            data-confirm="Restore this archived project to the active project list? Status and all project data remain unchanged."
                                                                            data-confirm-title="Restore project" data-confirm-label="Restore" data-confirm-danger="false">Restore</button>
                                                                </form>
                                                            </c:if>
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
                                                    <td><c:out value="${p.deadline}"/></td>
                                                    <td><c:out value="${p.updatedAt}"/></td>
                                                    <td>
                                                        <div class="row-actions">
                                                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/manager/projects/${p.id}">View</a>
                                                            <c:if test="${sessionScope.authUser.role.name() == 'ADMIN' || sessionScope.authUser.id == p.managerId}">
                                                                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/manager/projects/${p.id}/edit">Edit</a>
                                                                <c:choose>
                                                                    <c:when test="${!p.archived}">
                                                                        <form method="post" action="${pageContext.request.contextPath}/manager/projects/${p.id}/archive" style="display:inline;">
                                                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                                                            <input type="hidden" name="returnTo" value="/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=${empty archivedFilter ? 'active' : archivedFilter}">
                                                                            <button type="submit" class="btn btn-danger btn-sm"
                                                                                    data-confirm="Archive this project? It will move to the Archived Projects section (no data will be deleted)."
                                                                                    data-confirm-title="Archive project" data-confirm-label="Archive" data-confirm-danger="true">Archive</button>
                                                                        </form>
                                                                    </c:when>
                                                                    <c:otherwise>
                                                                        <form method="post" action="${pageContext.request.contextPath}/manager/projects/${p.id}/restore" style="display:inline;">
                                                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                                                            <input type="hidden" name="returnTo" value="/manager/projects?scope=${myOnly ? 'my' : 'all'}&archived=${empty archivedFilter ? 'active' : archivedFilter}">
                                                                            <button type="submit" class="btn btn-secondary btn-sm"
                                                                                    data-confirm="Restore this archived project to the active project list?"
                                                                                    data-confirm-title="Restore project" data-confirm-label="Restore" data-confirm-danger="false">Restore</button>
                                                                        </form>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                            </c:if>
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
                <div class="table-meta"><span>Showing ${fn:length(projects)} project(s)</span><span class="muted">${archivedFilter == 'archived' ? 'Archived Projects section (separate view). Restore preserves project status and all related records.' : 'Use the Archived Projects tab to view/restore archived projects.'}</span></div>
            </div>
        </main></main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
