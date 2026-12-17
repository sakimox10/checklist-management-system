package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ItemComment {
    private Long id;
    private Long itemId;
    private Long userId;
    private String userName;
    private String userRole;
    private String body;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getUserName() { return userName; }
    public void setUserName(String v) { this.userName = v; }
    public String getUserRole() { return userRole; }
    public void setUserRole(String v) { this.userRole = v; }
    public String getBody() { return body; }
    public void setBody(String v) { this.body = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public String getCreatedAtText() { return fmt(createdAt); }
    static String fmt(LocalDateTime t) { return t == null ? "" : t.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")); }
}
