package com.hospital.opd.model;

/**
 * Enum representing the status of a token
 */
public enum TokenStatus {
    PENDING,      // Token allocated but not yet served
    SERVED,       // Patient has been served
    CANCELLED,    // Token was cancelled
    NO_SHOW,      // Patient did not show up
    REALLOCATED   // Token was reallocated to a different slot
}
