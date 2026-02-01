package com.hospital.opd.controller;

import com.hospital.opd.dto.DoctorRequest;
import com.hospital.opd.dto.TimeSlotRequest;
import com.hospital.opd.model.Doctor;
import com.hospital.opd.model.TimeSlot;
import com.hospital.opd.service.TokenAllocationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    @Autowired
    private TokenAllocationService tokenAllocationService;

    /**
     * Register a new doctor
     */
    @PostMapping
    public ResponseEntity<Doctor> registerDoctor(@Valid @RequestBody DoctorRequest request) {
        Doctor doctor = tokenAllocationService.registerDoctor(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(doctor);
    }

    /**
     * Get all doctors
     */
    @GetMapping
    public ResponseEntity<List<Doctor>> getAllDoctors() {
        List<Doctor> doctors = tokenAllocationService.getAllDoctors();
        return ResponseEntity.ok(doctors);
    }

    /**
     * Create a time slot for a doctor
     */
    @PostMapping("/{doctorId}/slots")
    public ResponseEntity<TimeSlot> createTimeSlot(
            @PathVariable String doctorId,
            @Valid @RequestBody TimeSlotRequest request) {
        request.setDoctorId(doctorId);
        try {
            TimeSlot slot = tokenAllocationService.createTimeSlot(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(slot);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }

    /**
     * Get slot status
     */
    @GetMapping("/slots/{slotId}/status")
    public ResponseEntity<Map<String, Object>> getSlotStatus(@PathVariable String slotId) {
        try {
            Map<String, Object> status = tokenAllocationService.getSlotStatus(slotId);
            return ResponseEntity.ok(status);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
