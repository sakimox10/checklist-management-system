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
                <c:if test="${canManage}">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects/${project.id}/edit">Edit project</a>
                </c:if>
                <c:if test="${canManage && !project.archived}">
                    <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/archive" style="display:inline;">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <button type="submit" class="btn btn-danger"
                                data-confirm="Archive this project? It will be hidden from the default project list but its records will be preserved."
                                data-confirm-title="Archive project"
                                data-confirm-label="Archive project"
                                data-confirm-danger="true">Archive</button>
                    </form>
                </c:if>
                <c:if test="${canManage && project.archived}">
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
                    <button type="button" class="tab-btn" data-tab="checklist">Checklist (${progress[0]})</button>
                    <button type="button" class="tab-btn" data-tab="team">Team (${fn:length(members)})</button>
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
                        <div class="detail-item"><div class="detail-label">Client account</div><div class="detail-value">
                            <c:choose>
                                <c:when test="${not empty clientAccount}"><c:out value="${clientAccount.fullName}"/> (<c:out value="${clientAccount.email}"/>)</c:when>
                                <c:otherwise><span class="muted">None linked &middot; no client can see this project yet</span></c:otherwise>
                            </c:choose></div></div>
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

                <div class="tab-panel" data-tab-panel="checklist" id="checklist">
                    <div class="progress-summary">
                        <div class="flex items-center gap-8 wrap" style="justify-content:space-between;">
                            <strong>${progressPercent}% complete</strong>
                            <span class="small muted">${progress[1]} approved or completed &middot; ${progress[3]} waiting for review &middot; ${progress[4]} open or in progress &middot; ${progress[2]} not applicable</span>
                        </div>
                        <div class="progress-bar"><span style="width:${progressPercent}%"></span></div>
                    </div>
                    <c:if test="${canManage && !project.archived}">
                        <div class="checklist-tools">
                            <form method="post" action="${pageContext.request.contextPath}/checklist/projects/${project.id}/apply-template" class="flex items-center gap-8 wrap">
                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                <label class="small muted" for="templateSelect" style="font-weight:600;">Add from template</label>
                                <select class="form-select" id="templateSelect" name="templateId" style="width:auto; min-width:240px; min-height:38px; padding:8px 12px;">
                                    <c:forEach var="t" items="${templates}"><option value="${t.id}"><c:out value="${t.name}"/> (${t.itemCount} steps)</option></c:forEach>
                                </select>
                                <label class="small muted" for="tplDue">Due</label>
                                <input class="form-control" type="date" id="tplDue" name="dueDate" style="width:auto; min-height:38px; padding:8px 12px;">
                                <button type="submit" class="btn btn-primary btn-sm" ${empty templates ? 'disabled' : ''}>Apply template</button>
                            </form>
                            <details class="add-item">
                                <summary class="btn btn-secondary btn-sm">Add a custom item</summary>
                                <form method="post" action="${pageContext.request.contextPath}/checklist/projects/${project.id}/items" style="margin-top:14px;">
                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                    <div class="form-row">
                                        <div class="form-group"><label class="form-label" for="ciTitle">Title<span class="req">*</span></label><input class="form-control" id="ciTitle" name="title" maxlength="255" required></div>
                                        <div class="form-group"><label class="form-label" for="ciSection">Section</label><input class="form-control" id="ciSection" name="section" maxlength="150" placeholder="General"></div>
                                    </div>
                                    <div class="form-group"><label class="form-label" for="ciDesc">Description</label><textarea class="form-control" id="ciDesc" name="description"></textarea></div>
                                    <div class="form-row-3">
                                        <div class="form-group"><label class="form-label" for="ciPriority">Priority</label>
                                            <select class="form-select" id="ciPriority" name="priority"><option value="LOW">Low</option><option value="MEDIUM" selected>Medium</option><option value="HIGH">High</option><option value="CRITICAL">Critical</option></select></div>
                                        <div class="form-group"><label class="form-label" for="ciDue">Due date</label><input class="form-control" type="date" id="ciDue" name="dueDate"></div>
                                        <div class="form-group"><label class="form-label" for="ciVisible">Visible to client</label>
                                            <select class="form-select" id="ciVisible" name="clientVisible"><option value="1">Yes</option><option value="0">No, internal only</option></select></div>
                                    </div>
                                    <div class="form-group"><label><input type="checkbox" name="evidenceRequired"> Evidence document required before submitting</label></div>
                                    <div class="form-group"><label class="form-label" for="ciNotes">Evidence notes</label><input class="form-control" id="ciNotes" name="evidenceNotes" maxlength="500"></div>
                                    <button type="submit" class="btn btn-primary btn-sm">Add item</button>
                                </form>
                            </details>
                        </div>
                    </c:if>
                    <c:choose>
                        <c:when test="${empty checklistItems}">
                            <div class="empty-state"><h4>No checklist yet</h4><p>Apply a template or add custom items to build this project's checklist.</p></div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap"><table>
                                <thead><tr><th>Item</th><th>Status</th><th>Assigned to</th><th>Due</th><th>Docs</th><c:if test="${canManage && !project.archived}"><th>Assign</th><th>Order</th></c:if></tr></thead>
                                <tbody>
                                <c:forEach var="it" items="${checklistItems}">
                                    <tr>
                                        <td><div class="small muted"><c:out value="${it.section}"/></div>
                                            <a href="${pageContext.request.contextPath}/checklist/items/${it.id}"><c:out value="${it.title}"/></a>
                                            <c:if test="${it.evidenceRequired}"><span class="small muted"> &middot; evidence required</span></c:if>
                                            <c:if test="${!it.clientVisible}"><span class="small muted"> &middot; internal</span></c:if></td>
                                        <td><span class="badge st-${it.statusCss}"><c:out value="${it.status.label}"/></span></td>
                                        <td><c:out value="${empty it.assignedToName ? '—' : it.assignedToName}"/><c:if test="${it.allocationMode == 'SELF'}"><div class="small muted">picked up</div></c:if></td>
                                        <td class="${it.overdue ? 'text-danger' : ''}"><c:out value="${it.dueDateText}"/></td>
                                        <td>${it.documentCount}</td>
                                        <c:if test="${canManage && !project.archived}">
                                            <td>
                                                <c:if test="${!it.status.closed && !it.status.inReview}">
                                                <form method="post" action="${pageContext.request.contextPath}/checklist/items/${it.id}/assign" class="flex items-center gap-8">
                                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                                    <input type="hidden" name="returnTo" value="/manager/projects/${project.id}#checklist">
                                                    <select class="form-select" name="userId" aria-label="Assign ${it.title}" style="width:auto; min-height:34px; padding:6px 10px;">
                                                        <c:forEach var="mb" items="${members}"><option value="${mb.id}" ${mb.id == it.assignedTo ? 'selected' : ''}><c:out value="${mb.fullName}"/></option></c:forEach>
                                                    </select>
                                                    <button type="submit" class="btn btn-secondary btn-sm" ${empty members ? 'disabled' : ''}>${empty it.assignedTo ? 'Assign' : 'Reassign'}</button>
                                                </form>
                                                </c:if>
                                            </td>
                                            <td class="nowrap">
                                                <form method="post" action="${pageContext.request.contextPath}/checklist/items/${it.id}/move-up" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><input type="hidden" name="returnTo" value="/manager/projects/${project.id}#checklist"><button class="btn-icon" type="submit" aria-label="Move up">&uarr;</button></form>
                                                <form method="post" action="${pageContext.request.contextPath}/checklist/items/${it.id}/move-down" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><input type="hidden" name="returnTo" value="/manager/projects/${project.id}#checklist"><button class="btn-icon" type="submit" aria-label="Move down">&darr;</button></form>
                                            </td>
                                        </c:if>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table></div>
                        </c:otherwise>
                    </c:choose>
                </div>

                <div class="tab-panel" data-tab-panel="team" id="team">
                    <p class="small muted" style="margin-top:0;">Only employees on the team can see this project and work on its checklist.</p>
                    <c:if test="${canManage && !project.archived}">
                        <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/members" class="flex items-center gap-8 wrap" style="margin-bottom:16px;">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <label class="small muted" for="memberSelect" style="font-weight:600;">Add employee</label>
                            <select class="form-select" id="memberSelect" name="userId" style="width:auto; min-width:260px; min-height:38px; padding:8px 12px;">
                                <c:forEach var="e" items="${eligibleMembers}">
                                    <option value="${e.id}"><c:out value="${e.fullName}"/><c:if test="${not empty e.employeeId}"> (<c:out value="${e.employeeId}"/>)</c:if> &middot; <c:out value="${e.department}"/></option>
                                </c:forEach>
                            </select>
                            <button type="submit" class="btn btn-primary btn-sm" ${empty eligibleMembers ? 'disabled' : ''}>Add to team</button>
                        </form>
                    </c:if>
                    <c:choose>
                        <c:when test="${empty members}">
                            <div class="empty-state"><h4>No team members yet</h4><p>Add employees so they can see this project and pick up checklist items.</p></div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap"><table>
                                <thead><tr><th>Employee</th><th>Employee ID</th><th>Department</th><th>Status</th><c:if test="${canManage && !project.archived}"><th>Actions</th></c:if></tr></thead>
                                <tbody>
                                <c:forEach var="m" items="${members}">
                                    <tr>
                                        <td><c:out value="${m.fullName}"/><div class="small muted"><c:out value="${m.email}"/></div></td>
                                        <td><c:out value="${empty m.employeeId ? '—' : m.employeeId}"/></td>
                                        <td><c:out value="${m.department}"/></td>
                                        <td><span class="badge ${m.active ? 'badge-active' : 'badge-inactive'}">${m.active ? 'Active' : 'Inactive'}</span></td>
                                        <c:if test="${canManage && !project.archived}">
                                            <td>
                                                <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/members/${m.id}/remove" style="display:inline;">
                                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                                    <button type="submit" class="btn btn-secondary btn-sm"
                                                            data-confirm="Remove this employee from the project team? They will no longer see this project."
                                                            data-confirm-title="Remove team member" data-confirm-label="Remove" data-confirm-danger="true">Remove</button>
                                                </form>
                                            </td>
                                        </c:if>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table></div>
                        </c:otherwise>
                    </c:choose>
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
