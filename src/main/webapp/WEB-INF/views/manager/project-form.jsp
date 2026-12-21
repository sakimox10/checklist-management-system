<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>${mode == 'edit' ? 'Edit Project' : 'Create Project'} | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb">
                    <a href="${pageContext.request.contextPath}/manager/dashboard">Manager</a><span>/</span>
                    <a href="${pageContext.request.contextPath}/manager/projects">Project Management</a><span>/</span>
                    <span>${mode == 'edit' ? 'Edit Project' : 'Create New Project'}</span>
                </div>
                <h1>${mode == 'edit' ? 'Edit Project' : 'Create New Project'}</h1>
                <p>${mode == 'edit' ? 'Update project details, timeline, and ownership.' : 'Set up a new compliance project with client and timeline details.'}</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects${mode == 'edit' ? '/' : ''}${mode == 'edit' ? projectId : ''}">Cancel</a>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card" style="max-width: 1040px;">
                <div class="card-header">
                    <div>
                        <h3>${mode == 'edit' ? 'Project details' : 'New project'}</h3>
                        <p>Fields marked with <span style="color:#b45454;">*</span> are required. The project ID is generated automatically.</p>
                    </div>
                    <c:if test="${mode != 'edit'}">
                        <div class="badge badge-not_started">Draft ID: <c:out value="${generatedCode}"/></div>
                    </c:if>
                    <c:if test="${mode == 'edit'}">
                        <div class="badge badge-in_progress"><c:out value="${projectCode}"/></div>
                    </c:if>
                </div>
                <div class="card-body">
                    <c:if test="${not empty fromCall}">
                        <div class="alert alert-info" style="margin-bottom:18px;"><span>Filled in from the approved call <strong><c:out value="${fromCall.title}"/></strong>. Check every field, add the dates, then pick the team below. The call's requirements are added to the new project.</span></div>
                    </c:if>
                    <form method="post" action="${formAction}" data-loading data-validate novalidate>
                        <input type="hidden" name="_csrf" value="${csrfToken}">
                        <c:if test="${not empty fromCall}"><input type="hidden" name="fromCall" value="${fromCall.id}"></c:if>

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">1</span> Project information</div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="projectName">Project name <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="projectName" name="projectName" value="<c:out value='${form.projectName}'/>" required data-required placeholder="e.g. Vendor Qualification Program">
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="projectCategory">Project category <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="projectCategory" name="projectCategory" value="<c:out value='${form.projectCategory}'/>" required data-required placeholder="e.g. Supplier Quality">
                                    <div class="field-error"></div>
                                </div>
                            </div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="projectCodeDisplay">Project ID</label>
                                    <input class="form-control" type="text" id="projectCodeDisplay" value="<c:out value='${mode == "edit" ? projectCode : generatedCode}'/>" disabled>
                                    <div class="form-hint">Automatically assigned and cannot be changed.</div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="clientName">Client / Company name <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="clientName" name="clientName" value="<c:out value='${form.clientName}'/>" required data-required placeholder="e.g. Northwind Labs">
                                    <div class="field-error"></div>
                                </div>
                            </div>
                            <div class="form-group">
                                <label class="form-label" for="description">Project description <span class="req">*</span></label>
                                <textarea class="form-control" id="description" name="description" required data-required placeholder="Describe the project scope and objectives..."><c:out value='${form.description}'/></textarea>
                                <div class="field-error"></div>
                            </div>
                        </div>

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">2</span> Client information</div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="clientContactPerson">Client contact person <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="clientContactPerson" name="clientContactPerson" value="<c:out value='${form.clientContactPerson}'/>" required data-required placeholder="Full name">
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="clientEmail">Client email <span class="req">*</span></label>
                                    <input class="form-control" type="email" id="clientEmail" name="clientEmail" value="<c:out value='${form.clientEmail}'/>" required data-required placeholder="name@client.com">
                                    <div class="field-error"></div>
                                </div>
                            </div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="clientPhone">Client phone number <span class="muted">(optional)</span></label>
                                    <input class="form-control" type="text" id="clientPhone" name="clientPhone" value="<c:out value='${form.clientPhone}'/>" placeholder="e.g. 555-0100">
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="clientUserId">Client account <span class="muted">(gives the client portal access)</span></label>
                                    <select class="form-select" id="clientUserId" name="clientUserId">
                                        <option value="">No client account linked</option>
                                        <c:forEach var="cl" items="${clients}">
                                            <option value="${cl.id}" ${form.clientUserId == cl.id.toString() ? 'selected' : ''}><c:out value="${cl.companyName}"/> &ndash; <c:out value="${cl.fullName}"/> (<c:out value="${cl.email}"/>)</option>
                                        </c:forEach>
                                    </select>
                                    <div class="form-hint">Only the linked client account can see this project. When you pick one, its company, contact name, email and phone are used for the client fields.</div>
                                </div>
                            </div>
                        </div>

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">3</span> Project timeline</div>
                            <div class="form-row-3">
                                <div class="form-group">
                                    <label class="form-label" for="startDate">Start date <span class="req">*</span></label>
                                    <input class="form-control" type="date" id="startDate" name="startDate" value="<c:out value='${form.startDate}'/>" required data-required>
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="expectedCompletionDate">Expected completion date <span class="req">*</span></label>
                                    <input class="form-control" type="date" id="expectedCompletionDate" name="expectedCompletionDate" value="<c:out value='${form.expectedCompletionDate}'/>" required data-required>
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="deadline">Project deadline <span class="req">*</span></label>
                                    <input class="form-control" type="date" id="deadline" name="deadline" value="<c:out value='${form.deadline}'/>" required data-required>
                                    <div class="field-error"></div>
                                </div>
                            </div>
                        </div>

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">4</span> Ownership &amp; status</div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="managerId">Responsible manager <span class="req">*</span></label>
                                    <select class="form-select" id="managerId" name="managerId" required data-required>
                                        <option value="">Select a manager</option>
                                        <c:forEach var="m" items="${managers}">
                                            <c:if test="${sessionScope.authUser.role.name() == 'ADMIN' || sessionScope.authUser.id == m.id}">
                                                <option value="${m.id}" <c:if test="${form.managerId == m.id.toString() || form.managerId == m.id}">selected</c:if>><c:out value="${m.fullName}"/> (<c:out value="${m.department}"/>)</option>
                                            </c:if>
                                        </c:forEach>
                                    </select>
                                    <div class="form-hint">Managers can assign projects to themselves.</div>
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="department">Department <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="department" name="department" value="<c:out value='${form.department}'/>" required data-required placeholder="e.g. Quality Operations">
                                    <div class="field-error"></div>
                                </div>
                            </div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="priority">Priority <span class="req">*</span></label>
                                    <select class="form-select" id="priority" name="priority" required data-required>
                                        <option value="LOW" ${form.priority == 'LOW' ? 'selected' : ''}>Low</option>
                                        <option value="MEDIUM" ${form.priority == 'MEDIUM' || empty form.priority ? 'selected' : ''}>Medium</option>
                                        <option value="HIGH" ${form.priority == 'HIGH' ? 'selected' : ''}>High</option>
                                        <option value="CRITICAL" ${form.priority == 'CRITICAL' ? 'selected' : ''}>Critical</option>
                                    </select>
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="status">Project status <span class="req">*</span></label>
                                    <c:set var="nextNames" value="${empty savedStatus ? '' : savedStatus.nextNames}"/>
                                    <select class="form-select" id="status" name="status" required data-required>
                                        <c:forEach var="st" items="NOT_STARTED:Not Started,IN_PROGRESS:In Progress,ON_HOLD:On Hold,COMPLETED:Completed,CANCELLED:Cancelled">
                                            <c:set var="stName" value="${fn:substringBefore(st, ':')}"/>
                                            <c:set var="stLocked" value="${mode == 'edit' && not empty savedStatus && savedStatus.name() != stName && !fn:contains(nextNames, stName)}"/>
                                            <option value="${stName}" ${form.status == stName || (empty form.status && stName == 'NOT_STARTED') ? 'selected' : ''} ${stLocked ? 'disabled' : ''}>${fn:substringAfter(st, ':')}</option>
                                        </c:forEach>
                                    </select>
                                    <c:if test="${mode == 'edit' && not empty savedStatus}"><div class="form-hint">${savedStatus.finalStatus ? 'This project is '.concat(savedStatus.label).concat(', which is final.') : 'Only the next allowed stages can be picked.'}</div></c:if>
                                    <div class="field-error"></div>
                                </div>
                            </div>
                        </div>

                        <c:if test="${mode != 'edit'}">
                        <div class="form-section">
                            <div class="form-section-title"><span class="step">5</span> Team</div>
                            <p class="small muted" style="margin-top:0;">Pick the employees for this project. Next to each name you can see the other projects they're on and how many open checklist items they hold. You can change the team later on the Team tab.</p>
                            <c:choose>
                                <c:when test="${empty allEmployees}">
                                    <div class="empty-state"><h4>No active employees</h4><p>Ask an admin to add employees first.</p></div>
                                </c:when>
                                <c:otherwise>
                                    <div id="formTeamPicker">
                                        <input class="form-control" type="search" id="formTeamSearch" placeholder="Search employees" aria-label="Search employees" style="max-width:320px;">
                                        <ul class="picker-list">
                                            <c:forEach var="e" items="${allEmployees}">
                                                <c:set var="ld" value="${workload[e.id]}"/>
                                                <li>
                                                    <label class="picker-row">
                                                        <input type="checkbox" class="picker-check" name="teamUserId" value="${e.id}" ${pickedTeam.contains(e.id) ? 'checked' : ''}>
                                                        <span class="picker-circle" aria-hidden="true"></span>
                                                        <span class="picker-info">
                                                            <span class="picker-name"><c:out value="${e.fullName}"/></span>
                                                            <span class="small muted load-line"><c:out value="${empty e.employeeId ? '—' : e.employeeId}"/> &middot; <c:out value="${empty e.department ? '—' : e.department}"/></span>
                                                            <span class="small muted load-line"><c:choose>
                                                                <c:when test="${empty ld || ld.projectCount == 0}">Not on any other active project</c:when>
                                                                <c:otherwise>On ${ld.projectCount} other project${ld.projectCount == 1 ? '' : 's'}: <c:out value="${ld.projectsText}"/></c:otherwise>
                                                            </c:choose></span>
                                                        </span>
                                                        <span class="badge ${empty ld || ld.openItems == 0 ? 'badge-inactive' : 'badge-in_progress'}">${empty ld ? 0 : ld.openItems} open item${(empty ld ? 0 : ld.openItems) == 1 ? '' : 's'}</span>
                                                    </label>
                                                </li>
                                            </c:forEach>
                                        </ul>
                                        <div class="small muted" id="formTeamCount" style="margin-top:8px;">No one selected</div>
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </div>
                        </c:if>

                        <div class="form-actions">
                            <button type="submit" class="btn btn-primary" data-loading-btn data-loading-text="Saving...">${mode == 'edit' ? 'Save changes' : 'Create project'}</button>
                            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/manager/projects${mode == 'edit' ? '/' : ''}${mode == 'edit' ? projectId : ''}">Cancel</a>
                        </div>
                    </form>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
