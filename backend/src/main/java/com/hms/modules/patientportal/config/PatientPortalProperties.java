package com.hms.modules.patientportal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Patient portal session and lockout policy.
 */
@Component
@ConfigurationProperties(prefix = "hms.portal")
public class PatientPortalProperties {

    /** Portal session lifetime in seconds. */
    private long sessionTtlSeconds = 3600;

    /** Failed password attempts before the account is locked. */
    private int maxFailedAttempts = 5;

    /** Lockout duration in minutes after exceeding failed attempts. */
    private long lockDurationMinutes = 15;

    private boolean enabled = true;

    public long getSessionTtlSeconds() {
        return sessionTtlSeconds;
    }

    public void setSessionTtlSeconds(long sessionTtlSeconds) {
        this.sessionTtlSeconds = sessionTtlSeconds;
    }

    public int getMaxFailedAttempts() {
        return maxFailedAttempts;
    }

    public void setMaxFailedAttempts(int maxFailedAttempts) {
        this.maxFailedAttempts = maxFailedAttempts;
    }

    public long getLockDurationMinutes() {
        return lockDurationMinutes;
    }

    public void setLockDurationMinutes(long lockDurationMinutes) {
        this.lockDurationMinutes = lockDurationMinutes;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}