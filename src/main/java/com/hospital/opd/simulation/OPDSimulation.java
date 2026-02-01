package com.hospital.opd.simulation;

import com.hospital.opd.dto.DoctorRequest;
import com.hospital.opd.dto.TimeSlotRequest;
import com.hospital.opd.dto.TokenRequest;
import com.hospital.opd.dto.TokenResponse;
import com.hospital.opd.model.Doctor;
import com.hospital.opd.model.TimeSlot;
import com.hospital.opd.model.TokenSource;
import com.hospital.opd.service.TokenAllocationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Simulation of one OPD day with multiple doctors
 * Demonstrates various scenarios: normal allocation, cancellations, no-shows, emergencies
 * 
 * Run with: mvn spring-boot:run -Dspring-boot.run.arguments=--simulate
 */
@Component
public class OPDSimulation implements CommandLineRunner {

    private final TokenAllocationService tokenAllocationService;

    public OPDSimulation(TokenAllocationService tokenAllocationService) {
        this.tokenAllocationService = tokenAllocationService;
    }

    @Override
    public void run(String... args) {
        // Only run simulation if --simulate flag is passed
        boolean shouldRun = false;
        for (String arg : args) {
            if (arg.equals("--simulate")) {
                shouldRun = true;
                break;
            }
        }
        
        if (!shouldRun) {
            return;
        }

        runSimulation();
    }

    public void runSimulation() {
        return args -> {
            System.out.println("\n==========================================");
            System.out.println("OPD TOKEN ALLOCATION SIMULATION");
            System.out.println("==========================================\n");

            // Setup: Register 3 doctors
            System.out.println("STEP 1: Registering Doctors...");
            Doctor doc1 = service.registerDoctor(new DoctorRequest("Dr. John Smith", "Cardiology"));
            Doctor doc2 = service.registerDoctor(new DoctorRequest("Dr. Sarah Johnson", "Pediatrics"));
            Doctor doc3 = service.registerDoctor(new DoctorRequest("Dr. Michael Brown", "General Medicine"));
            
            System.out.println("✓ Registered: " + doc1.getName() + " (ID: " + doc1.getDoctorId() + ")");
            System.out.println("✓ Registered: " + doc2.getName() + " (ID: " + doc2.getDoctorId() + ")");
            System.out.println("✓ Registered: " + doc3.getName() + " (ID: " + doc3.getDoctorId() + ")\n");

            // Create time slots for each doctor
            System.out.println("STEP 2: Creating Time Slots...");
            createTimeSlots(service, doc1.getDoctorId());
            createTimeSlots(service, doc2.getDoctorId());
            createTimeSlots(service, doc3.getDoctorId());
            System.out.println("✓ Time slots created for all doctors\n");

            // Simulate token allocations
            System.out.println("STEP 3: Simulating Token Allocations...\n");
            List<String> tokenIds = new ArrayList<>();
            
            // Scenario 1: Normal allocations from different sources
            System.out.println("--- Scenario 1: Normal Allocations ---");
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P001", "Alice", TokenSource.ONLINE_BOOKING, false, "09:00"));
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P002", "Bob", TokenSource.WALK_IN, false, null));
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P003", "Charlie", TokenSource.FOLLOW_UP, false, "09:00"));
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P004", "Diana", TokenSource.PAID_PRIORITY, false, "09:00"));
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P005", "Eve", TokenSource.ONLINE_BOOKING, false, "09:00"));
            
            // Fill up a slot to test capacity limits
            System.out.println("\n--- Scenario 2: Testing Capacity Limits ---");
            for (int i = 6; i <= 10; i++) {
                tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P00" + i, "Patient" + i, 
                    TokenSource.WALK_IN, false, "09:00"));
            }
            
            // Try to allocate when slot is full - should go to next slot
            System.out.println("\n--- Scenario 3: Overflow to Next Slot ---");
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P011", "Patient11", 
                TokenSource.ONLINE_BOOKING, false, "09:00"));

            // Test priority displacement
            System.out.println("\n--- Scenario 4: Priority Displacement ---");
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P012", "VIP Patient", 
                TokenSource.PAID_PRIORITY, false, "09:00"));

            // Test emergency insertion
            System.out.println("\n--- Scenario 5: Emergency Insertion ---");
            tokenIds.add(allocateToken(service, doc1.getDoctorId(), "P013", "Emergency Patient", 
                TokenSource.WALK_IN, true, "09:00"));

            // Allocate tokens for other doctors
            System.out.println("\n--- Scenario 6: Other Doctors ---");
            tokenIds.add(allocateToken(service, doc2.getDoctorId(), "P101", "Child Patient 1", 
                TokenSource.ONLINE_BOOKING, false, null));
            tokenIds.add(allocateToken(service, doc2.getDoctorId(), "P102", "Child Patient 2", 
                TokenSource.WALK_IN, false, null));
            tokenIds.add(allocateToken(service, doc3.getDoctorId(), "P201", "General Patient 1", 
                TokenSource.FOLLOW_UP, false, null));

            // Test cancellation
            System.out.println("\n--- Scenario 7: Cancellation ---");
            if (!tokenIds.isEmpty()) {
                String cancelledToken = tokenIds.get(2);
                System.out.println("Cancelling token: " + cancelledToken);
                service.cancelToken(cancelledToken);
                System.out.println("✓ Token cancelled. Capacity freed up.\n");
            }

            // Test no-show
            System.out.println("--- Scenario 8: No-Show ---");
            if (tokenIds.size() > 1) {
                String noShowToken = tokenIds.get(1);
                System.out.println("Marking token as no-show: " + noShowToken);
                service.markNoShow(noShowToken);
                System.out.println("✓ Token marked as no-show. Capacity freed up.\n");
            }

            // Display final status
            System.out.println("\n==========================================");
            System.out.println("FINAL STATUS REPORT");
            System.out.println("==========================================\n");
            
            displayDoctorStatus(service, doc1);
            displayDoctorStatus(service, doc2);
            displayDoctorStatus(service, doc3);

            System.out.println("\n==========================================");
            System.out.println("SIMULATION COMPLETE");
            System.out.println("==========================================\n");
        };
    }

    private void createTimeSlots(TokenAllocationService service, String doctorId) {
        // Create slots: 9-10, 10-11, 11-12, 2-3, 3-4, 4-5
        String[][] slots = {
            {"09:00", "10:00", "5"},
            {"10:00", "11:00", "5"},
            {"11:00", "12:00", "5"},
            {"14:00", "15:00", "5"},
            {"15:00", "16:00", "5"},
            {"16:00", "17:00", "5"}
        };

        for (String[] slot : slots) {
            TimeSlotRequest request = new TimeSlotRequest();
            request.setDoctorId(doctorId);
            request.setStartTime(slot[0]);
            request.setEndTime(slot[1]);
            request.setMaxCapacity(Integer.parseInt(slot[2]));
            service.createTimeSlot(request);
        }
    }

    private String allocateToken(TokenAllocationService service, String doctorId, String patientId, 
                                String patientName, TokenSource source, boolean isEmergency, String preferredTime) {
        try {
            TokenRequest request = new TokenRequest();
            request.setPatientId(patientId);
            request.setPatientName(patientName);
            request.setDoctorId(doctorId);
            request.setSource(source);
            request.setEmergency(isEmergency);
            request.setPreferredTime(preferredTime);
            
            TokenResponse response = service.allocateToken(request);
            System.out.println(String.format("✓ Allocated %s token for %s (ID: %s, Slot: %s, Time: %s)%s",
                source.name(), patientName, response.getTokenId(), 
                response.getSlotId(), response.getAllocatedTime(),
                response.getMessage() != null ? " - " + response.getMessage() : ""));
            return response.getTokenId();
        } catch (Exception e) {
            System.out.println("✗ Failed to allocate token for " + patientName + ": " + e.getMessage());
            return null;
        }
    }

    private void displayDoctorStatus(TokenAllocationService service, Doctor doctor) {
        System.out.println("Doctor: " + doctor.getName() + " (" + doctor.getSpecialization() + ")");
        System.out.println("ID: " + doctor.getDoctorId());
        
        List<TokenResponse> tokens = service.getTokensByDoctor(doctor.getDoctorId());
        System.out.println("Total Tokens: " + tokens.size());
        
        // Group by slot
        tokens.stream()
            .collect(java.util.stream.Collectors.groupingBy(TokenResponse::getSlotId))
            .forEach((slotId, slotTokens) -> {
                System.out.println("  Slot " + slotId + ": " + slotTokens.size() + " token(s)");
                slotTokens.forEach(t -> System.out.println("    - " + t.getPatientName() + 
                    " (" + t.getSource() + ", " + t.getStatus() + 
                    (t.isEmergency() ? ", EMERGENCY" : "") + ")"));
            });
        System.out.println();
    }
}
