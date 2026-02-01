package com.hospital.opd.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Represents a token allocated to a patient
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Token {
    private String tokenId;
    private String patientId;
    private String patientName;
    private String doctorId;
    private String slotId;
    private TokenSource source;
    private TokenStatus status;
    private LocalTime allocatedTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean isEmergency;
    private String notes;

    public Token(String tokenId, String patientId, String patientName, String doctorId, 
                 TokenSource source, boolean isEmergency) {
        this.tokenId = tokenId;
        this.patientId = patientId;
        this.patientName = patientName;
        this.doctorId = doctorId;
        this.source = source;
        this.status = TokenStatus.PENDING;
        this.isEmergency = isEmergency;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Check if token can be displaced by a higher priority token
     */
    public boolean canBeDisplacedBy(Token other) {
        if (this.isEmergency && !other.isEmergency) {
            return false; // Emergency tokens cannot be displaced
        }
        if (!this.isEmergency && other.isEmergency) {
            return true; // Emergency tokens can displace non-emergency
        }
        return other.getSource().hasHigherPriorityThan(this.source);
    }
}
