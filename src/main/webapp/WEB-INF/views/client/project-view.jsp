<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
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
                            <div class="detail-item"><div class="detail-label">Start date</div><div class="detail-value"><c:out value="${project.startDate}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Expected completion</div><div class="detail-value"><c:out value="${project.expectedCompletionDate}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Deadline</div><div class="detail-value"><c:out value="${project.deadline}"/></div></div>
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
                            <p style="margin:0;color:#5a6a7a;font-size:13px;">For questions about this project, please contact your compliance/quality representative.</p>
                        </div>
                    </div>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
