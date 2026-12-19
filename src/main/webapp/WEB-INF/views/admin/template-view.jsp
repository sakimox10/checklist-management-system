<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="tb" value="${ctx}/admin/templates/${template.id}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title><c:out value="${template.name}"/> | Checklist Templates</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${ctx}/admin/dashboard">Admin</a><span>/</span><a href="${ctx}/admin/templates">Checklist Templates</a><span>/</span><span>Template</span></div>
                <h1><c:out value="${template.name}"/></h1>
                <p><c:out value="${empty template.category ? 'No category' : template.category}"/> &middot; <span class="badge ${template.active ? 'badge-active' : 'badge-inactive'}">${template.active ? 'Active' : 'Inactive'}</span></p>
            </div>
            <div class="topbar-right">
                <c:choose>
                    <c:when test="${template.active}">
                        <button type="button" class="btn btn-danger" data-reason-open="${tb}/deactivate"
                                data-reason-title="Deactivate this template?"
                                data-reason-message="It won't be offered for new projects. Projects that already use it keep their checklist."
                                data-reason-confirm="Deactivate template">Deactivate template</button>
                    </c:when>
                    <c:otherwise>
                        <form method="post" action="${tb}/activate"><input type="hidden" name="_csrf" value="${csrfToken}">
                            <button class="btn btn-primary" type="submit">Activate template</button></form>
                    </c:otherwise>
                </c:choose>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <c:if test="${!template.active && not empty template.deactivationReason}">
                <div class="alert alert-warning deactivation-note" data-template-reason style="margin-bottom:20px;">
                    <span><strong>Deactivated</strong> <c:out value="${template.deactivatedAtText}"/><c:if test="${not empty template.deactivatedByName}"> by <c:out value="${template.deactivatedByName}"/></c:if>. Reason: <c:out value="${template.deactivationReason}"/></span>
                </div>
            </c:if>
            <details class="card add-item" style="margin-bottom:20px; padding:16px 22px;">
                <summary class="btn btn-secondary btn-sm">Edit name and description</summary>
                <form method="post" action="${tb}/edit" style="margin-top:14px;">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <div class="form-row">
                        <div class="form-group"><label class="form-label" for="tName">Name<span class="req">*</span></label><input class="form-control" id="tName" name="name" maxlength="150" required value="<c:out value='${template.name}'/>"></div>
                        <div class="form-group"><label class="form-label" for="tCat">Category</label><input class="form-control" id="tCat" name="category" maxlength="100" value="<c:out value='${template.category}'/>"></div>
                    </div>
                    <div class="form-group"><label class="form-label" for="tDesc">Description</label><textarea class="form-control" id="tDesc" name="description"><c:out value="${template.description}"/></textarea></div>
                    <button class="btn btn-primary btn-sm" type="submit">Save changes</button>
                </form>
            </details>
            <c:if test="${not empty template.description}"><p class="muted"><c:out value="${template.description}"/></p></c:if>

            <c:forEach var="s" items="${template.sections}">
                <div class="card" style="margin-bottom:18px;">
                    <div class="card-header">
                        <h3><c:out value="${s.name}"/></h3>
                        <div class="flex items-center gap-8 wrap">
                            <form method="post" action="${tb}/sections/${s.id}/move-up" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn-icon" type="submit" aria-label="Move section up">&uarr;</button></form>
                            <form method="post" action="${tb}/sections/${s.id}/move-down" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn-icon" type="submit" aria-label="Move section down">&darr;</button></form>
                            <form method="post" action="${tb}/sections/${s.id}/rename" class="flex items-center gap-8"><input type="hidden" name="_csrf" value="${csrfToken}">
                                <input class="form-control" name="name" aria-label="Section name" value="<c:out value='${s.name}'/>" style="width:auto; min-height:34px; padding:6px 10px;"><button class="btn btn-secondary btn-sm" type="submit">Rename</button></form>
                        </div>
                    </div>
                    <c:choose>
                        <c:when test="${empty s.items}"><div class="empty-state"><p>No steps in this section yet.</p></div></c:when>
                        <c:otherwise>
                        <div class="table-wrap"><table>
                            <thead><tr><th>Step</th><th>Priority</th><th>Evidence</th><th>Status</th><th>Actions</th></tr></thead>
                            <tbody>
                            <c:forEach var="it" items="${s.items}">
                                <tr class="${it.active ? '' : 'muted'}">
                                    <td><c:out value="${it.title}"/><c:if test="${not empty it.description}"><div class="small muted"><c:out value="${it.description}"/></div></c:if>
                                        <c:if test="${!it.active && not empty it.deactivationReason}"><div class="small step-reason" data-step-reason>Deactivated <c:out value="${it.deactivatedAtText}"/><c:if test="${not empty it.deactivatedByName}"> by <c:out value="${it.deactivatedByName}"/></c:if>: <c:out value="${it.deactivationReason}"/></div></c:if>
                                        <details class="add-item" style="margin-top:6px;"><summary class="small" style="cursor:pointer; color:var(--navy);">Edit step</summary>
                                        <form method="post" action="${tb}/items/${it.id}/edit" style="margin-top:10px;">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <div class="form-row">
                                                <div class="form-group"><label class="form-label">Title</label><input class="form-control" name="title" maxlength="255" required value="<c:out value='${it.title}'/>"></div>
                                                <div class="form-group"><label class="form-label">Section</label><select class="form-select" name="sectionId">
                                                    <c:forEach var="s2" items="${template.sections}"><option value="${s2.id}" ${s2.id == it.sectionId ? 'selected' : ''}><c:out value="${s2.name}"/></option></c:forEach></select></div>
                                            </div>
                                            <div class="form-group"><label class="form-label">Description</label><textarea class="form-control" name="description" style="min-height:70px;"><c:out value="${it.description}"/></textarea></div>
                                            <div class="form-row">
                                                <div class="form-group"><label class="form-label">Priority</label><select class="form-select" name="priority">
                                                    <c:forEach var="pr" items="LOW,MEDIUM,HIGH,CRITICAL"><option value="${pr}" ${it.priority.name() == pr ? 'selected' : ''}>${fn:substring(pr,0,1)}${fn:toLowerCase(fn:substring(pr,1,20))}</option></c:forEach></select></div>
                                                <div class="form-group"><label class="form-label">Evidence notes</label><input class="form-control" name="evidenceNotes" maxlength="500" value="<c:out value='${it.evidenceNotes}'/>"></div>
                                            </div>
                                            <div class="form-group"><label><input type="checkbox" name="evidenceRequired" ${it.evidenceRequired ? 'checked' : ''}> Evidence required</label></div>
                                            <button class="btn btn-primary btn-sm" type="submit">Save step</button>
                                        </form></details></td>
                                    <td><span class="badge badge-${fn:toLowerCase(it.priority.name())}"><c:out value="${it.priority.label}"/></span></td>
                                    <td>${it.evidenceRequired ? 'Required' : 'Optional'}</td>
                                    <td><span class="badge ${it.active ? 'badge-active' : 'badge-inactive'}">${it.active ? 'Active' : 'Inactive'}</span></td>
                                    <td class="nowrap">
                                        <form method="post" action="${tb}/items/${it.id}/move-up" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn-icon" type="submit" aria-label="Move step up">&uarr;</button></form>
                                        <form method="post" action="${tb}/items/${it.id}/move-down" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn-icon" type="submit" aria-label="Move step down">&darr;</button></form>
                                        <c:choose>
                                            <c:when test="${it.active}"><button type="button" class="btn btn-secondary btn-sm" data-reason-open="${tb}/items/${it.id}/deactivate"
                                                data-reason-title="Deactivate this step?" data-reason-message="It won't be copied to new projects. Projects that already have it keep it."
                                                data-reason-confirm="Deactivate step">Deactivate</button></c:when>
                                            <c:otherwise><form method="post" action="${tb}/items/${it.id}/activate" style="display:inline;"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-secondary btn-sm" type="submit">Activate</button></form></c:otherwise>
                                        </c:choose>
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table></div>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:forEach>

            <div class="two-col">
                <div class="card" style="padding:18px 22px;">
                    <h3 style="margin-top:0;">Add a step</h3>
                    <c:choose>
                        <c:when test="${empty template.sections}"><p class="muted small">Add a section first.</p></c:when>
                        <c:otherwise>
                        <form method="post" action="${tb}/items">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <div class="form-row">
                                <div class="form-group"><label class="form-label" for="nTitle">Title<span class="req">*</span></label><input class="form-control" id="nTitle" name="title" maxlength="255" required></div>
                                <div class="form-group"><label class="form-label" for="nSection">Section</label><select class="form-select" id="nSection" name="sectionId">
                                    <c:forEach var="s" items="${template.sections}"><option value="${s.id}"><c:out value="${s.name}"/></option></c:forEach></select></div>
                            </div>
                            <div class="form-group"><label class="form-label" for="nDesc">Description</label><textarea class="form-control" id="nDesc" name="description" style="min-height:70px;"></textarea></div>
                            <div class="form-row">
                                <div class="form-group"><label class="form-label" for="nPr">Priority</label><select class="form-select" id="nPr" name="priority"><option value="LOW">Low</option><option value="MEDIUM" selected>Medium</option><option value="HIGH">High</option><option value="CRITICAL">Critical</option></select></div>
                                <div class="form-group"><label class="form-label" for="nNotes">Evidence notes</label><input class="form-control" id="nNotes" name="evidenceNotes" maxlength="500"></div>
                            </div>
                            <div class="form-group"><label><input type="checkbox" name="evidenceRequired"> Evidence required</label></div>
                            <button class="btn btn-primary btn-sm" type="submit">Add step</button>
                        </form>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div class="card" style="padding:18px 22px;">
                    <h3 style="margin-top:0;">Add a section</h3>
                    <form method="post" action="${tb}/sections">
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <div class="form-group"><label class="form-label" for="sName">Section name<span class="req">*</span></label><input class="form-control" id="sName" name="name" maxlength="150" required></div>
                        <button class="btn btn-secondary btn-sm" type="submit">Add section</button>
                    </form>
                </div>
            </div>
            <div style="margin-top:18px;"><a class="btn btn-secondary" href="${ctx}/admin/templates">Back to templates</a></div>
        </main>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/reason-modal.jspf" %>
<script src="${ctx}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
