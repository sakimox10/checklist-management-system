<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>My Work | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Employee</span><span>/</span><span>My Work</span></div>
                <h1>Welcome, <c:out value="${sessionScope.authUser.fullName}"/></h1>
                <p>Employee ID <strong><c:out value="${empty sessionScope.authUser.employeeId ? 'not set' : sessionScope.authUser.employeeId}"/></strong>
                    &middot; <c:out value="${sessionScope.authUser.department}"/></p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="stats-grid">
                <div class="stat-card"><div class="stat-top"><span class="stat-label">Assigned to me</span></div><div class="stat-value">${fn:length(assigned)}</div><div class="stat-note">not started yet</div></div>
                <div class="stat-card"><div class="stat-top"><span class="stat-label">In progress</span></div><div class="stat-value">${fn:length(inProgress)}</div><div class="stat-note">being worked on</div></div>
                <div class="stat-card"><div class="stat-top"><span class="stat-label">Changes requested</span></div><div class="stat-value">${fn:length(changesRequested)}</div><div class="stat-note">sent back by a reviewer</div></div>
                <div class="stat-card"><div class="stat-top"><span class="stat-label">Waiting for review</span></div><div class="stat-value">${fn:length(submitted)}</div><div class="stat-note">submitted</div></div>
                <div class="stat-card"><div class="stat-top"><span class="stat-label">Available</span></div><div class="stat-value">${fn:length(available)}</div><div class="stat-note">open items you can pick up</div></div>
            </div>

            <c:set var="skipProjectRows" value="${true}"/>
            <div class="detail-card" data-tabs data-initial-tab="work" id="myWork">
                <div class="lt-bar">
                    <ui:listtools target="#myWork" placeholder="Search my work" nameLabel="Title">
                        <jsp:attribute name="filters">
                            <ui:filter name="status" label="Status">
                                <option value="ASSIGNED">Assigned</option><option value="IN_PROGRESS">In Progress</option><option value="CHANGES_REQUESTED">Changes Requested</option>
                                <option value="SUBMITTED">Submitted</option><option value="UNDER_REVIEW">Under Review</option><option value="APPROVED">Approved</option>
                                <option value="COMPLETED">Completed</option><option value="OPEN">Open</option>
                            </ui:filter>
                            <ui:filter name="project" label="Project">
                                <c:forEach var="mp" items="${myProjects}"><option value="${mp.project.id}"><c:out value="${mp.project.projectCode}"/> &middot; <c:out value="${mp.project.projectName}"/></option></c:forEach>
                            </ui:filter>
                            <ui:filter name="due" label="Due">
                                <option value="overdue">Overdue</option><option value="week">Next 7 days</option><option value="later">Later</option><option value="none">No due date</option>
                            </ui:filter>
                        </jsp:attribute>
                    </ui:listtools>
                </div>
                <div class="tabs">
                    <button type="button" class="tab-btn active" data-tab="work">My Assigned Work (${fn:length(working)})</button>
                    <button type="button" class="tab-btn" data-tab="available">Available (${fn:length(available)})</button>
                    <button type="button" class="tab-btn" data-tab="changes">Changes Requested (${fn:length(changesRequested)})</button>
                    <button type="button" class="tab-btn" data-tab="submitted">Submitted (${fn:length(submitted)})</button>
                    <button type="button" class="tab-btn" data-tab="done">Approved / Completed (${fn:length(completed)})</button>
                    <button type="button" class="tab-btn" data-tab="deadlines">Deadlines (${fn:length(deadlines)})</button>
                    <button type="button" class="tab-btn" data-tab="projects">My Projects (${fn:length(myProjects)})</button>
                </div>
                <div class="tab-panel active" data-tab-panel="work">
                    <c:set var="rows" value="${working}"/><c:set var="emptyText" value="Nothing assigned to you right now."/><c:set var="showClaim" value="${false}"/><c:set var="showProject" value="${true}"/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="available" id="available">
                    <p class="small muted" style="margin-top:0;">Open items on your projects that nobody has taken yet. Only one person can pick up each item.</p>
                    <c:set var="rows" value="${available}"/><c:set var="emptyText" value="No open items on your projects."/><c:set var="showClaim" value="${true}"/><c:set var="claimReturn" value="/employee/home#available"/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="changes">
                    <c:set var="rows" value="${changesRequested}"/><c:set var="emptyText" value="No items were sent back to you."/><c:set var="showClaim" value="${false}"/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="submitted">
                    <c:set var="rows" value="${submitted}"/><c:set var="emptyText" value="Nothing is waiting for review."/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="done">
                    <c:set var="rows" value="${completed}"/><c:set var="emptyText" value="No approved or completed items yet."/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="deadlines">
                    <p class="small muted" style="margin-top:0;">Your open items that are overdue or due in the next 7 days.</p>
                    <c:set var="rows" value="${deadlines}"/><c:set var="emptyText" value="No deadlines in the next 7 days."/>
                    <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
                </div>
                <div class="tab-panel" data-tab-panel="projects">
                    <%@ include file="/WEB-INF/views/employee/project-table.jspf" %>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${ctx}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
