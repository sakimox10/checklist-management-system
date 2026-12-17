package com.checklist.model;

import java.time.LocalDateTime;

public class AuditLog {
    private Long id;
    private Long actorUserId;
    private String actorName;
    private String actorRole;
    private String action;
    private String module;
    private String recordType;
    private Long recordId;
    private Long projectId;
    private String projectCode;
    private String previousValue;
    private String newValue;
    private String reason;
    private String result;
    private String details;
    private String ipAddress;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long v) { this.actorUserId = v; }
    public String getActorName() { return actorName; }
    public void setActorName(String v) { this.actorName = v; }
    public String getActorRole() { return actorRole; }
    public void setActorRole(String v) { this.actorRole = v; }
    public String getAction() { return action; }
    public void setAction(String v) { this.action = v; }
    public String getActionLabel() { return action == null ? "" : prettify(action); }
    public String getModuleLabel() { return module == null ? "" : prettify(module); }
    public String getRoleLabel() { return actorRole == null ? "" : prettify(actorRole); }
    public String getModule() { return module; }
    public void setModule(String v) { this.module = v; }
    public String getRecordType() { return recordType; }
    public void setRecordType(String v) { this.recordType = v; }
    public Long getRecordId() { return recordId; }
    public void setRecordId(Long v) { this.recordId = v; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long v) { this.projectId = v; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String v) { this.projectCode = v; }
    public String getPreviousValue() { return previousValue; }
    public void setPreviousValue(String v) { this.previousValue = v; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String v) { this.newValue = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getResult() { return result; }
    public void setResult(String v) { this.result = v; }
    public String getDetails() { return details; }
    public void setDetails(String v) { this.details = v; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String v) { this.ipAddress = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public String getCreatedAtText() {
        return createdAt == null ? "" : createdAt.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss"));
    }

    public static String prettify(String code) {
        String s = code.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
