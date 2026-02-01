package com.hospital.opd.model;

/**
 * Enum representing different sources of token requests.
 * Priority order: PAID_PRIORITY > FOLLOW_UP > ONLINE_BOOKING > WALK_IN
 */
public enum TokenSource {
    PAID_PRIORITY(1),    // Highest priority - paid priority patients
    FOLLOW_UP(2),        // Follow-up patients
    ONLINE_BOOKING(3),   // Online bookings
    WALK_IN(4);          // Lowest priority - walk-in patients

    private final int priority;

    TokenSource(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return priority;
    }

    /**
     * Lower priority number means higher priority
     */
    public boolean hasHigherPriorityThan(TokenSource other) {
        return this.priority < other.priority;
    }
}
