<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Something went wrong | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="login-panel" style="min-height:100vh;">
    <div class="login-card" style="max-width:560px; text-align:center;">
        <div class="brand-icon" style="margin:0 auto 18px; background:#fbf5ea; color:#a06a24; border-color:#ecdcbc;">!</div>
        <h2 style="margin:0 0 10px; color:var(--navy);">Something went wrong</h2>
        <p class="muted" style="margin:0 0 22px;">We couldn't complete your request. Please try again, or contact your administrator if the issue continues.</p>
        <a class="btn btn-primary" href="${pageContext.request.contextPath}/login">Go to sign in</a>
    </div>
</div>
</body>
</html>
