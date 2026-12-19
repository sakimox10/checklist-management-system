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

    /**
     * The only moves a project may make (also enforced on the server):
     * Not Started -> In Progress or Cancelled; In Progress -> On Hold, Completed or Cancelled;
     * On Hold -> In Progress, Completed or Cancelled; Completed and Cancelled are final.
     */
    public java.util.Set<ProjectStatus> getNext() {
        return switch (this) {
            case NOT_STARTED -> java.util.EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> java.util.EnumSet.of(ON_HOLD, COMPLETED, CANCELLED);
            case ON_HOLD -> java.util.EnumSet.of(IN_PROGRESS, COMPLETED, CANCELLED);
            case COMPLETED, CANCELLED -> java.util.EnumSet.noneOf(ProjectStatus.class);
        };
    }

    public boolean canMoveTo(ProjectStatus to) { return to != null && getNext().contains(to); }
    public boolean isFinal() { return this == COMPLETED || this == CANCELLED; }
    /** Same as isFinal, named so JSP can read it ("final" is a reserved word there). */
    public boolean isFinalStatus() { return isFinal(); }
    /** For JSP: the name of every status this one may move to, e.g. "ON_HOLD,COMPLETED,CANCELLED". */
    public String getNextNames() { return getNext().stream().map(Enum::name).collect(java.util.stream.Collectors.joining(",")); }
}
