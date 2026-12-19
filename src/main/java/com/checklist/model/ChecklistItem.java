package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ChecklistItem {
    private Long id;
    private Long projectId;
    private String projectCode;
    private String projectName;
    private Long templateId;
    private Long templateItemId;
    private String section;
    private String title;
    private String description;
    private boolean evidenceRequired;
    private String evidenceNotes;
    private ProjectPriority priority;
    private LocalDate dueDate;
    private ChecklistStatus status;
    private Long assignedTo;
    private String assignedToName;
    private String assignedToEmployeeId;
    private Long assignedBy;
    private String assignedByName;
    private LocalDateTime assignedAt;
    private String allocationMode;
    private LocalDateTime submittedAt;
    private Long reviewedBy;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String naReason;
    private boolean clientVisible;
    private int sortOrder;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int documentCount;
    private Long managerId;
    private final java.util.List<Long> assigneeIds = new java.util.ArrayList<>();
    private final java.util.List<String> assigneeNames = new java.util.ArrayList<>();
    private String clientDecision;
    private String clientComment;
    private String clientDecisionDoc;
    private boolean clientDecisionStale;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long v) { this.projectId = v; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String v) { this.projectCode = v; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String v) { this.projectName = v; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long v) { this.templateId = v; }
    public Long getTemplateItemId() { return templateItemId; }
    public void setTemplateItemId(Long v) { this.templateItemId = v; }
    public String getSection() { return section; }
    public void setSection(String v) { this.section = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public boolean isEvidenceRequired() { return evidenceRequired; }
    public void setEvidenceRequired(boolean v) { this.evidenceRequired = v; }
    public String getEvidenceNotes() { return evidenceNotes; }
    public void setEvidenceNotes(String v) { this.evidenceNotes = v; }
    public ProjectPriority getPriority() { return priority; }
    public void setPriority(ProjectPriority v) { this.priority = v; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate v) { this.dueDate = v; }
    public ChecklistStatus getStatus() { return status; }
    public void setStatus(ChecklistStatus v) { this.status = v; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long v) { this.assignedTo = v; }
    public String getAssignedToName() { return assignedToName; }
    public void setAssignedToName(String v) { this.assignedToName = v; }
    public String getAssignedToEmployeeId() { return assignedToEmployeeId; }
    public void setAssignedToEmployeeId(String v) { this.assignedToEmployeeId = v; }
    public Long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(Long v) { this.assignedBy = v; }
    public String getAssignedByName() { return assignedByName; }
    public void setAssignedByName(String v) { this.assignedByName = v; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime v) { this.assignedAt = v; }
    public String getAllocationMode() { return allocationMode; }
    public void setAllocationMode(String v) { this.allocationMode = v; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime v) { this.submittedAt = v; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long v) { this.reviewedBy = v; }
    public String getReviewedByName() { return reviewedByName; }
    public void setReviewedByName(String v) { this.reviewedByName = v; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime v) { this.reviewedAt = v; }
    public String getNaReason() { return naReason; }
    public void setNaReason(String v) { this.naReason = v; }
    public boolean isClientVisible() { return clientVisible; }
    public void setClientVisible(boolean v) { this.clientVisible = v; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int v) { this.sortOrder = v; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long v) { this.createdBy = v; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String v) { this.createdByName = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public int getDocumentCount() { return documentCount; }
    public void setDocumentCount(int v) { this.documentCount = v; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long v) { this.managerId = v; }
    public void addAssignee(Long id, String name) { if (id != null && !assigneeIds.contains(id)) { assigneeIds.add(id); assigneeNames.add(name); } }
    public java.util.List<Long> getAssigneeIds() { return assigneeIds; }
    public java.util.List<String> getAssigneeNames() { return assigneeNames; }
    public boolean isAssignee(Long userId) { return userId != null && assigneeIds.contains(userId); }
    public boolean isAssigned() { return !assigneeIds.isEmpty(); }
    /** "Asha, Ravi" style list for tables; empty when nobody holds the item. */
    public String getAssigneeNamesText() { return String.join(", ", assigneeNames); }
    /** Comma-separated ids, used by the assign popup to pre-tick current people. */
    public String getAssigneeIdsCsv() { return assigneeIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")); }
    public String getClientDecision() { return clientDecision; }
    public void setClientDecision(String v) { this.clientDecision = v; }
    public String getClientComment() { return clientComment; }
    public void setClientComment(String v) { this.clientComment = v; }
    public String getClientDecisionDoc() { return clientDecisionDoc; }
    public void setClientDecisionDoc(String v) { this.clientDecisionDoc = v; }
    /** True when a newer version was uploaded after the client's last decision (so it now waits for the client again). */
    public boolean isClientDecisionStale() { return clientDecisionStale; }
    public void setClientDecisionStale(boolean v) { this.clientDecisionStale = v; }
    public String getSubmittedAtText() { return fmt(submittedAt); }
    public String getReviewedAtText() { return fmt(reviewedAt); }
    public String getAssignedAtText() { return fmt(assignedAt); }
    public String getCreatedAtText() { return fmt(createdAt); }
    public String getUpdatedAtText() { return fmt(updatedAt); }
    public String getDueDateText() { return com.checklist.util.Dates.day(dueDate); }
    public boolean isOverdue() { return dueDate != null && status != null && !status.isClosed() && dueDate.isBefore(LocalDate.now()); }
    public boolean isDueSoon() { return dueDate != null && status != null && !status.isClosed() && !isOverdue() && !dueDate.isAfter(LocalDate.now().plusDays(7)); }
    public String getStatusCss() { return status == null ? "" : status.name().toLowerCase().replace('_', '-'); }
    static String fmt(LocalDateTime t) { return com.checklist.util.Dates.when(t); }

    private boolean needsNewVersion;
    /** True after "Request changes" until a new document or version is uploaded on this item. */
    public boolean isNeedsNewVersion() { return needsNewVersion; }
    public void setNeedsNewVersion(boolean v) { this.needsNewVersion = v; }
}
