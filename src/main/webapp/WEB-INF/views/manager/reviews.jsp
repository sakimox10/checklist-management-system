<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Review Queue | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar"><div class="topbar-left">
            <h1>Review Queue</h1>
            <p>Checklist items submitted for review in ${sessionScope.authUser.role.name() == 'ADMIN' ? 'all active projects' : 'the projects you manage'}. Only an authorised reviewer decides; nothing is approved automatically.</p></div></header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="stats-grid">
                <div class="stat-card"><div class="stat-label">Waiting for review</div><div class="stat-value">${waitingCount}</div></div>
                <div class="stat-card"><div class="stat-label">Review started</div><div class="stat-value">${inReviewCount}</div></div>
                <div class="stat-card"><div class="stat-label">Client asked for changes</div><div class="stat-value">${clientChangesCount}</div></div>
            </div>
            <div class="card">
                <div class="card-header"><div><h3>Submitted by employees</h3><p>Open an item to approve it or request changes.</p></div></div>
                <c:choose>
                    <c:when test="${empty queue}"><div class="empty-state"><h4>Nothing to review</h4><p>Submitted checklist items will appear here.</p></div></c:when>
                    <c:otherwise>
                        <div class="lt-bar">
                            <ui:listtools target="#queueTable" placeholder="Search the queue" nameLabel="Item">
                                <jsp:attribute name="filters">
                                    <ui:filter name="project" label="Project">
                                        <c:forEach var="qp" items="${queueProjects}"><option value="${qp.key}"><c:out value="${qp.value}"/></option></c:forEach>
                                    </ui:filter>
                                    <ui:filter name="employee" label="Employee">
                                        <c:forEach var="qe" items="${queuePeople}"><option value="${qe.key}"><c:out value="${qe.value}"/></option></c:forEach>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                        </div>
                        <div class="table-wrap" id="queueTable"><table>
                            <thead><tr><th>Item</th><th>Project</th><th>Submitted by</th><th>Submitted</th><th>Evidence</th><th>Status</th><th></th></tr></thead>
                            <tbody>
                            <c:forEach var="it" items="${queue}">
                                <tr data-lt-name="${fn:escapeXml(it.title)}" data-lt-date="${it.submittedAt}" data-lt-project="${it.projectId}" data-lt-employee="${fn:replace(it.assigneeIdsCsv, ',', '|')}">
                                    <td><div class="small muted"><c:out value="${it.section}"/></div><c:out value="${it.title}"/></td>
                                    <td><a class="table-link" href="${ctx}/manager/projects/${it.projectId}"><c:out value="${it.projectCode}"/></a><div class="small muted"><c:out value="${it.projectName}"/></div></td>
                                    <td><c:out value="${empty it.assigneeIds ? '-' : it.assigneeNamesText}"/></td>
                                    <td class="nowrap"><c:out value="${it.submittedAtText}"/></td>
                                    <td>${it.documentCount} file${it.documentCount == 1 ? '' : 's'}<c:if test="${it.evidenceRequired}"><div class="small muted">required</div></c:if></td>
                                    <td><span class="badge st-${it.statusCss}"><c:out value="${it.status.label}"/></span></td>
                                    <td><a class="btn btn-primary btn-sm" href="${ctx}/checklist/items/${it.id}">Review</a></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table></div>
                    </c:otherwise>
                </c:choose>
            </div>
            <div class="card" style="margin-top:20px;" id="client-feedback">
                <div class="card-header"><div><h3>Client answers</h3><p>What clients said about the documents shared with them. After a change request, upload the next version on the item page.</p></div></div>
                <c:choose>
                    <c:when test="${empty clientFeedback}"><div class="empty-state"><p>No client answers yet.</p></div></c:when>
                    <c:otherwise>
                        <div class="lt-bar">
                            <ui:listtools target="#clientFeedbackTable" placeholder="Search client answers" nameLabel="Document">
                                <jsp:attribute name="filters">
                                    <ui:filter name="answer" label="Answer">
                                        <option value="CHANGES_REQUESTED">Changes requested</option><option value="ACCEPTED">Accepted</option><option value="waiting">New version sent</option>
                                    </ui:filter>
                                    <ui:filter name="project" label="Project">
                                        <c:forEach var="cp" items="${feedbackProjects}"><option value="${cp.key}"><c:out value="${cp.value}"/></option></c:forEach>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                        </div>
                        <div class="table-wrap" id="clientFeedbackTable"><table>
                            <thead><tr><th>Document</th><th>Project</th><th>Answer</th><th>Comment</th><th>When</th><th></th></tr></thead>
                            <tbody>
                            <c:forEach var="d" items="${clientFeedback}">
                                <tr data-lt-name="${fn:escapeXml(d.title)}" data-lt-project="${d.projectId}" data-lt-answer="${d.clientDecisionCurrent ? d.clientDecision : 'waiting'}">
                                    <td><c:out value="${d.title}"/> <span class="small muted">v${d.clientDecisionVersion}</span><div class="small muted"><c:out value="${d.itemTitle}"/></div></td>
                                    <td><a class="table-link" href="${ctx}/manager/projects/${d.projectId}#checklist"><c:out value="${d.projectCode}"/></a><div class="small muted"><c:out value="${d.projectName}"/></div></td>
                                    <td><c:choose>
                                        <c:when test="${!d.clientDecisionCurrent}"><span class="badge badge-client-wait">v${d.currentVersion} sent</span></c:when>
                                        <c:when test="${d.clientDecision == 'ACCEPTED'}"><span class="badge badge-client-ok">Accepted</span></c:when>
                                        <c:otherwise><span class="badge badge-client-changes">Changes requested</span></c:otherwise></c:choose></td>
                                    <td><div class="client-note" style="margin:0;"><c:out value="${empty d.clientComment ? '—' : d.clientComment}"/></div></td>
                                    <td class="nowrap"><c:out value="${cms:when(d.clientDecisionAt)}"/></td>
                                    <td><a class="btn ${d.clientChangesOpen ? 'btn-primary' : 'btn-secondary'} btn-sm" href="${ctx}/checklist/items/${d.itemId}#documents">${d.clientChangesOpen ? 'Upload new version' : 'Open item'}</a></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table></div>
                    </c:otherwise>
                </c:choose>
            </div>
        </main>
    </div>
</div>
<script src="${ctx}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
