<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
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
            </div>
            <div class="card">
                <c:choose>
                    <c:when test="${empty queue}"><div class="empty-state"><h4>Nothing to review</h4><p>Submitted checklist items will appear here.</p></div></c:when>
                    <c:otherwise>
                        <div class="table-wrap"><table>
                            <thead><tr><th>Item</th><th>Project</th><th>Submitted by</th><th>Submitted</th><th>Evidence</th><th>Status</th><th></th></tr></thead>
                            <tbody>
                            <c:forEach var="it" items="${queue}">
                                <tr>
                                    <td><div class="small muted"><c:out value="${it.section}"/></div><c:out value="${it.title}"/></td>
                                    <td><a class="table-link" href="${ctx}/manager/projects/${it.projectId}"><c:out value="${it.projectCode}"/></a><div class="small muted"><c:out value="${it.projectName}"/></div></td>
                                    <td><c:out value="${empty it.assignedToName ? '-' : it.assignedToName}"/></td>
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
        </main>
    </div>
</div>
<script src="${ctx}/assets/js/app.js"></script>
</body>
</html>
