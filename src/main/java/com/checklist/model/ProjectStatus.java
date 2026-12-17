package com.checklist.model;

public enum ProjectStatus {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    ON_HOLD("On Hold"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;
    ProjectStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
}
