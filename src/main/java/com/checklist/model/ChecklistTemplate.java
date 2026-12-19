package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ChecklistTemplate {
    private Long id;
    private String name;
    private String description;
    private String category;
    private boolean active;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int sectionCount;
    private int itemCount;
    private java.util.List<TemplateSection> sections;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long v) { this.createdBy = v; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String v) { this.createdByName = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public int getSectionCount() { return sectionCount; }
    public void setSectionCount(int v) { this.sectionCount = v; }
    public int getItemCount() { return itemCount; }
    public void setItemCount(int v) { this.itemCount = v; }
    public java.util.List<TemplateSection> getSections() { return sections; }
    public void setSections(java.util.List<TemplateSection> v) { this.sections = v; }
    public String getUpdatedAtText() { return fmt(updatedAt); }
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
