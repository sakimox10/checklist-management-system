<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Setup needed | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="login-panel" style="min-height:100vh;">
    <div class="login-card" style="max-width:640px;">
        <div class="brand-icon" style="margin:0 0 18px; background:#fbf5ea; color:#a06a24; border-color:#ecdcbc;">!</div>
        <c:choose>
            <c:when test="${!schemaStatus.dbReachable}">
                <h2 style="margin:0 0 10px; color:var(--navy);">The app can't reach the database</h2>
                <p><c:out value="${schemaStatus.dbProblem}"/></p>
                <p class="muted">Check <code>src/main/resources/db.properties</code> (it is not in the zip or in git: on a new computer copy <code>db.properties.example</code> to <code>db.properties</code> and put your MySQL password in it), make sure MySQL is running, then rebuild with <code>./run.sh</code>.</p>
            </c:when>
            <c:otherwise>
                <h2 style="margin:0 0 10px; color:var(--navy);">Database upgrade needed</h2>
                <p>This version needs the database migrations below, which only add new tables and keep all existing data. Missing:</p>
                <ul class="small"><c:forEach var="m" items="${schemaStatus.missing}"><li><c:out value="${m}"/></li></c:forEach></ul>
                <p>Back up first (see CHANGES.md), then run from the project folder:</p>
                <pre style="white-space:pre-wrap; background:var(--lavender-pale); padding:10px; border-radius:8px;">mysql -u root -p &lt; database/migration_v2_checklist_platform.sql
mysql -u root -p &lt; database/migration_v3_workflow_updates.sql
mysql -u root -p &lt; database/migration_v4_fixes.sql
mysql -u root -p &lt; database/migration_v5_settings_emails_calls.sql</pre>
                <p class="muted small">All of them are safe to run again. One you already ran changes nothing the second time.</p>
                <p class="muted">No restart is needed: reload this page a few seconds after the migration finishes. Do not run schema.sql on an existing database.</p>
            </c:otherwise>
        </c:choose>
        <a class="btn btn-primary" href="${pageContext.request.contextPath}/login">Try again</a>
    </div>
</div>
</body>
</html>
