package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Project {
    private Long id;
    private String projectCode;
    private String projectName;
    private String description;
    private String projectCategory;
    private String clientName;
    private String clientContactPerson;
    private String clientEmail;
    private String clientPhone;
    private Long clientUserId;
    private LocalDate startDate;
    private LocalDate expectedCompletionDate;
    private LocalDate deadline;
    private Long managerId;
    private String managerName;
    private String department;
    private ProjectPriority priority;
    private ProjectStatus status;
    private boolean archived;
    private ProjectStatus previousStatus;
    private LocalDateTime archivedAt;
    private String archiveReason;
    private String archiveComment;
    private Long archivedBy;
    private String archivedByName;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String projectCode) { this.projectCode = projectCode; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getProjectCategory() { return projectCategory; }
    public void setProjectCategory(String projectCategory) { this.projectCategory = projectCategory; }
    public String getClientName() { return clientName; }
    public void setClientName(String clientName) { this.clientName = clientName; }
    public String getClientContactPerson() { return clientContactPerson; }
    public void setClientContactPerson(String clientContactPerson) { this.clientContactPerson = clientContactPerson; }
    public String getClientEmail() { return clientEmail; }
    public void setClientEmail(String clientEmail) { this.clientEmail = clientEmail; }
    public String getClientPhone() { return clientPhone; }
    public void setClientPhone(String clientPhone) { this.clientPhone = clientPhone; }
    public Long getClientUserId() { return clientUserId; }
    public void setClientUserId(Long clientUserId) { this.clientUserId = clientUserId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getExpectedCompletionDate() { return expectedCompletionDate; }
    public void setExpectedCompletionDate(LocalDate expectedCompletionDate) { this.expectedCompletionDate = expectedCompletionDate; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long managerId) { this.managerId = managerId; }
    public String getManagerName() { return managerName; }
    public void setManagerName(String managerName) { this.managerName = managerName; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public ProjectPriority getPriority() { return priority; }
    public void setPriority(ProjectPriority priority) { this.priority = priority; }
    public ProjectStatus getStatus() { return status; }
    public void setStatus(ProjectStatus status) { this.status = status; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public ProjectStatus getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(ProjectStatus previousStatus) { this.previousStatus = previousStatus; }
    public String getArchiveReason() { return archiveReason; }
    public void setArchiveReason(String v) { this.archiveReason = v; }
    public String getArchiveComment() { return archiveComment; }
    public void setArchiveComment(String v) { this.archiveComment = v; }
    /** e.g. "Contract ended" or "Other: client moved the work in-house". */
    public String getArchiveReasonText() {
        if (archiveReason == null) return "";
        ArchiveReason r = ArchiveReason.parse(archiveReason);
        String label = r == null ? archiveReason : r.getLabel();
        return (archiveComment == null || archiveComment.isBlank()) ? label : label + ": " + archiveComment;
    }
    public LocalDateTime getArchivedAt() { return archivedAt; }
    public void setArchivedAt(LocalDateTime archivedAt) { this.archivedAt = archivedAt; }
    public Long getArchivedBy() { return archivedBy; }
    public void setArchivedBy(Long archivedBy) { this.archivedBy = archivedBy; }
    public String getArchivedByName() { return archivedByName; }
    public void setArchivedByName(String archivedByName) { this.archivedByName = archivedByName; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
