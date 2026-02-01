# OPD Token Allocation Engine - Documentation

## Table of Contents
1. [Overview](#overview)
2. [System Architecture](#system-architecture)
3. [API Design](#api-design)
4. [Token Allocation Algorithm](#token-allocation-algorithm)
5. [Prioritization Logic](#prioritization-logic)
6. [Edge Cases and Handling](#edge-cases-and-handling)
7. [Failure Handling](#failure-handling)
8. [Trade-offs and Design Decisions](#trade-offs-and-design-decisions)

---

## Overview

The OPD Token Allocation Engine is a dynamic system designed to manage patient tokens in a hospital Outpatient Department (OPD). It handles multiple token sources, enforces capacity limits, and dynamically reallocates tokens when conditions change.

### Key Features
- **Fixed Time Slots**: Doctors operate in predefined time slots with maximum capacity
- **Multiple Token Sources**: Online booking, Walk-in, Paid priority, Follow-up
- **Dynamic Reallocation**: Automatic token reallocation on cancellations and no-shows
- **Priority Management**: Intelligent prioritization between different token sources
- **Emergency Handling**: Special handling for emergency cases

---

## System Architecture

### Components

1. **Models** (`com.hospital.opd.model`)
   - `Token`: Represents a patient token
   - `TimeSlot`: Represents a doctor's time slot
   - `Doctor`: Represents a doctor with their slots
   - `TokenSource`: Enum for token sources (PAID_PRIORITY, FOLLOW_UP, ONLINE_BOOKING, WALK_IN)
   - `TokenStatus`: Enum for token status (PENDING, SERVED, CANCELLED, NO_SHOW, REALLOCATED)

2. **Service Layer** (`com.hospital.opd.service`)
   - `TokenAllocationService`: Core business logic for token allocation

3. **Controllers** (`com.hospital.opd.controller`)
   - `TokenController`: REST endpoints for token operations
   - `DoctorController`: REST endpoints for doctor and slot management

4. **DTOs** (`com.hospital.opd.dto`)
   - Request/Response objects for API communication

---

## API Design

### Base URL
```
http://localhost:8080/api
```

### Endpoints

#### Doctor Management

**POST /api/doctors**
- Register a new doctor
- Request Body:
  ```json
  {
    "name": "Dr. John Smith",
    "specialization": "Cardiology"
  }
  ```
- Response: Doctor object with generated ID

**GET /api/doctors**
- Get all registered doctors
- Response: List of doctors

**POST /api/doctors/{doctorId}/slots**
- Create a time slot for a doctor
- Request Body:
  ```json
  {
    "startTime": "09:00",
    "endTime": "10:00",
    "maxCapacity": 5
  }
  ```
- Response: Created TimeSlot object

**GET /api/doctors/slots/{slotId}/status**
- Get current status of a slot
- Response: Slot status with utilization and token list

#### Token Management

**POST /api/tokens**
- Allocate a new token
- Request Body:
  ```json
  {
    "patientId": "P001",
    "patientName": "John Doe",
    "doctorId": "DOC-123",
    "source": "ONLINE_BOOKING",
    "isEmergency": false,
    "preferredTime": "09:00",
    "notes": "Regular checkup"
  }
  ```
- Response: TokenResponse with allocation details

**GET /api/tokens/doctor/{doctorId}**
- Get all tokens for a doctor
- Response: List of TokenResponse objects

**DELETE /api/tokens/{tokenId}**
- Cancel a token
- Response: Updated TokenResponse

**POST /api/tokens/{tokenId}/no-show**
- Mark a token as no-show
- Response: Updated TokenResponse

---

## Token Allocation Algorithm

### Algorithm Flow

```
1. VALIDATE REQUEST
   - Check if doctor exists and is active
   - Validate request parameters

2. FIND BEST SLOT
   - If preferredTime specified:
     - Find slot containing preferredTime with capacity
   - Else:
     - Find earliest available slot

3. ALLOCATION DECISION
   IF slot has capacity:
     - Allocate token directly
   ELSE IF slot is full:
     - Check if displacement is possible
     - IF emergency OR can displace lower priority:
       - Displace lower priority tokens
       - Allocate new token
       - Reallocate displaced tokens
     - ELSE:
       - Find next available slot
       - Allocate to next slot

4. REALLOCATION (if needed)
   - For each displaced token:
     - Find next available slot
     - Reallocate if slot available
     - Mark for manual handling if no slots available
```

### Key Algorithm Features

1. **Capacity Enforcement**: Hard limits per slot are strictly enforced
2. **Priority-Based Displacement**: Lower priority tokens can be displaced by higher priority ones
3. **Emergency Override**: Emergency tokens can displace any non-emergency token
4. **Automatic Reallocation**: Displaced tokens are automatically reallocated to next available slots
5. **Overflow Handling**: When preferred slot is full, system finds next available slot

---

## Prioritization Logic

### Priority Order

Tokens are prioritized in the following order (highest to lowest):

1. **PAID_PRIORITY** (Priority: 1)
   - Patients who paid for priority service
   - Highest priority among regular tokens

2. **FOLLOW_UP** (Priority: 2)
   - Patients returning for follow-up visits
   - Higher priority than new bookings

3. **ONLINE_BOOKING** (Priority: 3)
   - Patients who booked online in advance
   - Medium priority

4. **WALK_IN** (Priority: 4)
   - Patients who walk in without prior booking
   - Lowest priority

### Emergency Override

- Emergency tokens (`isEmergency = true`) have special handling:
  - Can displace ANY non-emergency token regardless of source
  - Cannot be displaced by non-emergency tokens
  - Only other emergency tokens can displace them (based on source priority)

### Displacement Rules

A token `A` can displace token `B` if:
- `A` is emergency AND `B` is not emergency, OR
- Both have same emergency status AND `A.source.priority < B.source.priority`

---

## Edge Cases and Handling

### 1. Slot Full with Higher Priority Request

**Scenario**: A slot is full, but a higher priority token is requested.

**Handling**:
- System identifies displaceable tokens (lower priority)
- Displaces lowest priority tokens to make room
- Reallocates displaced tokens to next available slots
- Allocates new token to the slot

**Example**:
- Slot has: [WALK_IN, WALK_IN, ONLINE_BOOKING, FOLLOW_UP, PAID_PRIORITY]
- Request: PAID_PRIORITY token
- Action: Displace WALK_IN tokens, reallocate them, add new PAID_PRIORITY

### 2. Emergency Insertion

**Scenario**: Emergency patient needs immediate attention in a full slot.

**Handling**:
- Emergency token can displace any non-emergency token
- System prioritizes displacing lowest priority non-emergency tokens
- Displaced tokens are reallocated automatically

### 3. Cancellation

**Scenario**: A patient cancels their token.

**Handling**:
- Token status changed to CANCELLED
- Token removed from slot (frees capacity)
- System triggers reallocation for waiting tokens
- Waiting tokens (status: REALLOCATED) are moved to available slots

### 4. No-Show

**Scenario**: Patient doesn't show up for their appointment.

**Handling**:
- Token status changed to NO_SHOW
- Token removed from slot (frees capacity)
- System triggers reallocation similar to cancellation

### 5. All Slots Full

**Scenario**: All slots for a doctor are at capacity.

**Handling**:
- System attempts displacement if higher priority request
- If displacement not possible, returns error (HTTP 409 Conflict)
- Message: "No available capacity for allocation"

### 6. Preferred Time Not Available

**Scenario**: Patient requests specific time, but slot is full.

**Handling**:
- System first tries to allocate to preferred slot (with displacement if needed)
- If not possible, allocates to next available slot
- Response includes message about slot allocation

### 7. Multiple Simultaneous Requests

**Scenario**: Multiple token requests arrive simultaneously.

**Handling**:
- Uses `ConcurrentHashMap` for thread-safe operations
- Atomic operations for token ID generation
- Each request is processed independently with proper locking

### 8. Reallocation Failure

**Scenario**: Displaced token cannot be reallocated (all future slots full).

**Handling**:
- Token status remains REALLOCATED
- Notes field updated: "Awaiting reallocation - no slots available"
- Token kept in system for manual intervention
- Can be reallocated later when slots become available

### 9. Invalid Doctor/Slot

**Scenario**: Request references non-existent doctor or slot.

**Handling**:
- Validation at service layer
- Returns HTTP 400 (Bad Request) or 404 (Not Found)
- Clear error messages

### 10. Cancelling Non-Pending Token

**Scenario**: Attempt to cancel already served/cancelled token.

**Handling**:
- Status check before cancellation
- Returns HTTP 400 with message: "Token cannot be cancelled. Current status: {status}"

---

## Failure Handling

### Error Responses

1. **400 Bad Request**
   - Invalid request parameters
   - Missing required fields
   - Invalid time format

2. **404 Not Found**
   - Doctor not found
   - Token not found
   - Slot not found

3. **409 Conflict**
   - No available capacity
   - Cannot allocate token

### Exception Handling Strategy

- **IllegalArgumentException**: Invalid input → HTTP 400/404
- **IllegalStateException**: Business rule violation → HTTP 409
- **Runtime Exceptions**: Logged and return appropriate HTTP status

### Data Consistency

- All operations are atomic at the service level
- Token status changes are tracked with timestamps
- Slot capacity is recalculated on every operation
- No partial allocations (all-or-nothing)

### Recovery Mechanisms

1. **Automatic Reallocation**: Triggered on cancellation/no-show
2. **Manual Intervention**: Tokens in REALLOCATED status can be manually handled
3. **Status Tracking**: All state changes logged with timestamps
4. **Capacity Monitoring**: Real-time capacity tracking prevents over-allocation

---

## Trade-offs and Design Decisions

### 1. In-Memory Storage vs Database

**Decision**: In-memory storage using ConcurrentHashMap

**Rationale**:
- Simplicity for demonstration
- Fast access for allocation algorithm
- Easy to extend to database later

**Trade-off**:
- Data lost on restart
- Not suitable for production without persistence layer

**Future Enhancement**: Add JPA entities and database persistence

### 2. Synchronous vs Asynchronous Processing

**Decision**: Synchronous processing

**Rationale**:
- Immediate feedback to API clients
- Simpler error handling
- Easier to reason about

**Trade-off**:
- May be slower for high-volume scenarios
- Blocks request thread

**Future Enhancement**: Add async processing for reallocation operations

### 3. Displacement Strategy

**Decision**: Displace lowest priority tokens first

**Rationale**:
- Fair to higher priority patients
- Minimizes impact on important patients
- Predictable behavior

**Trade-off**:
- May cause cascading reallocations
- Could lead to many tokens being moved

**Alternative Considered**: Queue-based system (rejected for complexity)

### 4. Emergency Handling

**Decision**: Emergency tokens can displace any non-emergency token

**Rationale**:
- Medical necessity takes precedence
- Clear priority hierarchy
- Prevents emergency tokens from being blocked

**Trade-off**:
- May disrupt many scheduled patients
- Requires careful use to prevent abuse

### 5. Reallocation Strategy

**Decision**: Automatic reallocation to next available slot

**Rationale**:
- Minimizes manual intervention
- Better patient experience
- Reduces administrative overhead

**Trade-off**:
- May not respect patient preferences
- Could lead to suboptimal slot utilization

**Future Enhancement**: Allow patients to choose reallocation options

### 6. Capacity Calculation

**Decision**: Real-time capacity calculation based on PENDING tokens

**Rationale**:
- Accurate capacity tracking
- Handles cancellations and no-shows immediately
- Prevents over-allocation

**Trade-off**:
- Requires filtering on every check
- Slightly more computation

**Optimization**: Could cache capacity, but complexity not worth it for current scale

### 7. Token ID Generation

**Decision**: Sequential counter-based IDs

**Rationale**:
- Simple and predictable
- Easy to debug
- No collisions

**Trade-off**:
- Not globally unique (would need UUID for distributed systems)
- Sequential pattern reveals volume

**Future Enhancement**: Use UUID for production

---

## Performance Considerations

### Time Complexity

- **Token Allocation**: O(n) where n = number of tokens in slot (for displacement check)
- **Slot Finding**: O(m) where m = number of slots per doctor
- **Reallocation**: O(k) where k = number of displaced tokens

### Space Complexity

- O(d * s * t) where:
  - d = number of doctors
  - s = number of slots per doctor
  - t = average tokens per slot

### Scalability

- Current design handles moderate load (hundreds of tokens per day)
- For high-volume scenarios, consider:
  - Database persistence
  - Caching layer
  - Distributed locking
  - Queue-based processing

---

## Testing Recommendations

1. **Unit Tests**: Test allocation algorithm with various scenarios
2. **Integration Tests**: Test API endpoints with real requests
3. **Load Tests**: Test with concurrent requests
4. **Edge Case Tests**: Test all edge cases mentioned above
5. **Simulation**: Run simulation script to verify end-to-end flow

---

## Future Enhancements

1. **Persistence Layer**: Add database for data persistence
2. **Notification System**: Notify patients of token changes
3. **Analytics**: Track allocation patterns and optimize
4. **Wait Time Estimation**: Calculate expected wait times
5. **Multi-Doctor Queues**: Support for multiple doctors in same specialty
6. **Patient Preferences**: Allow patients to set slot preferences
7. **Batch Operations**: Support bulk token operations
8. **Audit Logging**: Detailed audit trail for all operations

---

## Conclusion

The OPD Token Allocation Engine provides a robust, flexible solution for managing patient tokens in a hospital OPD. The system handles real-world variability through intelligent prioritization, dynamic reallocation, and comprehensive edge case handling. The design balances simplicity with functionality, making it suitable for demonstration while providing a foundation for production deployment.
