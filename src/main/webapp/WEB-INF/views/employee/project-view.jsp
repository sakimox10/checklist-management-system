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
        <header class="topbar"><div class="topbar-left">
            <div class="page-breadcrumb"><a href="${pageContext.request.contextPath}/employee/home">My Work</a><span>/</span><a href="${pageContext.request.contextPath}/employee/projects">My Projects</a><span>/</span><span><c:out value="${project.projectCode}"/></span></div>
            <h1><c:out value="${project.projectName}"/></h1>
            <p><c:out value="${project.projectCode}"/> &middot; Manager <c:out value="${project.managerName}"/> &middot; Deadline <c:out value="${project.deadline}"/></p></div></header>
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
            <div class="card">
                <div class="card-header"><h3>Checklist</h3></div>
                <c:set var="rows" value="${checklistItems}"/><c:set var="emptyText" value="This project has no checklist items yet."/><c:set var="showClaim" value="${true}"/><c:set var="showProject" value="${false}"/>
                <c:set var="claimReturn" value="/employee/projects/${project.id}"/>
                <%@ include file="/WEB-INF/views/employee/item-table.jspf" %>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
