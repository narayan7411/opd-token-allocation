package com.hospital.opd.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a doctor with their time slots
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Doctor {
    private String doctorId;
    private String name;
    private String specialization;
    private List<TimeSlot> timeSlots;
    private boolean isActive;

    public Doctor(String doctorId, String name, String specialization) {
        this.doctorId = doctorId;
        this.name = name;
        this.specialization = specialization;
        this.timeSlots = new ArrayList<>();
        this.isActive = true;
    }
}
