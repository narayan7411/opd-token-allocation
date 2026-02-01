package com.hospital.opd.dto;

import com.hospital.opd.model.TokenSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TokenRequest {
    @NotBlank(message = "Patient ID is required")
    private String patientId;
    
    @NotBlank(message = "Patient name is required")
    private String patientName;
    
    @NotBlank(message = "Doctor ID is required")
    private String doctorId;
    
    @NotNull(message = "Token source is required")
    private TokenSource source;
    
    private boolean isEmergency = false;
    private String preferredTime; // Optional: "HH:mm" format
    private String notes;
}
