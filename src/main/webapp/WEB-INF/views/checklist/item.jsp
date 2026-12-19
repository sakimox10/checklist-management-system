<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="role" value="${sessionScope.authUser.role.name()}"/>
<c:set var="editable" value="${!project.archived}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title><c:out value="${item.title}"/> | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb">
                    <c:choose>
                        <c:when test="${role == 'EMPLOYEE'}"><a href="${ctx}/employee/home">My Work</a><span>/</span>
                            <a href="${ctx}/employee/projects/${project.id}"><c:out value="${project.projectCode}"/></a></c:when>
                        <c:otherwise><a href="${ctx}/manager/projects">Project Management</a><span>/</span>
                            <a href="${ctx}/manager/projects/${project.id}#checklist"><c:out value="${project.projectCode}"/></a></c:otherwise>
                    </c:choose>
                    <span>/</span><span>Checklist item</span>
                </div>
                <h1><c:out value="${item.title}"/></h1>
                <p><c:out value="${project.projectName}"/> &middot; <c:out value="${item.section}"/></p>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>
            <c:if test="${project.archived}"><div class="alert alert-info">This project is archived, so its checklist is read-only.</div></c:if>

            <div class="two-col">
                <div>
                    <div class="card" style="margin-bottom:20px;">
                        <div class="card-header">
                            <div class="flex items-center gap-8 wrap">
                                <span class="badge st-${item.statusCss}"><c:out value="${item.status.label}"/></span>
                                <span class="badge badge-${fn:toLowerCase(item.priority.name())}"><c:out value="${item.priority.label}"/> priority</span>
                                <c:if test="${item.overdue}"><span class="badge badge-critical">Overdue</span></c:if>
                                <c:if test="${!item.clientVisible}"><span class="badge badge-inactive">Internal only</span></c:if>
                            </div>
                        </div>
                        <div class="detail-list" style="padding:18px 22px;">
                            <div class="detail-item full"><div class="detail-label">Description</div><div class="detail-value"><c:out value="${empty item.description ? '—' : item.description}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Assigned to</div><div class="detail-value"><c:out value="${empty item.assigneeNames ? 'Nobody yet' : item.assigneeNamesText}"/></div></div>
                            <div class="detail-item"><div class="detail-label">How it was allocated</div><div class="detail-value"><c:out value="${item.allocationMode == 'SELF' ? 'Picked up by the employee' : (item.allocationMode == 'MANAGER' ? 'Assigned by ' += item.assignedByName : '—')}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Due date</div><div class="detail-value"><c:out value="${item.dueDateText}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Evidence</div><div class="detail-value"><c:out value="${item.evidenceRequired ? 'Required' : 'Optional'}"/><c:if test="${not empty item.evidenceNotes}"> &middot; <c:out value="${item.evidenceNotes}"/></c:if></div></div>
                            <div class="detail-item"><div class="detail-label">Submitted</div><div class="detail-value"><c:out value="${empty item.submittedAtText ? '—' : item.submittedAtText}"/></div></div>
                            <div class="detail-item"><div class="detail-label">Reviewed</div><div class="detail-value"><c:out value="${empty item.reviewedAtText ? '—' : item.reviewedAtText}"/><c:if test="${not empty item.reviewedByName}"> by <c:out value="${item.reviewedByName}"/></c:if></div></div>
                            <c:if test="${item.status.name() == 'NOT_APPLICABLE'}"><div class="detail-item full"><div class="detail-label">Why it is not applicable</div><div class="detail-value"><c:out value="${item.naReason}"/></div></div></c:if>
                        </div>
                    </div>

                    <%-- Actions --%>
                    <c:if test="${editable}">
                    <div class="card" style="margin-bottom:20px;"><div class="card-header"><h3>Actions</h3></div>
                        <div style="padding:18px 22px;" class="action-row">
                            <c:if test="${role == 'EMPLOYEE' && item.status.name() == 'OPEN' && empty item.assigneeIds}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/claim"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-primary" type="submit">Pick up this item</button></form>
                            </c:if>
                            <c:if test="${isHolder && (item.status.name() == 'ASSIGNED' || item.status.name() == 'CHANGES_REQUESTED')}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/start"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-secondary" type="submit">Start work</button></form>
                            </c:if>
                            <c:if test="${isHolder && item.status.workable}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/submit" style="flex:1 1 100%;">
                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                    <label class="form-label" for="subNote">Note for the reviewer (optional)</label>
                                    <textarea class="form-control" id="subNote" name="note" maxlength="4000" style="min-height:70px;"></textarea>
                                    <c:if test="${item.evidenceRequired && item.documentCount == 0}"><p class="form-hint">Upload at least one evidence document before submitting.</p></c:if>
                                    <c:if test="${item.needsNewVersion}"><p class="resubmit-note" data-needs-new-version>Upload a new version before resubmitting.</p></c:if>
                                    <button class="btn btn-primary" type="submit" style="margin-top:10px;" ${item.needsNewVersion ? 'disabled title="Upload a new version before resubmitting."' : ''}>Submit for review</button>
                                </form>
                            </c:if>
                            <c:if test="${isHolder && item.allocationMode == 'SELF' && (item.status.name() == 'ASSIGNED' || item.status.name() == 'IN_PROGRESS')}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/release"><input type="hidden" name="_csrf" value="${csrfToken}">
                                    <button class="btn btn-secondary" type="submit" data-confirm="Release this item so someone else on the team can pick it up?" data-confirm-title="Release item" data-confirm-label="Release">Release item</button></form>
                            </c:if>
                            <c:if test="${isReviewer && item.status.name() == 'SUBMITTED'}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/start-review"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-secondary" type="submit">Start review</button></form>
                            </c:if>
                            <c:if test="${isReviewer && item.status.inReview && !isHolder}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/review" style="flex:1 1 100%;">
                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                    <label class="form-label" for="revComment">Review comment <span class="small muted">(required when requesting changes)</span></label>
                                    <textarea class="form-control" id="revComment" name="comment" maxlength="4000" style="min-height:80px;" data-junk-check="comment" data-junk-when="CHANGES_REQUESTED" placeholder="Say what needs to change (at least 15 characters, 3 or more words)."></textarea>
                                    <div class="field-error" data-junk-error></div>
                                    <div class="action-row" style="margin-top:10px;">
                                        <button class="btn btn-primary" type="submit" name="decision" value="APPROVED">Approve</button>
                                        <button class="btn btn-danger" type="submit" name="decision" value="CHANGES_REQUESTED">Request changes</button>
                                    </div>
                                </form>
                            </c:if>
                            <c:if test="${canManage && item.status.name() == 'APPROVED'}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/complete"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-primary" type="submit">Mark completed</button></form>
                            </c:if>
                            <c:if test="${canManage && !item.status.closed && !item.status.inReview}">
                                <button type="button" class="btn btn-secondary btn-sm" data-assign-open="${item.id}" data-picked="${item.assigneeIdsCsv}"
                                        data-item-title="${fn:escapeXml(item.title)}" ${empty members ? 'disabled title="Add people on the Team tab first"' : ''}>${empty item.assigneeIds ? 'Assign' : 'Change who works on it'}</button>
                                <c:if test="${not empty item.assigneeIds && (item.status.name() == 'ASSIGNED' || item.status.name() == 'IN_PROGRESS')}">
                                    <form method="post" action="${ctx}/checklist/items/${item.id}/unassign"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-secondary btn-sm" type="submit">Return to Open</button></form>
                                </c:if>
                                <form method="post" action="${ctx}/checklist/items/${item.id}/not-applicable" style="flex:1 1 100%;">
                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                    <label class="form-label" for="naReason">Mark not applicable</label>
                                    <div class="flex items-center gap-8 wrap"><input class="form-control" id="naReason" name="reason" placeholder="Reason (at least 10 characters)" maxlength="500" style="flex:1; min-width:220px;">
                                    <button class="btn btn-secondary btn-sm" type="submit">Mark not applicable</button></div>
                                </form>
                            </c:if>
                            <c:if test="${canManage && item.status.name() == 'NOT_APPLICABLE'}">
                                <form method="post" action="${ctx}/checklist/items/${item.id}/reopen"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="btn btn-secondary" type="submit">Reopen item</button></form>
                            </c:if>
                        </div>
                    </div>
                    </c:if>

                    <c:if test="${canManage && editable && !item.status.inReview && !(item.status.name() == 'APPROVED' || item.status.name() == 'COMPLETED')}">
                    <details class="card add-item" style="margin-bottom:20px; padding:16px 22px;">
                        <summary class="btn btn-secondary btn-sm">Edit item details</summary>
                        <form method="post" action="${ctx}/checklist/items/${item.id}/edit" style="margin-top:14px;">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <div class="form-row">
                                <div class="form-group"><label class="form-label" for="eTitle">Title<span class="req">*</span></label><input class="form-control" id="eTitle" name="title" maxlength="255" required value="<c:out value='${item.title}'/>"></div>
                                <div class="form-group"><label class="form-label" for="eSection">Section</label><input class="form-control" id="eSection" name="section" maxlength="150" value="<c:out value='${item.section}'/>"></div>
                            </div>
                            <div class="form-group"><label class="form-label" for="eDesc">Description</label><textarea class="form-control" id="eDesc" name="description"><c:out value="${item.description}"/></textarea></div>
                            <div class="form-row-3">
                                <div class="form-group"><label class="form-label" for="ePriority">Priority</label>
                                    <select class="form-select" id="ePriority" name="priority">
                                        <c:forEach var="pr" items="LOW,MEDIUM,HIGH,CRITICAL"><option value="${pr}" ${item.priority.name() == pr ? 'selected' : ''}>${fn:substring(pr,0,1)}${fn:toLowerCase(fn:substring(pr,1,20))}</option></c:forEach>
                                    </select></div>
                                <div class="form-group"><label class="form-label" for="eDue">Due date</label><input class="form-control" type="date" id="eDue" name="dueDate" value="${item.dueDate}"></div>
                                <div class="form-group"><label class="form-label" for="eVisible">Visible to client</label>
                                    <select class="form-select" id="eVisible" name="clientVisible"><option value="1" ${item.clientVisible ? 'selected' : ''}>Yes</option><option value="0" ${item.clientVisible ? '' : 'selected'}>No, internal only</option></select></div>
                            </div>
                            <div class="form-group"><label><input type="checkbox" name="evidenceRequired" ${item.evidenceRequired ? 'checked' : ''}> Evidence document required before submitting</label></div>
                            <div class="form-group"><label class="form-label" for="eNotes">Evidence notes</label><input class="form-control" id="eNotes" name="evidenceNotes" maxlength="500" value="<c:out value='${item.evidenceNotes}'/>"></div>
                            <button type="submit" class="btn btn-primary btn-sm">Save changes</button>
                        </form>
                    </details>
                    </c:if>

                    <%@ include file="/WEB-INF/views/checklist/documents.jspf" %>

                    <div class="card" style="margin-bottom:20px;"><div class="card-header"><h3>Comments</h3></div>
                        <div style="padding:18px 22px;">
                            <c:choose>
                                <c:when test="${empty comments}"><p class="muted small" style="margin-top:0;">No comments yet.</p></c:when>
                                <c:otherwise><ul class="thread">
                                    <c:forEach var="cm" items="${comments}"><li><div class="meta"><c:out value="${cm.userName}"/> &middot; <c:out value="${cm.createdAtText}"/></div><div class="body"><c:out value="${cm.body}"/></div></li></c:forEach>
                                </ul></c:otherwise>
                            </c:choose>
                            <c:if test="${editable}">
                            <form method="post" action="${ctx}/checklist/items/${item.id}/comment" style="margin-top:14px;">
                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                <label class="form-label" for="cBody">Add a comment</label>
                                <textarea class="form-control" id="cBody" name="body" maxlength="4000" style="min-height:70px;" required></textarea>
                                <button class="btn btn-secondary btn-sm" type="submit" style="margin-top:10px;">Post comment</button>
                            </form>
                            </c:if>
                        </div>
                    </div>
                </div>

                <div>
                    <div class="card" style="margin-bottom:20px;"><div class="card-header"><h3>Review history</h3></div>
                        <div style="padding:18px 22px;">
                            <c:choose>
                                <c:when test="${empty reviews}"><p class="muted small" style="margin:0;">No reviews yet.</p></c:when>
                                <c:otherwise><ul class="thread">
                                    <c:forEach var="rv" items="${reviews}"><li class="${rv.decision == 'APPROVED' ? 'review-approved' : 'review-changes'}">
                                        <div class="meta"><strong><c:out value="${rv.decisionLabel}"/></strong> &middot; <c:out value="${rv.reviewerName}"/> &middot; <c:out value="${rv.reviewedAtText}"/></div>
                                        <c:if test="${not empty rv.comment}"><div class="body"><c:out value="${rv.comment}"/></div></c:if></li></c:forEach>
                                </ul></c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                    <c:if test="${role != 'EMPLOYEE'}">
                    <div class="card"><div class="card-header"><h3>Audit trail</h3></div>
                        <div style="padding:18px 22px;">
                            <c:choose>
                                <c:when test="${empty history}"><p class="muted small" style="margin:0;">No recorded changes yet.</p></c:when>
                                <c:otherwise><ul class="thread">
                                    <c:forEach var="h" items="${history}"><li><div class="meta"><c:out value="${h.createdAtText}"/> &middot; <c:out value="${h.actorName}"/></div>
                                        <div class="body"><strong><c:out value="${h.actionLabel}"/></strong><c:if test="${not empty h.newValue}">: <c:out value="${h.newValue}"/></c:if><c:if test="${not empty h.reason}"><div class="small muted"><c:out value="${h.reason}"/></div></c:if></div></li></c:forEach>
                                </ul></c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                    </c:if>
                </div>
            </div>
        </main>
    </div>
</div>
<c:if test="${canManage && editable}">
<c:set var="assignReturn" value="/checklist/items/${item.id}"/>
<%@ include file="/WEB-INF/views/checklist/assign-modal.jspf" %>
</c:if>
<%@ include file="/WEB-INF/views/common/confirm-modal.jspf" %>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
