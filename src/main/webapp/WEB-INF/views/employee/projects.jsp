<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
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
            <div class="card"><%@ include file="/WEB-INF/views/employee/project-table.jspf" %></div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
