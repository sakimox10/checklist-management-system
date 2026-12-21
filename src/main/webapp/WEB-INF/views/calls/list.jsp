<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Client calls | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>${sessionScope.authUser.role.name() == 'ADMIN' ? 'Admin' : 'Manager'}</span><span>/</span><span>Client calls</span></div>
                <h1>Client calls</h1>
                <p>Upload a client call, check the transcript and the AI's requirements draft, then approve it and turn it into a project. Clients never see this page.</p>
            </div>
            <c:if test="${canUpload}">
                <div class="topbar-right"><button type="button" class="btn btn-primary" data-modal-open="callUploadModal">Upload call</button></div>
            </c:if>
        </header>
        <main class="content" ${anyWorking ? 'data-auto-refresh="10"' : ''}>
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <c:if test="${!ai.ready}">
                <div class="alert alert-info ai-banner"><span><strong>AI not set up.</strong> <c:out value="${ai.problem}"/> You can still upload calls and write drafts yourself. Setup steps are in the README under "AI setup".</span></div>
            </c:if>
            <div class="card">
                <div class="card-header"><div><h3>Calls</h3><p>${sessionScope.authUser.role.name() == 'ADMIN' ? 'Every client call (view only).' : 'Calls you uploaded and calls on projects you manage.'}</p></div></div>
                <c:choose>
                    <c:when test="${empty calls}">
                        <div class="empty-state"><h4>No calls yet</h4><p>${canUpload ? 'Press Upload call to add your first client call.' : 'Calls managers upload will appear here.'}</p></div>
                    </c:when>
                    <c:otherwise>
                        <div class="lt-bar">
                            <ui:listtools target="#callsTable" placeholder="Search calls" nameLabel="Call">
                                <jsp:attribute name="filters">
                                    <ui:filter name="status" label="Status">
                                        <option value="WAITING">Waiting for AI</option>
                                        <option value="TRANSCRIBING">Transcribing</option>
                                        <option value="DRAFTING">Writing draft</option>
                                        <option value="DRAFT_READY">Draft ready</option>
                                        <option value="APPROVED">Approved</option>
                                        <option value="FAILED">Failed</option>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                        </div>
                        <div class="table-wrap" id="callsTable"><table>
                            <thead><tr><th>Call</th><th>Client</th><th>Call date</th><th>Project</th><th>Status</th><th></th></tr></thead>
                            <tbody>
                            <c:forEach var="cl" items="${calls}">
                                <tr data-lt-name="${fn:escapeXml(cl.title)} ${fn:escapeXml(cl.clientName)}" data-lt-date="${cl.callDate}" data-lt-status="${cl.status}">
                                    <td><c:out value="${cl.title}"/><c:if test="${sessionScope.authUser.role.name() == 'ADMIN'}"><div class="small muted">Manager: <c:out value="${cl.managerName}"/></div></c:if></td>
                                    <td><c:out value="${cl.clientName}"/></td>
                                    <td class="nowrap"><c:out value="${cl.callDateText}"/></td>
                                    <td><c:choose><c:when test="${empty cl.projectId}"><span class="muted">None yet</span></c:when>
                                        <c:otherwise><a class="table-link" href="${ctx}/manager/projects/${cl.projectId}"><c:out value="${cl.projectCode}"/></a><div class="small muted"><c:out value="${cl.projectName}"/></div></c:otherwise></c:choose></td>
                                    <td><span class="badge ${cl.status.badge}"><c:out value="${cl.status.label}"/></span></td>
                                    <td><a class="btn ${cl.status.name() == 'DRAFT_READY' && sessionScope.authUser.role.name() == 'MANAGER' ? 'btn-primary' : 'btn-secondary'} btn-sm" href="${ctx}/calls/${cl.id}">${cl.status.name() == 'DRAFT_READY' && sessionScope.authUser.role.name() == 'MANAGER' ? 'Review' : 'Open'}</a></td>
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
<c:if test="${canUpload}"><%@ include file="/WEB-INF/views/calls/upload-modal.jspf" %></c:if>
<script src="${ctx}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
