<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Checklist Templates | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${ctx}/admin/dashboard">Admin</a><span>/</span><span>Checklist Templates</span></div>
                <h1>Checklist Templates</h1>
                <p>Reusable sections and steps that managers can apply to projects.</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <details class="card add-item" style="margin-bottom:20px; padding:16px 22px;">
                <summary class="btn btn-primary btn-sm">New template</summary>
                <form method="post" action="${ctx}/admin/templates" style="margin-top:14px;">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <div class="form-row">
                        <div class="form-group"><label class="form-label" for="tName">Name<span class="req">*</span></label><input class="form-control" id="tName" name="name" maxlength="150" required></div>
                        <div class="form-group"><label class="form-label" for="tCat">Category</label><input class="form-control" id="tCat" name="category" maxlength="100" placeholder="For example Computer System Validation"></div>
                    </div>
                    <div class="form-group"><label class="form-label" for="tDesc">Description</label><textarea class="form-control" id="tDesc" name="description"></textarea></div>
                    <button class="btn btn-primary btn-sm" type="submit">Create template</button>
                </form>
            </details>
            <div class="card">
                <div class="card-header"><div><h3>All templates</h3></div><div class="muted small">${fn:length(templates)} template(s)</div></div>
                <div class="filter-bar">
                    <form method="get" action="${ctx}/admin/templates"><div class="filter-grid">
                        <div class="filter-group"><label for="q">Search</label><input class="form-control" id="q" name="q" value="<c:out value='${q}'/>" placeholder="Name or category"></div>
                        <div class="filter-group"><label for="status">Status</label><select class="form-select" id="status" name="status">
                            <option value="">All</option><option value="active" ${statusFilter == 'active' ? 'selected' : ''}>Active</option><option value="inactive" ${statusFilter == 'inactive' ? 'selected' : ''}>Inactive</option></select></div>
                        <div class="filter-group" style="align-self:end;"><button class="btn btn-secondary" type="submit">Filter</button></div>
                    </div></form>
                </div>
                <c:choose>
                    <c:when test="${empty templates}"><div class="empty-state"><h4>No templates found</h4><p>Create a template to give managers a ready-made checklist.</p></div></c:when>
                    <c:otherwise>
                        <div class="table-wrap"><table>
                            <thead><tr><th>Template</th><th>Category</th><th>Sections</th><th>Active steps</th><th>Status</th><th>Last updated</th></tr></thead>
                            <tbody>
                            <c:forEach var="t" items="${templates}">
                                <tr>
                                    <td><a href="${ctx}/admin/templates/${t.id}"><c:out value="${t.name}"/></a></td>
                                    <td><c:out value="${empty t.category ? '—' : t.category}"/></td>
                                    <td>${t.sectionCount}</td><td>${t.itemCount}</td>
                                    <td><span class="badge ${t.active ? 'badge-active' : 'badge-inactive'}">${t.active ? 'Active' : 'Inactive'}</span></td>
                                    <td><c:out value="${t.updatedAtText}"/></td>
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
