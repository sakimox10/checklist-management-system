<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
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
                    <button type="button" class="btn btn-danger" data-archive-open>Archive</button>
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
                <div class="card-header" style="align-items:center;">
                    <div style="display:flex; gap:10px; align-items:center; flex-wrap:wrap;">
                        <c:choose>
                            <c:when test="${canManage && !project.archived && !project.status.finalStatus}">
                                <span class="status-anchor">
                                    <button type="button" class="badge badge-${fn:toLowerCase(project.status.name())} status-btn" data-status-open aria-controls="statusPop" aria-expanded="false"
                                            title="Change project status"><c:out value="${project.status.label}"/></button>
                                    <div class="status-pop" id="statusPop" role="dialog" aria-label="Change project status" hidden>
                                        <div class="lt-pop-head">Move project to</div>
                                        <div class="stage-flow">
                                            <c:forEach var="stg" items="NOT_STARTED:Not Started,IN_PROGRESS:In Progress,ON_HOLD:On Hold,COMPLETED:Completed" varStatus="vs">
                                                <c:set var="stName" value="${fn:substringBefore(stg, ':')}"/>
                                                <c:if test="${!vs.first}"><span class="stage-arrow" aria-hidden="true">&rarr;</span></c:if>
                                                <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/status?status=${stName}">
                                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                                    <input type="hidden" name="returnTo" value="/manager/projects/${project.id}">
                                                    <button type="submit" class="stage ${project.status.name() == stName ? 'is-current' : ''}"
                                                            ${project.status.name() == stName || !fn:contains(project.status.nextNames, stName) ? 'disabled' : ''}
                                                            <c:if test="${stName == 'COMPLETED'}">data-confirm="Mark this project as Completed? Completed is final, so its status can't be changed afterwards." data-confirm-title="Complete project" data-confirm-label="Mark completed"</c:if>
                                                    >${fn:substringAfter(stg, ':')}</button>
                                                </form>
                                            </c:forEach>
                                        </div>
                                        <div class="stage-side">
                                            <span class="small">or</span>
                                            <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/status?status=CANCELLED">
                                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                                <input type="hidden" name="returnTo" value="/manager/projects/${project.id}">
                                                <button type="submit" class="stage stage-danger" ${fn:contains(project.status.nextNames, 'CANCELLED') ? '' : 'disabled'}
                                                        data-confirm="Cancel this project? Cancelled is final, so its status can't be changed afterwards." data-confirm-title="Cancel project"
                                                        data-confirm-label="Cancel project" data-confirm-danger="true">Cancelled</button>
                                            </form>
                                        </div>
                                        <p class="stage-note">Only the next allowed stages can be clicked. Completed and Cancelled are final.</p>
                                    </div>
                                </span>
                            </c:when>
                            <c:otherwise>
                                <span class="badge badge-${fn:toLowerCase(project.status.name())}" title="${project.status.finalStatus ? 'Final status' : ''}"><c:out value="${project.status.label}"/></span>
                            </c:otherwise>
                        </c:choose>
                        <span class="badge badge-${fn:toLowerCase(project.priority.name())}"><c:out value="${project.priority.label}"/> priority</span>
                        <c:if test="${project.archived}"><span class="badge badge-inactive">Archived</span></c:if>
                    </div>
                    <c:if test="${canManage && !project.archived}">
                        <span class="small muted">${project.status.finalStatus ? 'This status is final.' : 'Click the status to move the project to its next stage.'}</span>
                    </c:if>
                </div>
            </div>

            <div class="detail-card" data-tabs data-initial-tab="overview">
                <div class="tabs">
                    <button type="button" class="tab-btn active" data-tab="overview">Overview</button>
                    <button type="button" class="tab-btn" data-tab="details">Project Details</button>
                    <button type="button" class="tab-btn" data-tab="checklist">Checklist (${progress[0]})</button>
                    <button type="button" class="tab-btn" data-tab="team">Team (${fn:length(members)})</button>
                    <button type="button" class="tab-btn" data-tab="calls">Client calls (${fn:length(projectCalls)})</button>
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
                        <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${cms:when(project.deadline)}"/></div></div>
                        <c:if test="${project.archived}"><div class="detail-item"><div class="detail-label">Previous status</div><div class="detail-value"><c:out value="${empty project.previousStatus ? project.status.label : project.previousStatus.label}"/></div></div></c:if>
                        <c:if test="${project.archived}"><div class="detail-item"><div class="detail-label">Archived at</div><div class="detail-value"><c:out value="${cms:when(project.archivedAt)}"/></div></div></c:if>
                        <c:if test="${project.archived && not empty project.archiveReason}"><div class="detail-item"><div class="detail-label">Archive reason</div><div class="detail-value" data-archive-reason><c:out value="${project.archiveReasonText}"/></div></div></c:if>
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
                        <div class="detail-item"><div class="detail-label">Start date</div><div class="detail-value"><c:out value="${cms:when(project.startDate)}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Expected completion</div><div class="detail-value"><c:out value="${cms:when(project.expectedCompletionDate)}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${cms:when(project.deadline)}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Project status</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(project.status.name())}"><c:out value="${project.status.label}"/></span></div></div>
                        <div class="detail-item"><div class="detail-label">Created</div><div class="detail-value"><c:out value="${cms:when(project.createdAt)}"/></div></div>
                        <div class="detail-item"><div class="detail-label">Last updated</div><div class="detail-value"><c:out value="${cms:when(project.updatedAt)}"/></div></div>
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
                            <div class="add-item-row">
                                <button type="button" class="btn btn-primary btn-sm" data-template-open="1" ${empty templates ? 'disabled title="No active templates yet"' : ''}>Add from template</button>
                            </div>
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
                            <ui:listtools target="#checklistTable" placeholder="Search checklist items" nameLabel="Title">
                                <jsp:attribute name="filters">
                                    <ui:filter name="status" label="Status">
                                        <c:forEach var="cs" items="${checklistStatuses}"><option value="${cs.name()}"><c:out value="${cs.label}"/></option></c:forEach>
                                    </ui:filter>
                                    <ui:filter name="assignee" label="Assignee">
                                        <option value="none">Nobody yet</option>
                                        <c:forEach var="mb" items="${members}"><option value="${mb.id}"><c:out value="${mb.fullName}"/></option></c:forEach>
                                    </ui:filter>
                                    <ui:filter name="priority" label="Priority">
                                        <option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option><option value="CRITICAL">Critical</option>
                                    </ui:filter>
                                    <ui:filter name="client" label="Client">
                                        <option value="waiting">New version sent</option><option value="ACCEPTED">Accepted</option><option value="CHANGES_REQUESTED">Changes requested</option>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                            <div class="table-wrap" id="checklistTable"><table>
                                <thead><tr><th>Item</th><th>Status</th><th>Assigned to</th><th>Due</th><th>Docs</th><th>Client</th><c:if test="${canManage && !project.archived}"><th>Assign</th><th>Order</th></c:if></tr></thead>
                                <tbody>
                                <c:set var="prevSection" value="${null}"/>
                                <c:forEach var="it" items="${checklistItems}">
                                    <c:if test="${it.section != prevSection}">
                                        <tr class="group-row" data-lt-skip data-group-head><th colspan="${canManage && !project.archived ? 8 : 6}" scope="colgroup"><c:out value="${it.section}"/></th></tr>
                                        <c:set var="prevSection" value="${it.section}"/>
                                    </c:if>
                                    <tr data-lt-group="${fn:escapeXml(it.section)}" data-lt-name="${fn:escapeXml(it.title)}" data-lt-date="${it.createdAt}" data-lt-status="${it.status.name()}"
                                        data-lt-assignee="${empty it.assigneeIds ? 'none' : fn:replace(it.assigneeIdsCsv, ',', '|')}" data-lt-priority="${it.priority.name()}"
                                        data-lt-client="${empty it.clientDecision ? '' : (it.clientDecisionStale ? 'waiting' : it.clientDecision)}">
                                        <td><a href="${pageContext.request.contextPath}/checklist/items/${it.id}"><c:out value="${it.title}"/></a>
                                            <c:if test="${it.evidenceRequired}"><span class="small muted"> &middot; evidence required</span></c:if>
                                            <c:if test="${!it.clientVisible}"><span class="small muted"> &middot; internal</span></c:if></td>
                                        <td><span class="badge st-${it.statusCss}"><c:out value="${it.status.label}"/></span></td>
                                        <td><c:choose><c:when test="${empty it.assigneeNames}">&mdash;</c:when><c:otherwise>
                                            <div class="assignee-list"><c:forEach var="an" items="${it.assigneeNames}"><span><c:out value="${an}"/></span></c:forEach></div></c:otherwise></c:choose>
                                            <c:if test="${it.allocationMode == 'SELF'}"><div class="small muted">picked up</div></c:if></td>
                                        <td class="${it.overdue ? 'text-danger' : ''}"><c:out value="${it.dueDateText}"/></td>
                                        <td>${it.documentCount}</td>
                                        <td><%@ include file="/WEB-INF/views/checklist/client-decision.jspf" %></td>
                                        <c:if test="${canManage && !project.archived}">
                                            <td>
                                                <c:if test="${!it.status.closed && !it.status.inReview}">
                                                    <button type="button" class="btn btn-secondary btn-sm" data-assign-open="${it.id}" data-picked="${it.assigneeIdsCsv}"
                                                            data-item-title="${fn:escapeXml(it.title)}" ${empty members ? 'disabled title="Add people on the Team tab first"' : ''}>${empty it.assigneeIds ? 'Assign' : 'Change'}</button>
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
                        <div style="margin-bottom:16px;">
                            <button type="button" class="btn btn-primary btn-sm" data-team-picker-open="1">Add to team</button>
                        </div>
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

                <div class="tab-panel" data-tab-panel="calls" id="calls">
                    <p class="small muted" style="margin-top:0;">Recorded calls with the client, their transcript and the requirements draft. The team sees only approved requirements; the client sees none of this.</p>
                    <c:if test="${canUploadCall}">
                        <div style="margin-bottom:16px;"><button type="button" class="btn btn-primary btn-sm" data-modal-open="callUploadModal">Upload call</button></div>
                    </c:if>
                    <c:choose>
                        <c:when test="${empty projectCalls}">
                            <div class="empty-state"><h4>No calls yet</h4><p>${canUploadCall ? 'Upload a call with the client to get a transcript and a requirements draft.' : 'Calls added by the project manager appear here.'}</p></div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap"><table>
                                <thead><tr><th>Call</th><th>Call date</th><th>Status</th><th></th></tr></thead>
                                <tbody>
                                <c:forEach var="pc" items="${projectCalls}">
                                    <tr>
                                        <td><c:out value="${pc.title}"/></td>
                                        <td class="nowrap"><c:out value="${pc.callDateText}"/></td>
                                        <td><span class="badge ${pc.status.badge}"><c:out value="${pc.status.label}"/></span></td>
                                        <td><a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/calls/${pc.id}">Open</a></td>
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

            <div style="margin-top:18px;">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects">Back to projects</a>
            </div>
        </main>
    </div>
</div>
<c:if test="${canManage && !project.archived}">
<div class="modal-overlay" id="teamPickerModal" aria-hidden="true">
    <div class="modal modal-wide" role="dialog" aria-modal="true" aria-labelledby="teamPickerTitle">
        <h3 id="teamPickerTitle">Add to team</h3>
        <p>Pick the employees to add to <c:out value="${project.projectName}"/>. People already on this team are greyed out.</p>
        <form method="post" action="${pageContext.request.contextPath}/manager/projects/${project.id}/members" id="teamPickerForm">
            <input type="hidden" name="_csrf" value="${csrfToken}">
            <c:choose>
                <c:when test="${empty allEmployees}">
                    <div class="empty-state" style="margin-top:16px;"><h4>No active employees</h4><p>Ask an admin to add employees first.</p></div>
                </c:when>
                <c:otherwise>
                    <ul class="picker-list">
                        <c:forEach var="e" items="${allEmployees}">
                            <c:set var="onTeam" value="${memberIds.contains(e.id)}"/>
                            <li>
                                <label class="picker-row ${onTeam ? 'is-locked' : ''}">
                                    <input type="checkbox" class="picker-check" name="userId" value="${e.id}" ${onTeam ? 'disabled' : ''}>
                                    <span class="picker-circle" aria-hidden="true"></span>
                                    <span class="picker-info">
                                        <span class="picker-name"><c:out value="${e.fullName}"/></span>
                                        <span class="small muted"><c:out value="${empty e.employeeId ? '—' : e.employeeId}"/> &middot; <c:out value="${empty e.department ? '—' : e.department}"/></span>
                                        <c:if test="${!onTeam}"><c:set var="ld" value="${workload[e.id]}"/>
                                            <span class="small muted load-line"><c:choose>
                                                <c:when test="${empty ld || ld.projectCount == 0}">Not on any other active project</c:when>
                                                <c:otherwise>On ${ld.projectCount} other project${ld.projectCount == 1 ? '' : 's'}: <c:out value="${ld.projectsText}"/></c:otherwise>
                                            </c:choose> &middot; ${empty ld ? 0 : ld.openItems} open item${(empty ld ? 0 : ld.openItems) == 1 ? '' : 's'}</span>
                                        </c:if>
                                    </span>
                                    <c:if test="${onTeam}"><span class="badge badge-inactive">On team</span></c:if>
                                </label>
                            </li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
            <div class="modal-actions" style="align-items:center;">
                <span class="small muted" id="teamPickerCount" style="margin-right:auto;">No one selected</span>
                <button type="button" class="btn btn-secondary" data-team-picker-close="1">Cancel</button>
                <button type="submit" class="btn btn-primary" id="teamPickerSubmit" disabled>Add</button>
            </div>
        </form>
    </div>
</div>
</c:if>
<c:if test="${canManage && !project.archived}">
<c:set var="assignReturn" value="/manager/projects/${project.id}#checklist"/>
<%@ include file="/WEB-INF/views/checklist/assign-modal.jspf" %>
<div class="modal-overlay" id="templateModal" aria-hidden="true">
    <div class="modal modal-wide" role="dialog" aria-modal="true" aria-labelledby="templateModalTitle">
        <h3 id="templateModalTitle">Add from template</h3>
        <p>Pick one or more templates. Their steps are added to this checklist together. Templates already added are greyed out.</p>
        <form method="post" action="${pageContext.request.contextPath}/checklist/projects/${project.id}/apply-template">
            <input type="hidden" name="_csrf" value="${csrfToken}">
            <ul class="picker-list">
                <c:forEach var="t" items="${templates}">
                    <c:set var="tplUsed" value="${appliedTemplateIds.contains(t.id)}"/>
                    <li><label class="picker-row ${tplUsed ? 'is-locked' : ''}">
                        <input type="checkbox" class="picker-check" name="templateId" value="${t.id}" ${tplUsed ? 'disabled data-locked' : ''}>
                        <span class="picker-circle" aria-hidden="true"></span>
                        <span class="picker-info"><span class="picker-name"><c:out value="${t.name}"/></span>
                            <span class="small muted">${t.itemCount} step${t.itemCount == 1 ? '' : 's'}<c:if test="${not empty t.category}"> &middot; <c:out value="${t.category}"/></c:if></span></span>
                        <c:if test="${tplUsed}"><span class="badge badge-inactive picker-meta">Added</span></c:if>
                    </label></li>
                </c:forEach>
            </ul>
            <div class="modal-field"><label class="form-label" for="tplDue" style="margin:0;">Due date for the new items</label>
                <input class="form-control" type="date" id="tplDue" name="dueDate"><span class="small muted">optional</span></div>
            <div class="modal-actions" style="align-items:center;">
                <span class="small muted" data-pick-count style="margin-right:auto;">No template selected</span>
                <button type="button" class="btn btn-secondary" data-pick-close>Cancel</button>
                <button type="submit" class="btn btn-primary" data-pick-submit disabled>Apply template</button>
            </div>
        </form>
    </div>
</div>
</c:if>
<%@ include file="/WEB-INF/views/common/confirm-modal.jspf" %>
<c:if test="${canUploadCall}"><%@ include file="/WEB-INF/views/calls/upload-modal.jspf" %></c:if>
<c:if test="${canManage && !project.archived}"><%@ include file="/WEB-INF/views/manager/archive-modal.jspf" %></c:if>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
