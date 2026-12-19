<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Project Details | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/client/projects">My Projects</a><span>/</span><span><c:out value="${project.projectCode}"/></span></div>
                <h1><c:out value="${project.projectName}"/></h1>
                <p>Project overview and timeline. Internal team details are not shown.</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/client/projects">Back to projects</a>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="detail-grid">
                <div>
                    <div class="detail-card">
                        <div class="card-header">
                            <div>
                                <h3>Project overview</h3>
                                <p>Key information shared with your company.</p>
                            </div>
                            <span class="badge badge-${fn:toLowerCase(project.status.name())}"><c:out value="${project.status.label}"/></span>
                        </div>
                        <div class="detail-list">
                            <div class="detail-item"><div class="detail-label">Project ID</div><div class="detail-value"><c:out value="${project.projectCode}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Project name</div><div class="detail-value"><c:out value="${project.projectName}"/></div></div>
                            <div class="detail-item full"><div class="detail-label">Description</div><div class="detail-value"><c:out value="${project.description}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Category</div><div class="detail-value"><c:out value="${project.projectCategory}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Priority</div><div class="detail-value"><span class="badge badge-${fn:toLowerCase(project.priority.name())}"><c:out value="${project.priority.label}"/></span></div></div>
                            <div class="detail-item"><div class="detail-label">Start date</div><div class="detail-value"><c:out value="${cms:when(project.startDate)}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Expected completion</div><div class="detail-value"><c:out value="${cms:when(project.expectedCompletionDate)}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${cms:when(project.deadline)}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Company</div><div class="detail-value"><c:out value="${project.clientName}"/></div></div>
                        </div>
                    </div>
                </div>
                <div>
                    <div class="detail-card">
                        <div class="card-header"><div><h3>Status summary</h3><p>Current project state.</p></div></div>
                        <div class="card-body">
                            <p style="margin:0 0 10px;"><strong>Status:</strong> <span class="badge badge-${fn:toLowerCase(project.status.name())}"><c:out value="${project.status.label}"/></span></p>
                            <p style="margin:0 0 10px;"><strong>Priority:</strong> <span class="badge badge-${fn:toLowerCase(project.priority.name())}"><c:out value="${project.priority.label}"/></span></p>
                            <p style="margin:0 0 6px;"><strong>Checklist progress:</strong> ${progressPercent}%</p>
                            <div class="progress-bar" style="margin-bottom:12px;"><span style="width:${progressPercent}%"></span></div>
                            <p style="margin:0;color:#5a6a7a;font-size:13px;">For questions about this project, please contact your compliance/quality representative.</p>
                        </div>
                    </div>
                    <div class="detail-card" style="margin-top:20px;">
                        <div class="card-header"><div><h3>Timeline</h3><p>Approved and completed checklist items.</p></div></div>
                        <div class="card-body">
                            <c:choose>
                                <c:when test="${empty timeline}"><p class="muted small" style="margin:0;">Nothing approved yet.</p></c:when>
                                <c:otherwise><ul class="activity-list">
                                    <c:forEach var="t" items="${timeline}"><li class="activity-item"><div class="activity-dot"></div><div>
                                        <p class="activity-title"><c:out value="${t.title}"/></p>
                                        <div class="activity-meta"><c:out value="${t.status.label}"/> &middot; <c:out value="${t.reviewedAtText}"/></div></div></li></c:forEach>
                                </ul></c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                </div>
            </div>

            <div class="detail-card" style="margin-top:20px;">
                <div class="card-header"><div><h3>Checklist status</h3><p>${progress[1]} of ${progress[0] - progress[2]} applicable items approved or completed.</p></div></div>
                <c:choose>
                    <c:when test="${empty clientItems}"><div class="empty-state"><p>No checklist items are shared for this project yet.</p></div></c:when>
                    <c:otherwise>
                        <div class="table-wrap"><table>
                            <thead><tr><th>Item</th><th>Status</th><th>Due</th></tr></thead>
                            <tbody>
                            <c:set var="prevSection" value="${null}"/>
                            <c:forEach var="it" items="${clientItems}">
                                <c:if test="${it.section != prevSection}">
                                    <tr class="group-row" data-group-head><th colspan="3" scope="colgroup"><c:out value="${it.section}"/></th></tr>
                                    <c:set var="prevSection" value="${it.section}"/>
                                </c:if>
                                <tr><td><c:out value="${it.title}"/></td>
                                    <td><span class="badge st-${it.statusCss}"><c:out value="${it.status.label}"/></span></td>
                                    <td><c:out value="${it.dueDateText}"/></td></tr>
                            </c:forEach>
                            </tbody>
                        </table></div>
                    </c:otherwise>
                </c:choose>
            </div>

            <div class="detail-card" style="margin-top:20px;" id="documents">
                <div class="card-header"><div><h3>Documents</h3><p>Documents shared with you once the related item was approved. Open a document, then accept it or ask for changes.</p></div></div>
                <c:choose>
                    <c:when test="${empty clientDocuments}"><div class="empty-state"><p>No documents have been shared yet.</p></div></c:when>
                    <c:otherwise>
                        <div class="lt-bar">
                            <ui:listtools target="#clientDocsTable" placeholder="Search documents" nameLabel="Document">
                                <jsp:attribute name="filters">
                                    <ui:filter name="answer" label="Your answer">
                                        <option value="waiting">Waiting for you</option><option value="ACCEPTED">Accepted</option><option value="CHANGES_REQUESTED">Changes requested</option>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                        </div>
                        <div class="table-wrap" id="clientDocsTable"><table>
                            <thead><tr><th>Document</th><th>Checklist item</th><th>Version</th><th>Size</th><th></th><th>Your answer</th></tr></thead>
                            <tbody>
                            <c:forEach var="d" items="${clientDocuments}">
                                <tr data-lt-name="${fn:escapeXml(d.title)}" data-lt-date="${d.createdAt}"
                                    data-lt-answer="${d.clientDecisionCurrent ? d.clientDecision : 'waiting'}">
                                    <td><c:out value="${d.title}"/><div class="small muted"><c:out value="${d.latest.originalName}"/></div></td>
                                    <td><c:out value="${d.itemTitle}"/></td><td>v${d.currentVersion}</td><td><c:out value="${d.latest.sizeText}"/></td>
                                    <td><a class="btn btn-secondary btn-sm" data-doc-open href="${pageContext.request.contextPath}/client/projects/${project.id}/documents/${d.id}">Open</a></td>
                                    <td>
                                        <c:choose>
                                            <c:when test="${d.clientAccepted}"><span class="badge badge-client-ok">You accepted</span></c:when>
                                            <c:when test="${d.clientChangesOpen}"><span class="badge badge-client-changes">Changes requested</span>
                                                <c:if test="${not empty d.clientComment}"><div class="client-note">&ldquo;<c:out value="${d.clientComment}"/>&rdquo;</div></c:if>
                                                <div class="small muted">The team will send a new version.</div></c:when>
                                            <c:otherwise>
                                                <div class="decision-cell">
                                                    <form method="post" action="${pageContext.request.contextPath}/client/projects/${project.id}/documents/${d.id}/decision" style="margin:0;">
                                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                                        <input type="hidden" name="decision" value="ACCEPTED">
                                                        <button type="submit" class="btn btn-primary btn-sm" data-needs-open ${d.clientViewed ? '' : 'disabled title="Open the document first"'}>Accept</button>
                                                    </form>
                                                    <button type="button" class="btn btn-danger btn-sm" data-needs-open ${d.clientViewed ? '' : 'disabled title="Open the document first"'}
                                                            data-changes-open="${pageContext.request.contextPath}/client/projects/${project.id}/documents/${d.id}/decision" data-doc-title="${fn:escapeXml(d.title)}">Request changes</button>
                                                    <c:if test="${!d.clientViewed}"><span class="decision-hint">Open the document first to answer.</span></c:if>
                                                </div>
                                            </c:otherwise>
                                        </c:choose>
                                    </td>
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
<div class="modal-overlay" id="changesModal" aria-hidden="true">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="changesTitle">
        <h3 id="changesTitle">Request changes</h3>
        <p>Tell the team what should change in <strong data-doc-name></strong>.</p>
        <form method="post" action="#" style="margin-top:14px;">
            <input type="hidden" name="_csrf" value="${csrfToken}">
            <input type="hidden" name="decision" value="CHANGES_REQUESTED">
            <textarea class="form-control" name="comment" maxlength="2000" required aria-label="What should change" data-junk-check="comment" placeholder="Say what should change (at least 15 characters, 3 or more words)."></textarea>
            <div class="field-error"></div>
            <div class="modal-actions">
                <button type="button" class="btn btn-secondary" data-changes-close>Cancel</button>
                <button type="submit" class="btn btn-danger">Send request</button>
            </div>
        </form>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
