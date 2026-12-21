package com.checklist.model;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Email alerts a person can turn on or off in Settings. Each role only sees (and only gets) the alerts that apply to it.
 * Every alert is ON until the person turns it off.
 */
public enum AlertType {
    ITEM_ASSIGNED("Work assigned to me", "When a manager assigns a checklist item to you.", EnumSet.of(Role.EMPLOYEE)),
    CHANGES_REQUESTED("Changes requested on my work", "When your manager sends an item back with Request changes.", EnumSet.of(Role.EMPLOYEE)),
    ITEM_APPROVED("My work approved", "When your manager approves an item you worked on.", EnumSet.of(Role.EMPLOYEE)),
    ITEM_SUBMITTED("Work submitted for my review", "When someone submits an item on one of your projects.", EnumSet.of(Role.MANAGER)),
    CLIENT_CHANGES("Client asked for changes", "When a client asks for changes on a shared document in one of your projects.", EnumSet.of(Role.MANAGER)),
    CALL_DRAFT_READY("Call draft ready", "When the requirements draft for a client call you uploaded is ready to review.", EnumSet.of(Role.MANAGER)),
    DOCUMENT_SHARED("New document to check", "When a document is ready for you to view and accept.", EnumSet.of(Role.CLIENT)),
    PASSWORD_CHANGED("My password changed", "A safety email whenever the password on your account is changed.", EnumSet.allOf(Role.class));

    private final String label;
    private final String description;
    private final Set<Role> roles;

    AlertType(String label, String description, Set<Role> roles) {
        this.label = label; this.description = description; this.roles = roles;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public String getKey() { return name(); }
    public boolean appliesTo(Role r) { return r != null && roles.contains(r); }

    public static List<AlertType> forRole(Role r) {
        List<AlertType> out = new ArrayList<>();
        for (AlertType t : values()) if (t.appliesTo(r)) out.add(t);
        return out;
    }
}
