package com.hms.security;

/** Registered platform products. Only HMS is active in the current release. */
public enum ProductCode {
    HMS(true), SCHOOL(false), POS(false), CRM(false), ERP(false);

    private final boolean active;

    ProductCode(boolean active) { this.active = active; }

    public boolean active() { return active; }
}
