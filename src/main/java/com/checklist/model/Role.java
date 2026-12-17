package com.checklist.model;

public enum Role {
    ADMIN, MANAGER, EMPLOYEE, CLIENT;

    public String label() {
        String n = name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }
}
