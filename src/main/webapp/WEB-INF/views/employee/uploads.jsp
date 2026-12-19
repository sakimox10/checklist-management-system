<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>My Uploads | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar"><div class="topbar-left">
            <div class="page-breadcrumb"><a href="${ctx}/employee/home">My Work</a><span>/</span><span>My Uploads</span></div>
            <h1>My Uploads</h1><p>Every document version you have uploaded.</p></div></header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card">
                <c:choose>
                    <c:when test="${empty uploads}"><div class="empty-state"><h4>No uploads yet</h4><p>Documents you add to checklist items will be listed here.</p></div></c:when>
                    <c:otherwise>
                        <div class="lt-bar">
                            <ui:listtools target="#uploadsTable" placeholder="Search my uploads" nameLabel="Document">
                                <jsp:attribute name="filters">
                                    <ui:filter name="project" label="Project">
                                        <c:forEach var="up" items="${uploadProjects}"><option value="${up.key}"><c:out value="${up.value}"/></option></c:forEach>
                                    </ui:filter>
                                    <ui:filter name="version" label="Version">
                                        <option value="latest">Latest only</option><option value="older">Older versions</option>
                                    </ui:filter>
                                </jsp:attribute>
                            </ui:listtools>
                        </div>
                        <div class="table-wrap" id="uploadsTable"><table>
                            <thead><tr><th>Document</th><th>Version</th><th>Checklist item</th><th>Project</th><th>Size</th><th>Uploaded</th><th></th></tr></thead>
                            <tbody>
                            <c:forEach var="v" items="${uploads}">
                                <tr data-lt-name="${fn:escapeXml(v.documentTitle)}" data-lt-date="${v.uploadedAt}" data-lt-project="${v.projectId}" data-lt-version="${v.versionNo == v.currentVersion ? 'latest' : 'older'}"><td><c:out value="${v.documentTitle}"/><div class="small muted"><c:out value="${v.originalName}"/></div></td>
                                    <td>v${v.versionNo}<c:if test="${v.versionNo == v.currentVersion}"> <span class="small muted">(latest)</span></c:if></td>
                                    <td><a href="${ctx}/checklist/items/${v.itemId}"><c:out value="${v.itemTitle}"/></a></td>
                                    <td><c:out value="${v.projectCode}"/></td><td><c:out value="${v.sizeText}"/></td><td><c:out value="${v.uploadedAtText}"/></td>
                                    <td><a class="btn btn-secondary btn-sm" href="${ctx}/checklist/documents/${v.documentId}/download?v=${v.versionNo}">Download</a></td></tr>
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
