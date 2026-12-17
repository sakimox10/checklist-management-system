package com.checklist.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ItemReview {
    private Long id;
    private Long itemId;
    private Long reviewerId;
    private String reviewerName;
    private String decision;
    private String comment;
    private LocalDateTime reviewedAt;

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long v) { this.reviewerId = v; }
    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String v) { this.reviewerName = v; }
    public String getDecision() { return decision; }
    public void setDecision(String v) { this.decision = v; }
    public String getComment() { return comment; }
    public void setComment(String v) { this.comment = v; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime v) { this.reviewedAt = v; }
    public String getReviewedAtText() { return fmt(reviewedAt); }
    public String getDecisionLabel() { return "APPROVED".equals(decision) ? "Approved" : "Changes requested"; }
    static String fmt(LocalDateTime t) { return t == null ? "" : t.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")); }
}
