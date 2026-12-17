<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>My Projects | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Client</span><span>/</span><span>My Projects</span></div>
                <h1>My Projects</h1>
                <p>Projects associated with your company. You can view status and details only.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>Project list</h3>
                        <p>${totalCount} project(s) visible to your account.</p>
                    </div>
                </div>
                <div class="filters">
                    <form method="get" action="${pageContext.request.contextPath}/client/projects" class="filters-row">
                        <div class="form-group">
                            <label class="form-label" for="q">Search</label>
                            <input class="form-control" type="text" id="q" name="q" value="<c:out value='${q}'/>" placeholder="Project name or code">
                        </div>
                        <div class="form-group">
                            <label class="form-label" for="status">Status</label>
                            <select class="form-select" id="status" name="status">
                                <option value="">All statuses</option>
                                <option value="NOT_STARTED" ${statusFilter == 'NOT_STARTED' ? 'selected' : ''}>Not Started</option>
                                <option value="IN_PROGRESS" ${statusFilter == 'IN_PROGRESS' ? 'selected' : ''}>In Progress</option>
                                <option value="ON_HOLD" ${statusFilter == 'ON_HOLD' ? 'selected' : ''}>On Hold</option>
                                <option value="COMPLETED" ${statusFilter == 'COMPLETED' ? 'selected' : ''}>Completed</option>
                                <option value="CANCELLED" ${statusFilter == 'CANCELLED' ? 'selected' : ''}>Cancelled</option>
                            </select>
                        </div>
                        <div class="form-group">
                            <label class="form-label" for="sort">Sort</label>
                            <select class="form-select" id="sort" name="sort">
                                <option value="newest" ${sort == 'newest' ? 'selected' : ''}>Newest</option>
                                <option value="oldest" ${sort == 'oldest' ? 'selected' : ''}>Oldest</option>
                                <option value="deadline" ${sort == 'deadline' ? 'selected' : ''}>Deadline</option>
                            </select>
                        </div>
                        <div class="filter-actions">
                            <button class="btn btn-primary btn-sm" type="submit">Apply</button>
                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/client/projects">Reset</a>
                        </div>
                    </form>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead><tr><th>Project</th><th>Category</th><th>Status</th><th>Priority</th><th>Deadline</th><th>Action</th></tr></thead>
                        <tbody>
                        <c:choose>
                            <c:when test="${empty projects}">
                                <tr><td colspan="6"><div class="empty-state"><h4>No projects found</h4><p>No projects match your filters, or none are associated with your account yet.</p></div></td></tr>
                            </c:when>
                            <c:otherwise>
                                <c:forEach var="p" items="${projects}">
                                    <tr>
                                        <td><div class="cell-primary"><c:out value="${p.projectName}"/></div><div class="cell-secondary"><c:out value="${p.projectCode}"/></div></td>
                                        <td><c:out value="${p.projectCategory}"/></td>
                                        <td><span class="badge badge-${fn:toLowerCase(p.status.name())}"><c:out value="${p.status.label}"/></span></td>
                                        <td><span class="badge badge-${fn:toLowerCase(p.priority.name())}"><c:out value="${p.priority.label}"/></span></td>
                                        <td><c:out value="${p.deadline}"/></td>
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
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
