package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class TemplateItem {
    private Long id;
    private Long templateId;
    private Long sectionId;
    private String title;
    private String description;
    private boolean evidenceRequired;
    private String evidenceNotes;
    private ProjectPriority priority;
    private int sortOrder;
    private boolean active;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long v) { this.templateId = v; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long v) { this.sectionId = v; }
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
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int v) { this.sortOrder = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; }

    static String fmt(LocalDateTime t) { return com.checklist.util.Dates.when(t); }

    private String deactivationReason;
    private LocalDateTime deactivatedAt;
    private String deactivatedByName;
    public String getDeactivationReason() { return deactivationReason; }
    public void setDeactivationReason(String v) { this.deactivationReason = v; }
    public LocalDateTime getDeactivatedAt() { return deactivatedAt; }
    public void setDeactivatedAt(LocalDateTime v) { this.deactivatedAt = v; }
    public String getDeactivatedByName() { return deactivatedByName; }
    public void setDeactivatedByName(String v) { this.deactivatedByName = v; }
    public String getDeactivatedAtText() { return com.checklist.util.Dates.when(deactivatedAt); }
}
