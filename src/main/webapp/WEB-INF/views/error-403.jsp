<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Access denied | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="login-panel" style="min-height:100vh;">
    <div class="login-card" style="max-width:560px; text-align:center;">
        <div class="brand-icon" style="margin:0 auto 18px; background:#fbf1f1; color:#a44a4a; border-color:#efcdcd;">!</div>
        <h2 style="margin:0 0 10px; color:var(--navy);">Access denied</h2>
        <p class="muted" style="margin:0 0 22px;"><c:out value="${not empty errorMessage ? errorMessage : 'You do not have permission to access this resource.'}"/></p>
        <div style="display:flex; gap:10px; justify-content:center;">
            <a class="btn btn-secondary" href="javascript:history.back()">Go back</a>
            <a class="btn btn-primary" href="${pageContext.request.contextPath}/login">Home</a>
        </div>
    </div>
</div>
</body>
</html>
