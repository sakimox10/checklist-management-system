package com.checklist.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class UserStatusEvent {
    private Long id;
    private Long userId;
    private String action; // DEACTIVATED / ACTIVATED
    private String reason;
    private Long performedBy;
    private String performedByName;
    private LocalDateTime performedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Long getPerformedBy() { return performedBy; }
    public void setPerformedBy(Long performedBy) { this.performedBy = performedBy; }
    public String getPerformedByName() { return performedByName; }
    public void setPerformedByName(String v) { this.performedByName = v; }
    public LocalDateTime getPerformedAt() { return performedAt; }
    public void setPerformedAt(LocalDateTime performedAt) { this.performedAt = performedAt; }
    public String getPerformedAtText() {
        return performedAt == null ? "" : performedAt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss"));
    }
}
