<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>Audit Logs | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><span>Account</span><span>/</span><span>Audit Logs</span></div>
                <h1>Audit Logs</h1>
                <p>${scoped ? 'A read-only record of your own actions and of activity on the projects you manage.' : 'A read-only record of important actions across the whole system.'}</p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>Audit records</h3>
                        <p>Newest first. Records cannot be edited or deleted.</p>
                    </div>
                    <div class="muted small">${total} record(s)</div>
                </div>
                <div class="filter-bar">
                    <form method="get" action="${pageContext.request.contextPath}/audit-logs">
                        <div class="filter-grid">
                            <div class="filter-group">
                                <label for="q">Search</label>
                                <input class="form-control" type="text" id="q" name="q" placeholder="User, action or project..." value="<c:out value='${q}'/>">
                            </div>
                            <div class="filter-group">
                                <label for="module">Module</label>
                                <select class="form-select" id="module" name="module">
                                    <option value="">All modules</option>
                                    <c:forEach var="m" items="${modules}">
                                        <option value="<c:out value='${m}'/>" ${moduleFilter == m ? 'selected' : ''}><c:out value="${fn:replace(m, '_', ' ')}"/></option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="actor">User</label>
                                <select class="form-select" id="actor" name="actor">
                                    <option value="">All users</option>
                                    <c:forEach var="a" items="${actors}">
                                        <option value="${a[0]}" ${actorFilter == a[0] ? 'selected' : ''}><c:out value="${a[1]}"/></option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="role">Role</label>
                                <select class="form-select" id="role" name="role">
                                    <option value="">All roles</option>
                                    <option value="ADMIN" ${roleFilter == 'ADMIN' ? 'selected' : ''}>Admin</option>
                                    <option value="MANAGER" ${roleFilter == 'MANAGER' ? 'selected' : ''}>Manager</option>
                                    <option value="EMPLOYEE" ${roleFilter == 'EMPLOYEE' ? 'selected' : ''}>Employee</option>
                                    <option value="CLIENT" ${roleFilter == 'CLIENT' ? 'selected' : ''}>Client</option>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="action">Action</label>
                                <select class="form-select" id="action" name="action">
                                    <option value="">All actions</option>
                                    <c:forEach var="ac" items="${actions}">
                                        <option value="<c:out value='${ac}'/>" ${actionFilter == ac ? 'selected' : ''}><c:out value="${fn:replace(ac, '_', ' ')}"/></option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="filter-group">
                                <label for="from">From</label>
                                <input class="form-control" type="date" id="from" name="from" value="${fromFilter}">
                            </div>
                            <div class="filter-group">
                                <label for="to">To</label>
                                <input class="form-control" type="date" id="to" name="to" value="${toFilter}">
                            </div>
                            <div class="filter-actions">
                                <button type="submit" class="btn btn-primary btn-sm">Apply</button>
                                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/audit-logs">Clear</a>
                            </div>
                        </div>
                    </form>
                </div>
                <div class="card-body compact">
                    <c:choose>
                        <c:when test="${empty rows}">
                            <div class="empty-state">
                                <h4>No audit records found</h4>
                                <p>Try different filters. New actions are recorded as they happen.</p>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                    <tr>
                                        <th>Date &amp; time</th>
                                        <th>User</th>
                                        <th>Action</th>
                                        <th>Module</th>
                                        <th>Record</th>
                                        <th>Previous value</th>
                                        <th>New value</th>
                                        <th>Reason</th>
                                        <th>Result</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    <c:forEach var="r" items="${rows}">
                                        <tr>
                                            <td style="white-space:nowrap;"><c:out value="${r.createdAtText}"/></td>
                                            <td>
                                                <div><c:out value="${empty r.actorName ? 'System' : r.actorName}"/></div>
                                                <div class="small muted">
                                                    <c:if test="${not empty r.actorUserId}">User #<c:out value="${r.actorUserId}"/></c:if>
                                                    <c:if test="${not empty r.actorRole}"> &middot; <c:out value="${r.roleLabel}"/></c:if>
                                                </div>
                                            </td>
                                            <td><c:out value="${r.actionLabel}"/>
                                                <c:if test="${not empty r.details}"><div class="small muted"><c:out value="${r.details}"/></div></c:if></td>
                                            <td><c:out value="${r.moduleLabel}"/></td>
                                            <td style="white-space:nowrap;">
                                                <c:if test="${not empty r.recordType}"><c:out value="${r.recordType}"/> #<c:out value="${r.recordId}"/></c:if>
                                                <c:if test="${not empty r.projectCode}"><div class="small muted">Project <c:out value="${r.projectCode}"/></div></c:if>
                                            </td>
                                            <td><div class="audit-value"><c:out value="${empty r.previousValue ? '—' : r.previousValue}"/></div></td>
                                            <td><div class="audit-value"><c:out value="${empty r.newValue ? '—' : r.newValue}"/></div></td>
                                            <td><div class="audit-value"><c:out value="${empty r.reason ? '—' : r.reason}"/></div></td>
                                            <td><span class="badge ${r.result == 'SUCCESS' ? 'badge-success' : 'badge-failed'}"><c:out value="${r.result == 'SUCCESS' ? 'Success' : 'Failed'}"/></span></td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="table-meta">
                    <span>Showing ${fromRow}–${toRow} of ${total} records</span>
                    <c:if test="${pages > 1}">
                        <nav class="pagination" aria-label="Audit log pages">
                            <c:choose>
                                <c:when test="${page > 1}"><a href="${pageContext.request.contextPath}/audit-logs?page=${page - 1}${fn:escapeXml(query)}">Previous</a></c:when>
                                <c:otherwise><span class="disabled">Previous</span></c:otherwise>
                            </c:choose>
                            <c:forEach var="n" items="${pageNumbers}">
                                <c:choose>
                                    <c:when test="${n == page}"><span class="current" aria-current="page">${n}</span></c:when>
                                    <c:otherwise><a href="${pageContext.request.contextPath}/audit-logs?page=${n}${fn:escapeXml(query)}">${n}</a></c:otherwise>
                                </c:choose>
                            </c:forEach>
                            <c:choose>
                                <c:when test="${page < pages}"><a href="${pageContext.request.contextPath}/audit-logs?page=${page + 1}${fn:escapeXml(query)}">Next</a></c:when>
                                <c:otherwise><span class="disabled">Next</span></c:otherwise>
                            </c:choose>
                        </nav>
                    </c:if>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
