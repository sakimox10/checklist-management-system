<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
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
        <header class="topbar"><div class="topbar-left">
            <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/employee/home">My Work</a><span>/</span><a href="${pageContext.request.contextPath}/employee/projects">My Projects</a><span>/</span><span><c:out value="${project.projectCode}"/></span></div>
            <h1><c:out value="${project.projectName}"/></h1>
            <p><c:out value="${project.projectCode}"/> &middot; Manager <c:out value="${project.managerName}"/> &middot; Deadline <c:out value="${cms:when(project.deadline)}"/></p></div></header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card" style="padding:18px 22px; margin-bottom:20px;">
                <c:if test="${not empty project.description}"><p style="margin-top:0;"><c:out value="${project.description}"/></p></c:if>
                <div class="progress-summary" style="margin-bottom:0;">
                    <div class="flex items-center gap-8 wrap" style="justify-content:space-between;"><strong>${progressPercent}% complete</strong>
                        <span class="small muted">${progress[1]} approved or completed &middot; ${progress[3]} waiting for review &middot; ${progress[4]} open or in progress</span></div>
                    <div class="progress-bar"><span style="width:${progressPercent}%"></span></div>
                </div>
            </div>
            <div class="card" id="empChecklist">
                <div class="card-header"><h3>Checklist</h3></div>
                <c:if test="${not empty checklistItems}">
                <div class="lt-bar">
                    <ui:listtools target="#empChecklist" placeholder="Search checklist items" nameLabel="Title">
                        <jsp:attribute name="filters">
                            <ui:filter name="mine" label="Assigned to">
                                <option value="yes">Me</option><option value="no">Others or nobody</option>
                            </ui:filter>
                            <ui:filter name="status" label="Status">
                                <option value="OPEN">Open</option><option value="ASSIGNED">Assigned</option><option value="IN_PROGRESS">In Progress</option>
                                <option value="CHANGES_REQUESTED">Changes Requested</option><option value="SUBMITTED">Submitted</option><option value="UNDER_REVIEW">Under Review</option>
                                <option value="APPROVED">Approved</option><option value="COMPLETED">Completed</option><option value="NOT_APPLICABLE">Not Applicable</option>
                            </ui:filter>
                            <ui:filter name="due" label="Due">
                                <option value="overdue">Overdue</option><option value="week">Next 7 days</option><option value="later">Later</option><option value="none">No due date</option>
                            </ui:filter>
                        </jsp:attribute>
                    </ui:listtools>
                </div>
                </c:if>
                <c:set var="rows" value="${checklistItems}"/><c:set var="emptyText" value="This project has no checklist items yet."/><c:set var="showClaim" value="${true}"/><c:set var="showProject" value="${false}"/>
                <c:set var="claimReturn" value="/employee/projects/${project.id}"/>
                <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
            </div>
            <c:if test="${not empty approvedCalls}">
                <div class="card" id="clientRequirements" style="margin-top:20px;">
                    <div class="card-header"><div><h3>Client requirements</h3><p>What the client asked for on calls, checked and approved by your manager.</p></div></div>
                    <div class="card-body">
                        <c:set var="noSeek" value="${true}"/>
                        <c:forEach var="ac" items="${approvedCalls}">
                            <div class="req-card">
                                <h4 style="margin:0 0 4px;"><c:out value="${ac.call.title}"/></h4>
                                <p class="small muted" style="margin:0 0 12px;"><c:out value="${ac.call.callDateText}"/> &middot; approved by <c:out value="${ac.call.approvedByName}"/></p>
                                <c:set var="call" value="${ac.call}"/><c:set var="sections" value="${ac.sections}"/>
                                <%@ include file="/WEB-INF/views/calls/draft-read.jspf" %>
                            </div>
                        </c:forEach>
                    </div>
                </div>
            </c:if>
        </main>
    </div>
</div>
<c:if test="${not empty uploadableIds}">
<div class="modal-overlay" id="uploadModal" aria-hidden="true">
    <div class="modal modal-wide" role="dialog" aria-modal="true" aria-labelledby="uploadModalTitle">
        <h3 id="uploadModalTitle">Upload document</h3>
        <p>For <strong id="uploadItemName"></strong></p>
        <form method="post" enctype="multipart/form-data" id="uploadForm" style="margin-top:16px;"
              data-action-base="${pageContext.request.contextPath}/checklist/items/"
              data-return="/employee/projects/${project.id}">
            <input type="hidden" name="_csrf" value="${csrfToken}">
            <div class="form-group"><label class="form-label" for="uploadTitle">Title</label>
                <input class="form-control" id="uploadTitle" name="title" maxlength="255" placeholder="Defaults to the file name"></div>
            <div class="form-group"><label class="form-label" for="uploadFile">File<span class="req">*</span></label>
                <input class="form-control" type="file" id="uploadFile" name="file" required data-max-bytes="10485760"
                       accept=".pdf,.doc,.docx,.xls,.xlsx,.csv,.txt,.png,.jpg,.jpeg">
                <div class="small muted" style="margin-top:6px;">PDF, Word, Excel, CSV, text, PNG or JPG, max 10 MB</div></div>
            <div class="form-group" id="uploadVersionWrap" hidden><label class="form-label" for="uploadVersionOf">Save as</label>
                <select class="form-select" id="uploadVersionOf" name="versionOf" disabled></select>
                <div class="form-hint">After changes are requested, your upload becomes the next version (v2, v3 ...). Earlier versions stay viewable.</div></div>
            <div class="modal-actions">
                <button type="button" class="btn btn-secondary" data-upload-close="1">Cancel</button>
                <button type="submit" class="btn btn-primary" id="uploadSubmit">Upload</button>
            </div>
        </form>
    </div>
</div>
</c:if>
<c:forEach var="ud" items="${uploadDocs}">
<template id="docopts-${ud.key}" data-default="${empty uploadAuto[ud.key] ? 'new' : uploadAuto[ud.key]}">
    <c:forEach var="d" items="${ud.value}"><option value="${d.id}">v${d.currentVersion + 1} of &ldquo;<c:out value="${d.title}"/>&rdquo;</option></c:forEach>
    <option value="new">A new, separate document</option>
</template>
</c:forEach>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
