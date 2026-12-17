package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DocumentVersion {
    private Long id;
    private Long documentId;
    private int versionNo;
    private String originalName;
    private String storedName;
    private String contentType;
    private long sizeBytes;
    private String sha256;
    private Long uploadedBy;
    private String uploadedByName;
    private LocalDateTime uploadedAt;
    private String documentTitle;
    private Long itemId;
    private String itemTitle;
    private Long projectId;
    private String projectCode;
    private int currentVersion;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getDocumentId() { return documentId; }
    public void setDocumentId(Long v) { this.documentId = v; }
    public int getVersionNo() { return versionNo; }
    public void setVersionNo(int v) { this.versionNo = v; }
    public String getOriginalName() { return originalName; }
    public void setOriginalName(String v) { this.originalName = v; }
    public String getStoredName() { return storedName; }
    public void setStoredName(String v) { this.storedName = v; }
    public String getContentType() { return contentType; }
    public void setContentType(String v) { this.contentType = v; }
    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long v) { this.sizeBytes = v; }
    public String getSha256() { return sha256; }
    public void setSha256(String v) { this.sha256 = v; }
    public Long getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(Long v) { this.uploadedBy = v; }
    public String getUploadedByName() { return uploadedByName; }
    public void setUploadedByName(String v) { this.uploadedByName = v; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime v) { this.uploadedAt = v; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String v) { this.documentTitle = v; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }
    public String getItemTitle() { return itemTitle; }
    public void setItemTitle(String v) { this.itemTitle = v; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long v) { this.projectId = v; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String v) { this.projectCode = v; }
    public int getCurrentVersion() { return currentVersion; }
    public void setCurrentVersion(int v) { this.currentVersion = v; }
    public String getUploadedAtText() { return fmt(uploadedAt); }
    public String getSizeText() {
        if (sizeBytes < 1024) return sizeBytes + " B";
        if (sizeBytes < 1024 * 1024) return String.format("%.1f KB", sizeBytes / 1024.0);
        return String.format("%.1f MB", sizeBytes / (1024.0 * 1024));
    }
    static String fmt(LocalDateTime t) { return t == null ? "" : t.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")); }
}
