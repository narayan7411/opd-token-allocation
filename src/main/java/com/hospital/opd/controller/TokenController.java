package com.hospital.opd.controller;

import com.hospital.opd.dto.TokenRequest;
import com.hospital.opd.dto.TokenResponse;
import com.hospital.opd.service.TokenAllocationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tokens")
public class TokenController {

    @Autowired
    private TokenAllocationService tokenAllocationService;

    /**
     * Allocate a new token
     */
    @PostMapping
    public ResponseEntity<TokenResponse> allocateToken(@Valid @RequestBody TokenRequest request) {
        try {
            TokenResponse response = tokenAllocationService.allocateToken(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    /**
     * Get all tokens for a doctor
     */
    @GetMapping("/doctor/{doctorId}")
    public ResponseEntity<List<TokenResponse>> getTokensByDoctor(@PathVariable String doctorId) {
        List<TokenResponse> tokens = tokenAllocationService.getTokensByDoctor(doctorId);
        return ResponseEntity.ok(tokens);
    }

    /**
     * Cancel a token
     */
    @DeleteMapping("/{tokenId}")
    public ResponseEntity<TokenResponse> cancelToken(@PathVariable String tokenId) {
        try {
            TokenResponse response = tokenAllocationService.cancelToken(tokenId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }

    /**
     * Mark token as no-show
     */
    @PostMapping("/{tokenId}/no-show")
    public ResponseEntity<TokenResponse> markNoShow(@PathVariable String tokenId) {
        try {
            TokenResponse response = tokenAllocationService.markNoShow(tokenId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
