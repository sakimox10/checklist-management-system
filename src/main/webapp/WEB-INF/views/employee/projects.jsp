<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="myProjects" value="${projects}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>My Projects | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar"><div class="topbar-left">
            <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/employee/home">My Work</a><span>/</span><span>My Projects</span></div>
            <h1>My Projects</h1><p>Projects whose team you are on.</p></div></header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <div class="card" id="myProjectsCard">
                <c:if test="${not empty myProjects}">
                <div class="lt-bar">
                    <ui:listtools target="#myProjectsCard" placeholder="Search my projects">
                        <jsp:attribute name="filters">
                            <ui:filter name="status" label="Status">
                                <option value="NOT_STARTED">Not Started</option><option value="IN_PROGRESS">In Progress</option><option value="ON_HOLD">On Hold</option>
                                <option value="COMPLETED">Completed</option><option value="CANCELLED">Cancelled</option>
                            </ui:filter>
                        </jsp:attribute>
                    </ui:listtools>
                </div>
                </c:if>
                <%@ include file="/WEB-INF/views/employee/project-table.jspf" %></div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
