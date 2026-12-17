package com.checklist.model;

/** Workflow status of a project checklist item. */
public enum ChecklistStatus {
    OPEN("Open"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    CHANGES_REQUESTED("Changes Requested"),
    APPROVED("Approved"),
    COMPLETED("Completed"),
    NOT_APPLICABLE("Not Applicable");

    private final String label;
    ChecklistStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
    public String label() { return label; }

    /** Approved or completed work counts as done for progress. */
    public boolean isDone() { return this == APPROVED || this == COMPLETED; }
    /** States in which the assignee is still working on the item. */
    public boolean isWorkable() { return this == ASSIGNED || this == IN_PROGRESS || this == CHANGES_REQUESTED; }
    public boolean isClosed() { return this == APPROVED || this == COMPLETED || this == NOT_APPLICABLE; }
    public boolean isInReview() { return this == SUBMITTED || this == UNDER_REVIEW; }
}
