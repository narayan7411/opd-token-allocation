package com.hospital.opd.service;

import com.hospital.opd.dto.TokenRequest;
import com.hospital.opd.dto.TokenResponse;
import com.hospital.opd.model.*;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Core service implementing the token allocation algorithm
 */
@Service
public class TokenAllocationService {
    
    private final Map<String, Doctor> doctors = new ConcurrentHashMap<>();
    private final Map<String, TimeSlot> timeSlots = new ConcurrentHashMap<>();
    private final Map<String, Token> tokens = new ConcurrentHashMap<>();
    private final AtomicLong tokenCounter = new AtomicLong(1);
    private final AtomicLong slotCounter = new AtomicLong(1);
    private final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Core token allocation algorithm
     * 
     * Algorithm Steps:
     * 1. Find available slot for the requested doctor
     * 2. If slot has capacity, allocate directly
     * 3. If slot is full, try to displace lower priority tokens
     * 4. If displacement not possible, find next available slot
     * 5. Handle emergency cases with special priority
     */
    public TokenResponse allocateToken(TokenRequest request) {
        Doctor doctor = doctors.get(request.getDoctorId());
        if (doctor == null || !doctor.isActive()) {
            throw new IllegalArgumentException("Doctor not found or inactive: " + request.getDoctorId());
        }

        // Find the best slot for allocation
        TimeSlot targetSlot = findBestSlot(doctor, request);
        
        if (targetSlot == null) {
            throw new IllegalStateException("No available slots for doctor: " + request.getDoctorId());
        }

        // Create new token
        Token newToken = createToken(request, targetSlot);
        
        // If slot has capacity, allocate directly
        if (targetSlot.hasCapacity()) {
            allocateToSlot(newToken, targetSlot);
            return buildResponse(newToken, "Token allocated successfully");
        }

        // Slot is full - try displacement
        if (request.isEmergency() || canDisplaceTokens(targetSlot, newToken)) {
            List<Token> displacedTokens = displaceTokens(targetSlot, newToken);
            allocateToSlot(newToken, targetSlot);
            
            // Reallocate displaced tokens
            reallocateDisplacedTokens(displacedTokens);
            
            String message = "Token allocated. " + displacedTokens.size() + " token(s) reallocated.";
            return buildResponse(newToken, message);
        }

        // Try next available slot
        TimeSlot nextSlot = findNextAvailableSlot(doctor, targetSlot);
        if (nextSlot != null) {
            newToken.setSlotId(nextSlot.getSlotId());
            allocateToSlot(newToken, nextSlot);
            return buildResponse(newToken, "Token allocated to next available slot");
        }

        throw new IllegalStateException("No available capacity for allocation");
    }

    /**
     * Find the best slot for allocation based on preferred time or earliest available
     */
    private TimeSlot findBestSlot(Doctor doctor, TokenRequest request) {
        List<TimeSlot> activeSlots = doctor.getTimeSlots().stream()
                .filter(TimeSlot::isActive)
                .sorted(Comparator.comparing(TimeSlot::getStartTime))
                .collect(Collectors.toList());

        // If preferred time is specified, try to find matching slot
        if (request.getPreferredTime() != null && !request.getPreferredTime().isEmpty()) {
            try {
                LocalTime preferredTime = LocalTime.parse(request.getPreferredTime(), timeFormatter);
                for (TimeSlot slot : activeSlots) {
                    if (slot.containsTime(preferredTime) && slot.hasCapacity()) {
                        return slot;
                    }
                }
            } catch (Exception e) {
                // Invalid time format, continue with default logic
            }
        }

        // Find earliest available slot
        return activeSlots.stream()
                .filter(TimeSlot::hasCapacity)
                .findFirst()
                .orElse(activeSlots.isEmpty() ? null : activeSlots.get(0));
    }

    /**
     * Find next available slot after the current one
     */
    private TimeSlot findNextAvailableSlot(Doctor doctor, TimeSlot currentSlot) {
        return doctor.getTimeSlots().stream()
                .filter(TimeSlot::isActive)
                .filter(slot -> slot.getStartTime().isAfter(currentSlot.getStartTime()))
                .filter(TimeSlot::hasCapacity)
                .min(Comparator.comparing(TimeSlot::getStartTime))
                .orElse(null);
    }

    /**
     * Check if tokens can be displaced to make room
     */
    private boolean canDisplaceTokens(TimeSlot slot, Token newToken) {
        List<Token> slotTokens = slot.getTokens().stream()
                .filter(t -> t.getStatus() == TokenStatus.PENDING)
                .sorted(Comparator.comparing((Token t) -> t.getSource().getPriority()).reversed())
                .collect(Collectors.toList());

        // Check if at least one token can be displaced
        for (Token existingToken : slotTokens) {
            if (newToken.isEmergency() && !existingToken.isEmergency()) {
                return true; // Emergency can always displace non-emergency
            } else if (!newToken.isEmergency() && !existingToken.isEmergency()) {
                if (newToken.getSource().hasHigherPriorityThan(existingToken.getSource())) {
                    return true; // Higher priority can displace lower priority
                }
            }
        }

        return false;
    }

    /**
     * Displace lower priority tokens to make room for new token
     */
    private List<Token> displaceTokens(TimeSlot slot, Token newToken) {
        List<Token> slotTokens = slot.getTokens().stream()
                .filter(t -> t.getStatus() == TokenStatus.PENDING)
                .sorted(Comparator.comparing((Token t) -> t.getSource().getPriority()).reversed())
                .collect(Collectors.toList());

        List<Token> displaced = new ArrayList<>();
        int needed = 1; // We need space for 1 token

        for (Token existingToken : slotTokens) {
            if (needed <= 0) break;
            
            // Check if existing token can be displaced by new token
            // New token can displace existing if: new is emergency and existing is not,
            // OR both have same emergency status and new has higher priority
            boolean canDisplace = false;
            if (newToken.isEmergency() && !existingToken.isEmergency()) {
                canDisplace = true;
            } else if (!newToken.isEmergency() && !existingToken.isEmergency()) {
                canDisplace = newToken.getSource().hasHigherPriorityThan(existingToken.getSource());
            }
            
            if (canDisplace) {
                slot.getTokens().remove(existingToken);
                existingToken.setStatus(TokenStatus.REALLOCATED);
                existingToken.setUpdatedAt(java.time.LocalDateTime.now());
                displaced.add(existingToken);
                needed--;
            }
        }

        return displaced;
    }

    /**
     * Reallocate displaced tokens to other slots
     */
    private void reallocateDisplacedTokens(List<Token> displacedTokens) {
        for (Token token : displacedTokens) {
            Doctor doctor = doctors.get(token.getDoctorId());
            if (doctor == null) continue;

            TimeSlot nextSlot = findNextAvailableSlot(doctor, timeSlots.get(token.getSlotId()));
            if (nextSlot != null && nextSlot.hasCapacity()) {
                token.setSlotId(nextSlot.getSlotId());
                token.setAllocatedTime(nextSlot.getStartTime());
                token.setStatus(TokenStatus.PENDING);
                token.setUpdatedAt(java.time.LocalDateTime.now());
                allocateToSlot(token, nextSlot);
            } else {
                // No available slot - mark for manual handling
                token.setStatus(TokenStatus.PENDING);
                token.setNotes("Awaiting reallocation - no slots available");
            }
        }
    }

    /**
     * Allocate token to a slot
     */
    private void allocateToSlot(Token token, TimeSlot slot) {
        token.setSlotId(slot.getSlotId());
        token.setAllocatedTime(slot.getStartTime());
        token.setStatus(TokenStatus.PENDING);
        token.setUpdatedAt(java.time.LocalDateTime.now());
        slot.getTokens().add(token);
        tokens.put(token.getTokenId(), token);
    }

    /**
     * Create a new token from request
     */
    private Token createToken(TokenRequest request, TimeSlot slot) {
        String tokenId = "TKN-" + tokenCounter.getAndIncrement();
        Token token = new Token(tokenId, request.getPatientId(), request.getPatientName(),
                request.getDoctorId(), request.getSource(), request.isEmergency());
        token.setSlotId(slot.getSlotId());
        token.setAllocatedTime(slot.getStartTime());
        token.setNotes(request.getNotes());
        return token;
    }

    /**
     * Cancel a token and trigger reallocation
     */
    public TokenResponse cancelToken(String tokenId) {
        Token token = tokens.get(tokenId);
        if (token == null) {
            throw new IllegalArgumentException("Token not found: " + tokenId);
        }

        if (token.getStatus() != TokenStatus.PENDING) {
            throw new IllegalStateException("Token cannot be cancelled. Current status: " + token.getStatus());
        }

        TimeSlot slot = timeSlots.get(token.getSlotId());
        if (slot != null) {
            slot.getTokens().remove(token);
        }

        token.setStatus(TokenStatus.CANCELLED);
        token.setUpdatedAt(java.time.LocalDateTime.now());

        // Trigger reallocation of waiting tokens if any
        triggerReallocation(token.getDoctorId());

        return buildResponse(token, "Token cancelled successfully");
    }

    /**
     * Mark token as no-show
     */
    public TokenResponse markNoShow(String tokenId) {
        Token token = tokens.get(tokenId);
        if (token == null) {
            throw new IllegalArgumentException("Token not found: " + tokenId);
        }

        token.setStatus(TokenStatus.NO_SHOW);
        token.setUpdatedAt(java.time.LocalDateTime.now());

        // Remove from slot to free up capacity
        TimeSlot slot = timeSlots.get(token.getSlotId());
        if (slot != null) {
            slot.getTokens().remove(token);
        }

        // Trigger reallocation
        triggerReallocation(token.getDoctorId());

        return buildResponse(token, "Token marked as no-show");
    }

    /**
     * Trigger reallocation for a doctor's slots
     */
    private void triggerReallocation(String doctorId) {
        Doctor doctor = doctors.get(doctorId);
        if (doctor == null) return;

        // Find tokens that need reallocation (status REALLOCATED or waiting)
        List<Token> waitingTokens = tokens.values().stream()
                .filter(t -> t.getDoctorId().equals(doctorId))
                .filter(t -> t.getStatus() == TokenStatus.REALLOCATED || 
                            (t.getStatus() == TokenStatus.PENDING && t.getSlotId() == null))
                .sorted(Comparator.comparing((Token t) -> t.getSource().getPriority()))
                .collect(Collectors.toList());

        for (Token token : waitingTokens) {
            TimeSlot bestSlot = findBestSlot(doctor, 
                new TokenRequest(token.getPatientId(), token.getPatientName(), 
                    token.getDoctorId(), token.getSource(), token.isEmergency(), null, null));
            
            if (bestSlot != null && bestSlot.hasCapacity()) {
                allocateToSlot(token, bestSlot);
            }
        }
    }

    /**
     * Get all tokens for a doctor
     */
    public List<TokenResponse> getTokensByDoctor(String doctorId) {
        return tokens.values().stream()
                .filter(t -> t.getDoctorId().equals(doctorId))
                .map(this::buildResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get slot status
     */
    public Map<String, Object> getSlotStatus(String slotId) {
        TimeSlot slot = timeSlots.get(slotId);
        if (slot == null) {
            throw new IllegalArgumentException("Slot not found: " + slotId);
        }

        Map<String, Object> status = new HashMap<>();
        status.put("slotId", slot.getSlotId());
        status.put("doctorId", slot.getDoctorId());
        status.put("startTime", slot.getStartTime().toString());
        status.put("endTime", slot.getEndTime().toString());
        status.put("maxCapacity", slot.getMaxCapacity());
        status.put("currentUtilization", slot.getCurrentUtilization());
        status.put("availableCapacity", slot.getAvailableCapacity());
        status.put("isFull", !slot.hasCapacity());
        
        List<Map<String, Object>> tokenList = slot.getTokens().stream()
                .filter(t -> t.getStatus() == TokenStatus.PENDING)
                .sorted(Comparator.comparing((Token t) -> t.getSource().getPriority()))
                .map(t -> {
                    Map<String, Object> tokenMap = new HashMap<>();
                    tokenMap.put("tokenId", t.getTokenId());
                    tokenMap.put("patientName", t.getPatientName());
                    tokenMap.put("source", t.getSource().name());
                    tokenMap.put("isEmergency", t.isEmergency());
                    return tokenMap;
                })
                .collect(Collectors.toList());
        status.put("tokens", tokenList);

        return status;
    }

    /**
     * Register a doctor
     */
    public Doctor registerDoctor(com.hospital.opd.dto.DoctorRequest request) {
        String doctorId = "DOC-" + System.currentTimeMillis();
        Doctor doctor = new Doctor(doctorId, request.getName(), request.getSpecialization());
        doctors.put(doctorId, doctor);
        return doctor;
    }

    /**
     * Create a time slot for a doctor
     */
    public TimeSlot createTimeSlot(com.hospital.opd.dto.TimeSlotRequest request) {
        Doctor doctor = doctors.get(request.getDoctorId());
        if (doctor == null) {
            throw new IllegalArgumentException("Doctor not found: " + request.getDoctorId());
        }

        LocalTime startTime = LocalTime.parse(request.getStartTime(), timeFormatter);
        LocalTime endTime = LocalTime.parse(request.getEndTime(), timeFormatter);

        String slotId = "SLOT-" + slotCounter.getAndIncrement();
        TimeSlot slot = new TimeSlot(slotId, request.getDoctorId(), 
                startTime, endTime, request.getMaxCapacity());
        
        doctor.getTimeSlots().add(slot);
        timeSlots.put(slotId, slot);
        
        return slot;
    }

    /**
     * Get all doctors
     */
    public List<Doctor> getAllDoctors() {
        return new ArrayList<>(doctors.values());
    }

    /**
     * Build response DTO
     */
    private TokenResponse buildResponse(Token token) {
        return buildResponse(token, null);
    }

    private TokenResponse buildResponse(Token token, String message) {
        TokenResponse response = new TokenResponse();
        response.setTokenId(token.getTokenId());
        response.setPatientId(token.getPatientId());
        response.setPatientName(token.getPatientName());
        response.setDoctorId(token.getDoctorId());
        response.setSlotId(token.getSlotId());
        response.setSource(token.getSource());
        response.setStatus(token.getStatus());
        response.setAllocatedTime(token.getAllocatedTime());
        response.setEmergency(token.isEmergency());
        response.setMessage(message);
        return response;
    }
}
