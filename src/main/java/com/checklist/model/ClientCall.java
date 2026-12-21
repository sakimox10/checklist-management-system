package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A recorded client call, its transcript and the requirements draft. Never shown to clients. */
public class ClientCall {
    private Long id;
    private String title;
    private String clientName;
    private Long clientUserId;
    private LocalDate callDate;
    private Long projectId;
    private String projectName;
    private String projectCode;
    private Long projectManagerId;
    private Long managerId;
    private String managerName;
    private Long uploadedBy;
    private String originalFileName;
    private String storedFileName;
    private long fileSize;
    private CallStatus status;
    private String errorMessage;
    private Integer durationSeconds;
    private String transcriptJson;
    private String draftSummary, draftRequirements, draftDocuments, draftDates, draftQuestions;
    private String aiModel;
    private LocalDateTime transcribedAt, draftedAt, draftEditedAt, approvedAt, createdAt;
    private Long approvedBy;
    private String approvedByName;

    public Long getId() { return id; } public void setId(Long v) { id = v; }
    public String getTitle() { return title; } public void setTitle(String v) { title = v; }
    public String getClientName() { return clientName; } public void setClientName(String v) { clientName = v; }
    public Long getClientUserId() { return clientUserId; } public void setClientUserId(Long v) { clientUserId = v; }
    public LocalDate getCallDate() { return callDate; } public void setCallDate(LocalDate v) { callDate = v; }
    public String getCallDateText() { return com.checklist.util.Dates.day(callDate); }
    public Long getProjectId() { return projectId; } public void setProjectId(Long v) { projectId = v; }
    public String getProjectName() { return projectName; } public void setProjectName(String v) { projectName = v; }
    public String getProjectCode() { return projectCode; } public void setProjectCode(String v) { projectCode = v; }
    public Long getProjectManagerId() { return projectManagerId; } public void setProjectManagerId(Long v) { projectManagerId = v; }
    public Long getManagerId() { return managerId; } public void setManagerId(Long v) { managerId = v; }
    public String getManagerName() { return managerName; } public void setManagerName(String v) { managerName = v; }
    public Long getUploadedBy() { return uploadedBy; } public void setUploadedBy(Long v) { uploadedBy = v; }
    public String getOriginalFileName() { return originalFileName; } public void setOriginalFileName(String v) { originalFileName = v; }
    public String getStoredFileName() { return storedFileName; } public void setStoredFileName(String v) { storedFileName = v; }
    public long getFileSize() { return fileSize; } public void setFileSize(long v) { fileSize = v; }
    public String getFileSizeText() {
        if (fileSize >= 1024L * 1024) return String.format("%.1f MB", fileSize / (1024.0 * 1024));
        return Math.max(1, fileSize / 1024) + " KB";
    }
    public CallStatus getStatus() { return status; } public void setStatus(CallStatus v) { status = v; }
    public String getErrorMessage() { return errorMessage; } public void setErrorMessage(String v) { errorMessage = v; }
    public Integer getDurationSeconds() { return durationSeconds; } public void setDurationSeconds(Integer v) { durationSeconds = v; }
    public String getDurationText() { return durationSeconds == null ? "" : com.checklist.ai.TimeText.format(durationSeconds); }
    public String getTranscriptJson() { return transcriptJson; } public void setTranscriptJson(String v) { transcriptJson = v; }
    public boolean isHasTranscript() { return transcriptJson != null && !transcriptJson.isBlank(); }
    public String getDraftSummary() { return draftSummary; } public void setDraftSummary(String v) { draftSummary = v; }
    public String getDraftRequirements() { return draftRequirements; } public void setDraftRequirements(String v) { draftRequirements = v; }
    public String getDraftDocuments() { return draftDocuments; } public void setDraftDocuments(String v) { draftDocuments = v; }
    public String getDraftDates() { return draftDates; } public void setDraftDates(String v) { draftDates = v; }
    public String getDraftQuestions() { return draftQuestions; } public void setDraftQuestions(String v) { draftQuestions = v; }
    public boolean isHasDraft() {
        return notBlank(draftSummary) || notBlank(draftRequirements) || notBlank(draftDocuments) || notBlank(draftDates) || notBlank(draftQuestions);
    }
    public String getAiModel() { return aiModel; } public void setAiModel(String v) { aiModel = v; }
    public LocalDateTime getTranscribedAt() { return transcribedAt; } public void setTranscribedAt(LocalDateTime v) { transcribedAt = v; }
    public LocalDateTime getDraftedAt() { return draftedAt; } public void setDraftedAt(LocalDateTime v) { draftedAt = v; }
    public LocalDateTime getDraftEditedAt() { return draftEditedAt; } public void setDraftEditedAt(LocalDateTime v) { draftEditedAt = v; }
    public LocalDateTime getApprovedAt() { return approvedAt; } public void setApprovedAt(LocalDateTime v) { approvedAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { createdAt = v; }
    public Long getApprovedBy() { return approvedBy; } public void setApprovedBy(Long v) { approvedBy = v; }
    public String getApprovedByName() { return approvedByName; } public void setApprovedByName(String v) { approvedByName = v; }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
