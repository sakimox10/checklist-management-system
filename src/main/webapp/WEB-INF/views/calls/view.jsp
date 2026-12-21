<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="cms" uri="/WEB-INF/cms.tld" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="st" value="${call.status.name()}"/>
<c:set var="editing" value="${canEdit && call.status.editable}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <title><c:out value="${call.title}"/> | Client calls</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb"><a href="${ctx}/calls">Client calls</a><span>/</span><span><c:out value="${call.clientName}"/></span></div>
                <h1><c:out value="${call.title}"/></h1>
                <p><c:out value="${call.clientName}"/> &middot; <c:out value="${call.callDateText}"/><c:if test="${not empty call.durationText}"> &middot; <c:out value="${call.durationText}"/> long</c:if>
                    &middot; <span class="badge ${call.status.badge}"><c:out value="${call.status.label}"/></span></p>
            </div>
            <div class="topbar-right"><a class="btn btn-secondary" href="${ctx}/calls">Back to calls</a></div>
        </header>
        <main class="content" ${call.status.working ? 'data-call-poll="'.concat(call.id).concat('"').concat(' data-call-status="').concat(st).concat('"') : ''}>
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <c:if test="${call.status.working}">
                <div class="alert alert-info"><span><strong>${st == 'TRANSCRIBING' ? 'Transcribing the call.' : 'Writing the requirements draft.'}</strong>
                    This runs on this computer and can take a while for a long call. You can leave this page; it updates by itself.</span></div>
            </c:if>
            <c:if test="${st == 'FAILED'}">
                <div class="alert alert-error"><span><strong>The AI couldn't finish.</strong> <c:out value="${call.errorMessage}"/>
                    <c:if test="${canEdit}"> You can press Try again, or write the draft yourself.</c:if></span></div>
            </c:if>
            <c:if test="${editing && st != 'DRAFT_READY' && !ai.ready}">
                <div class="alert alert-info ai-banner"><span><strong>AI not set up.</strong> <c:out value="${ai.problem}"/> You can write the draft yourself below. Setup steps are in the README under "AI setup".</span></div>
            </c:if>
            <c:if test="${st == 'APPROVED'}">
                <div class="card call-next">
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${not empty call.projectId}">
                                <p style="margin:0;">Approved by <c:out value="${call.approvedByName}"/> on <c:out value="${cms:when(call.approvedAt)}"/>. Part of project
                                    <a class="table-link" href="${ctx}/manager/projects/${call.projectId}"><c:out value="${call.projectCode}"/> · <c:out value="${call.projectName}"/></a>.
                                    Its team can see these requirements; the client can't.</p>
                            </c:when>
                            <c:when test="${canEdit}">
                                <p style="margin:0 0 12px;"><strong>Approved.</strong> Next, turn it into a project, or add it to a project you already have.</p>
                                <div class="call-next-actions">
                                    <a class="btn btn-primary" href="${ctx}/manager/projects/new?fromCall=${call.id}">Create project from this call</a>
                                    <c:if test="${not empty myProjects}">
                                        <form method="post" action="${ctx}/calls/${call.id}/attach" class="inline-form">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <select class="form-control" name="projectId" required aria-label="Existing project">
                                                <option value="">Choose a project...</option>
                                                <c:forEach var="mp" items="${myProjects}"><option value="${mp.id}"><c:out value="${mp.projectCode}"/> · <c:out value="${mp.projectName}"/></option></c:forEach>
                                            </select>
                                            <button type="submit" class="btn btn-secondary">Add to existing project</button>
                                        </form>
                                    </c:if>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <p style="margin:0;">Approved by <c:out value="${call.approvedByName}"/> on <c:out value="${cms:when(call.approvedAt)}"/>. Not part of a project yet.</p>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </c:if>

            <div class="call-grid">
                <section class="card call-transcript">
                    <div class="card-header"><div><h3>Transcript</h3><p>Click a time to hear that part of the call.</p></div></div>
                    <div class="card-body">
                        <audio controls preload="metadata" class="call-audio" id="callAudio" src="${ctx}/calls/${call.id}/recording"></audio>
                        <div class="small muted" style="margin:6px 0 12px;"><c:out value="${call.originalFileName}"/> &middot; <c:out value="${call.fileSizeText}"/> &middot; the recording is kept</div>
                        <c:choose>
                            <c:when test="${empty segments}">
                                <div class="empty-state"><h4>No transcript yet</h4>
                                    <p>${call.status.working ? 'It appears here when Whisper finishes.' : 'The AI makes the transcript once it is set up and started.'}</p></div>
                            </c:when>
                            <c:otherwise>
                                <ol class="transcript-list" id="transcriptList">
                                    <c:forEach var="sg" items="${segments}">
                                        <li data-start="${sg.startSeconds}">
                                            <button type="button" class="time-link" data-seek="${sg.startSeconds}"><c:out value="${sg.startText}"/></button>
                                            <span><c:out value="${sg.text}"/></span>
                                        </li>
                                    </c:forEach>
                                </ol>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </section>

                <section class="card call-draft">
                    <div class="card-header"><div><h3>Requirements draft</h3>
                        <p><c:choose>
                            <c:when test="${editing}">Check it against the call, fix anything wrong, then approve it. Only you and admins see it until then.</c:when>
                            <c:when test="${st == 'APPROVED'}">Approved. The project team sees this text, without the recording or transcript.</c:when>
                            <c:otherwise>Written by the AI from the transcript, then checked by the manager.</c:otherwise>
                        </c:choose></p></div></div>
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${editing}">
                                <form method="post" action="${ctx}/calls/${call.id}/draft" id="draftForm">
                                    <input type="hidden" name="_csrf" value="${csrfToken}">
                                    <p class="small muted" style="margin-top:0;">One item per line. A time in square brackets, like [03:12], links the line to that moment in the call.</p>
                                    <div class="form-group">
                                        <label class="form-label" for="dSummary">Summary</label>
                                        <textarea class="form-control" id="dSummary" name="summary" rows="4"><c:out value="${call.draftSummary}"/></textarea>
                                    </div>
                                    <c:forEach var="sec" items="${sections}">
                                        <div class="form-group">
                                            <label class="form-label" for="d_${sec.key}"><c:out value="${sec.title}"/></label>
                                            <textarea class="form-control draft-lines" id="d_${sec.key}" name="${sec.key}" rows="5"><c:out value="${sec.raw}"/></textarea>
                                        </div>
                                    </c:forEach>
                                    <div class="call-actions">
                                        <button type="submit" class="btn btn-secondary">Save draft</button>
                                        <button type="button" class="btn btn-primary" data-call-approve="${ctx}/calls/${call.id}/approve">Approve</button>
                                    </div>
                                </form>
                                <c:if test="${ai.ready && (st == 'WAITING' || st == 'FAILED' || st == 'DRAFT_READY')}">
                                    <form method="post" action="${ctx}/calls/${call.id}/ai" class="call-ai-form">
                                        <input type="hidden" name="_csrf" value="${csrfToken}">
                                        <c:choose>
                                            <c:when test="${st == 'WAITING'}"><button type="submit" class="btn btn-secondary btn-sm">Start AI</button> <span class="small muted">Writes the transcript and a draft. Anything typed above is replaced.</span></c:when>
                                            <c:when test="${st == 'FAILED'}"><button type="submit" class="btn btn-secondary btn-sm">Try again</button></c:when>
                                            <c:otherwise><button type="submit" class="btn btn-secondary btn-sm" data-confirm="Write the draft again from the transcript? Your edits to this draft will be replaced." data-confirm-title="Write the draft again" data-confirm-label="Write again">Write draft again</button></c:otherwise>
                                        </c:choose>
                                    </form>
                                </c:if>
                            </c:when>
                            <c:when test="${!call.hasDraft}">
                                <div class="empty-state"><h4>No draft yet</h4><p>${call.status.working ? 'It appears here when the AI finishes.' : 'The manager hasn\'t written a draft yet.'}</p></div>
                            </c:when>
                            <c:otherwise>
                                <%@ include file="/WEB-INF/views/calls/draft-read.jspf" %>
                            </c:otherwise>
                        </c:choose>
                        <c:if test="${not empty call.aiModel}"><p class="small muted" style="margin:14px 0 0;">Draft first written by <c:out value="${call.aiModel}"/>, running on this computer.</p></c:if>
                    </div>
                </section>
            </div>
        </main>
    </div>
</div>
<c:if test="${editing}">
<div class="modal-overlay" id="approveModal" aria-hidden="true">
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="approveTitle">
        <h3 id="approveTitle">Approve this draft?</h3>
        <p>The draft is saved as it is on screen and can't be changed after approval. Once it's part of a project, the project team sees it. The client never does.</p>
        <div class="modal-actions">
            <button type="button" class="btn btn-secondary" data-modal-close="approveModal">Cancel</button>
            <button type="button" class="btn btn-primary" id="approveConfirm">Approve</button>
        </div>
    </div>
</div>
</c:if>
<%@ include file="/WEB-INF/views/common/confirm-modal.jspf" %>
<script src="${ctx}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
