package com.hms.modules.breakglass;

/**
 * The read-only capability a break-glass grant unlocks. New scopes are added explicitly;
 * a grant never widens write permissions (spec §72: "not a role bypass").
 */
public enum BreakGlassScope {
    /** Cross-organization, read-only access to audit logs. */
    AUDIT_READ
}