package com.hospital.opd.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a time slot for a doctor with fixed start and end times
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TimeSlot {
    private String slotId;
    private String doctorId;
    private LocalTime startTime;
    private LocalTime endTime;
    private int maxCapacity;
    private List<Token> tokens;
    private boolean isActive;

    public TimeSlot(String slotId, String doctorId, LocalTime startTime, LocalTime endTime, int maxCapacity) {
        this.slotId = slotId;
        this.doctorId = doctorId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.maxCapacity = maxCapacity;
        this.tokens = new ArrayList<>();
        this.isActive = true;
    }

    /**
     * Get current utilization (number of active tokens)
     */
    public int getCurrentUtilization() {
        return (int) tokens.stream()
                .filter(t -> t.getStatus() == TokenStatus.PENDING)
                .count();
    }

    /**
     * Check if slot has available capacity
     */
    public boolean hasCapacity() {
        return getCurrentUtilization() < maxCapacity;
    }

    /**
     * Get available capacity
     */
    public int getAvailableCapacity() {
        return maxCapacity - getCurrentUtilization();
    }

    /**
     * Check if a time falls within this slot
     */
    public boolean containsTime(LocalTime time) {
        return !time.isBefore(startTime) && time.isBefore(endTime);
    }
}
