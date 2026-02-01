package com.hospital.opd.dto;

import com.hospital.opd.model.TokenSource;
import com.hospital.opd.model.TokenStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {
    private String tokenId;
    private String patientId;
    private String patientName;
    private String doctorId;
    private String slotId;
    private TokenSource source;
    private TokenStatus status;
    private LocalTime allocatedTime;
    private boolean isEmergency;
    private String message;
}
