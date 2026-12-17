<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title><c:out value="${project.projectName}"/> | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb">
                    <a href="${pageContext.request.contextPath}/manager/dashboard">Manager</a><span>/</span>
                    <a href="${pageContext.request.contextPath}/manager/projects">Project Management</a><span>/</span>
                    <span><c:out value="${project.projectCode}"/></span>
                </div>
                <h1><c:out value="${project.projectName}"/></h1>
                <p><c:out value="${project.clientName}"/> &middot; <c:out value="${project.projectCode}"/></p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects/${project.id}/edit">Edit project</a>
                <c:if test="${!project.archived}">
                    <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/archive" style="display:inline;">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <button type="submit" class="btn btn-danger"
                                data-confirm="Archive this project? It will be hidden from the default project list but its records will be preserved."
                                data-confirm-title="Archive project"
                                data-confirm-label="Archive project"
                                data-confirm-danger="true">Archive</button>
                    </form>
                </c:if>
                <c:if test="${project.archived}">
                    <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/restore" style="display:inline;">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <input type="hidden" name="returnTo" value="/manager/projects?archived=archived">
                        <button type="submit" class="btn btn-primary">Restore project</button>
                    </form>
                </c:if>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card" style="margin-bottom:20px;">
                <div class="card-header">
                    <div style="display:flex; gap:10px; align-items:center; flex-wrap:wrap;">
                        <span class="badge badge-${fn:toLowerCase(project.status.name())}"><c:out value="${project.status.label}"/></span>
                        <span class="badge badge-${fn:toLowerCase(project.priority.name())}"><c:out value="${project.priority.label}"/> priority</span>
                        <c:if test="${project.archived}"><span class="badge badge-inactive">Archived</span></c:if>
                    </div>
                    <div>
                        <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/status" class="flex items-center gap-8 wrap">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <input type="hidden" name="returnTo" value="/manager/projects/${project.id}">
                            <label class="small muted" for="statusQuick" style="font-weight:600;">Change status</label>
                            <select class="form-select" id="statusQuick" name="status" style="width:auto; min-height:38px; padding:8px 12px;">
                                <option value="NOT_STARTED" ${project.status.name() == 'NOT_STARTED' ? 'selected' : ''}>Not Started</option>
                                <option value="IN_PROGRESS" ${project.status.name() == 'IN_PROGRESS' ? 'selected' : ''}>In Progress</option>
                                <option value="ON_HOLD" ${project.status.name() == 'ON_HOLD' ? 'selected' : ''}>On Hold</option>
                                <option value="COMPLETED" ${project.status.name() == 'COMPLETED' ? 'selected' : ''}>Completed</option>
                                <option value="CANCELLED" ${project.status.name() == 'CANCELLED' ? 'selected' : ''}>Cancelled</option>
                            </select>
                            <button type="submit" class="btn btn-secondary btn-sm">Update status</button>
                        </form>
                    </div>
                </div>
            </div>

            <div class="detail-card" data-tabs data-initial-tab="overview">
                <div class="tabs">
                    <button type="button" class="tab-btn active" data-tab="overview">Overview</button>
                    <button type="button" class="tab-btn" data-tab="details">Project Details</button>
                    <button type="button" class="tab-btn" data-tab="activity">Activity</button>
                </div>

                <div class="tab-panel active" data-tab-panel="overview">
                    <div class="detail-list">
                        <div class="detail-item full">
                            <div class="detail-label">Project description</div>
                            <div class="detail-value"><c:out value="${project.description}"/></div>
                        </div>
                        <div class="detail-item"><div class="detail-label">Project ID</div><div class="detail-value"><c:out value="${project.projectCode}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Category</div><div class="detail-value"><c:out value="${project.projectCategory}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Client / Company</div><div class="detail-value"><c:out value="${project.clientName}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Responsible manager</div><div class="detail-value"><c:out value="${project.managerName}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Department</div><div class="detail-value"><c:out value="${project.department}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${project.deadline}"/></div></div>
                        <c:if test="${project.archived}"><div class="detail-item"><div class="detail-label">Previous status</div><div class="detail-value"><c:out value="${empty project.previousStatus ? project.status.label : project.previousStatus.label}"/></div></div></c:if>
                        <c:if test="${project.archived}"><div class="detail-item"><div class="detail-label">Archived at</div><div class="detail-value"><c:out value="${project.archivedAt}"/></div></div></c:if>
                        <c:if test="${project.archived}"><div class="detail-item"><div class="detail-label">Archived by</div><div class="detail-value"><c:out value="${empty project.archivedByName ? '-' : project.archivedByName}"/></div></div></c:if>
                    </div>
                </div>

                <div class="tab-panel" data-tab-panel="details">
                    <div class="detail-list">
                        <div class="detail-item"><div class="detail-label">Client contact person</div><div class="detail-value"><c:out value="${project.clientContactPerson}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Client email</div><div class="detail-value"><c:out value="${project.clientEmail}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Client phone</div><div class="detail-value"><c:out value="${empty project.clientPhone ? '—' : project.clientPhone}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Priority</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(project.priority.name())}"><c:out value="${project.priority.label}"/></span></div></div>
                        <div class="detail-item"><div class="detail-label">Start date</div><div class="detail-value"><c:out value="${project.startDate}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Expected completion</div><div class="detail-value"><c:out value="${project.expectedCompletionDate}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${project.deadline}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Project status</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(project.status.name())}"><c:out value="${project.status.label}"/></span></div></div>
                        <div class="detail-item"><div class="detail-label">Created</div><div class="detail-value"><c:out value="${project.createdAt}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Last updated</div><div class="detail-value"><c:out value="${project.updatedAt}"/></div></div>
                    </div>
                </div>

                <div class="tab-panel" data-tab-panel="activity">
                    <c:choose>
                        <c:when test="${empty activities}">
                            <div class="empty-state">
                                <h4>No activity yet</h4>
                                <p>Project changes and status updates will appear here.</p>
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

            <div style="margin-top:18px;">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects">Back to projects</a>
            </div>
        </main>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/confirm-modal.jspf" %>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
