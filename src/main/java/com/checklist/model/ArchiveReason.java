package com.checklist.model;

/** Why a project was archived. OTHER needs a written comment. */
public enum ArchiveReason {
    COMPLETED("Completed"),
    CANCELLED_BY_CLIENT("Cancelled by client"),
    ON_HOLD_LONG("On hold for a long time"),
    CONTRACT_ENDED("Contract ended"),
    DUPLICATE("Duplicate or created by mistake"),
    MERGED("Merged into another project"),
    OTHER("Other");

    private final String label;
    ArchiveReason(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static ArchiveReason parse(String v) {
        if (v == null || v.isBlank()) return null;
        try { return valueOf(v.trim()); } catch (IllegalArgumentException e) { return null; }
    }
}
