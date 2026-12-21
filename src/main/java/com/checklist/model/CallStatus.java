package com.checklist.model;

/** Where a client call is: waiting for the AI, being transcribed, being drafted, draft ready, approved, or failed. */
public enum CallStatus {
    WAITING("Waiting for AI", "badge-inactive"),
    TRANSCRIBING("Transcribing", "badge-in_progress"),
    DRAFTING("Writing draft", "badge-in_progress"),
    DRAFT_READY("Draft ready", "badge-client-wait"),
    APPROVED("Approved", "badge-active"),
    FAILED("Failed", "badge-failed");

    private final String label, badge;
    CallStatus(String label, String badge) { this.label = label; this.badge = badge; }
    public String getLabel() { return label; }
    public String getBadge() { return badge; }
    public boolean isWorking() { return this == TRANSCRIBING || this == DRAFTING; }
    /** The manager may edit the draft (not while the AI is writing it, and not after approval). */
    public boolean isEditable() { return this == WAITING || this == DRAFT_READY || this == FAILED; }
}
