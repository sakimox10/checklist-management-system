package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class TemplateSection {
    private Long id;
    private Long templateId;
    private String name;
    private int sortOrder;
    private java.util.List<TemplateItem> items;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long v) { this.templateId = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int v) { this.sortOrder = v; }
    public java.util.List<TemplateItem> getItems() { return items; }
    public void setItems(java.util.List<TemplateItem> v) { this.items = v; }

    static String fmt(LocalDateTime t) { return t == null ? "" : t.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")); }
}
