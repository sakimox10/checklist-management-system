package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ChecklistDocument {
    private Long id;
    private Long itemId;
    private Long projectId;
    private String title;
    private int currentVersion;
    private boolean clientVisible;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String itemTitle;
    private String projectCode;
    private String projectName;
    private java.util.List<DocumentVersion> versions;
    private DocumentVersion latest;
    private String clientDecision;
    private int clientDecisionVersion;
    private String clientDecisionAt;
    private String clientComment;
    private boolean clientViewed;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long v) { this.projectId = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public int getCurrentVersion() { return currentVersion; }
    public void setCurrentVersion(int v) { this.currentVersion = v; }
    public boolean isClientVisible() { return clientVisible; }
    public void setClientVisible(boolean v) { this.clientVisible = v; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long v) { this.createdBy = v; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String v) { this.createdByName = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public String getItemTitle() { return itemTitle; }
    public void setItemTitle(String v) { this.itemTitle = v; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String v) { this.projectCode = v; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String v) { this.projectName = v; }
    public java.util.List<DocumentVersion> getVersions() { return versions; }
    public void setVersions(java.util.List<DocumentVersion> v) { this.versions = v; }
    public DocumentVersion getLatest() { return latest; }
    public void setLatest(DocumentVersion v) { this.latest = v; }
    public String getUpdatedAtText() { return fmt(updatedAt); }
    static String fmt(LocalDateTime t) { return t == null ? "" : t.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")); }

    public String getClientDecision() { return clientDecision; }
    public void setClientDecision(String v) { this.clientDecision = v; }
    public int getClientDecisionVersion() { return clientDecisionVersion; }
    public void setClientDecisionVersion(int v) { this.clientDecisionVersion = v; }
    public String getClientDecisionAt() { return clientDecisionAt; }
    public void setClientDecisionAt(String v) { this.clientDecisionAt = v; }
    public String getClientComment() { return clientComment; }
    public void setClientComment(String v) { this.clientComment = v; }
    /** Set per request for the signed-in client: has the client opened the current version? */
    public boolean isClientViewed() { return clientViewed; }
    public void setClientViewed(boolean v) { this.clientViewed = v; }
    /** The client's answer is about the current version (not an older one). */
    public boolean isClientDecisionCurrent() { return clientDecision != null && clientDecisionVersion == currentVersion; }
    /** The client asked for changes on the current version, so a new version is expected. */
    public boolean isClientChangesOpen() { return isClientDecisionCurrent() && "CHANGES_REQUESTED".equals(clientDecision); }
    public boolean isClientAccepted() { return isClientDecisionCurrent() && "ACCEPTED".equals(clientDecision); }
}
