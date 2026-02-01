# API Usage Examples

This document provides practical examples of using the OPD Token Allocation API.

## Prerequisites

1. Start the application:
   ```bash
   mvn spring-boot:run
   ```

2. Base URL: `http://localhost:8080/api`

## Example Workflow

### Step 1: Register a Doctor

```bash
curl -X POST http://localhost:8080/api/doctors \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Dr. John Smith",
    "specialization": "Cardiology"
  }'
```

**Response:**
```json
{
  "doctorId": "DOC-1234567890",
  "name": "Dr. John Smith",
  "specialization": "Cardiology",
  "timeSlots": [],
  "active": true
}
```

### Step 2: Create Time Slots

```bash
curl -X POST http://localhost:8080/api/doctors/DOC-1234567890/slots \
  -H "Content-Type: application/json" \
  -d '{
    "startTime": "09:00",
    "endTime": "10:00",
    "maxCapacity": 5
  }'
```

Create multiple slots:
```bash
# 10:00-11:00 slot
curl -X POST http://localhost:8080/api/doctors/DOC-1234567890/slots \
  -H "Content-Type: application/json" \
  -d '{"startTime": "10:00", "endTime": "11:00", "maxCapacity": 5}'

# 11:00-12:00 slot
curl -X POST http://localhost:8080/api/doctors/DOC-1234567890/slots \
  -H "Content-Type: application/json" \
  -d '{"startTime": "11:00", "endTime": "12:00", "maxCapacity": 5}'
```

### Step 3: Allocate Tokens

#### Online Booking
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P001",
    "patientName": "Alice Johnson",
    "doctorId": "DOC-1234567890",
    "source": "ONLINE_BOOKING",
    "isEmergency": false,
    "preferredTime": "09:00"
  }'
```

#### Walk-in Patient
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P002",
    "patientName": "Bob Williams",
    "doctorId": "DOC-1234567890",
    "source": "WALK_IN",
    "isEmergency": false
  }'
```

#### Paid Priority Patient
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P003",
    "patientName": "VIP Patient",
    "doctorId": "DOC-1234567890",
    "source": "PAID_PRIORITY",
    "isEmergency": false,
    "preferredTime": "09:00"
  }'
```

#### Follow-up Patient
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P004",
    "patientName": "Charlie Brown",
    "doctorId": "DOC-1234567890",
    "source": "FOLLOW_UP",
    "isEmergency": false
  }'
```

#### Emergency Patient
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P005",
    "patientName": "Emergency Patient",
    "doctorId": "DOC-1234567890",
    "source": "WALK_IN",
    "isEmergency": true
  }'
```

**Response Example:**
```json
{
  "tokenId": "TKN-1",
  "patientId": "P001",
  "patientName": "Alice Johnson",
  "doctorId": "DOC-1234567890",
  "slotId": "SLOT-1",
  "source": "ONLINE_BOOKING",
  "status": "PENDING",
  "allocatedTime": "09:00",
  "isEmergency": false,
  "message": "Token allocated successfully"
}
```

### Step 4: Check Slot Status

```bash
curl http://localhost:8080/api/doctors/slots/SLOT-1/status
```

**Response:**
```json
{
  "slotId": "SLOT-1",
  "doctorId": "DOC-1234567890",
  "startTime": "09:00",
  "endTime": "10:00",
  "maxCapacity": 5,
  "currentUtilization": 3,
  "availableCapacity": 2,
  "isFull": false,
  "tokens": [
    {
      "tokenId": "TKN-1",
      "patientName": "Alice Johnson",
      "source": "ONLINE_BOOKING",
      "isEmergency": false
    },
    {
      "tokenId": "TKN-3",
      "patientName": "VIP Patient",
      "source": "PAID_PRIORITY",
      "isEmergency": false
    }
  ]
}
```

### Step 5: Get All Tokens for a Doctor

```bash
curl http://localhost:8080/api/tokens/doctor/DOC-1234567890
```

### Step 6: Cancel a Token

```bash
curl -X DELETE http://localhost:8080/api/tokens/TKN-1
```

**Response:**
```json
{
  "tokenId": "TKN-1",
  "status": "CANCELLED",
  "message": "Token cancelled successfully"
}
```

### Step 7: Mark Token as No-Show

```bash
curl -X POST http://localhost:8080/api/tokens/TKN-2/no-show
```

**Response:**
```json
{
  "tokenId": "TKN-2",
  "status": "NO_SHOW",
  "message": "Token marked as no-show"
}
```

## Testing Priority Displacement

This example demonstrates how higher priority tokens displace lower priority ones:

1. Fill a slot with walk-in patients (lowest priority):
```bash
# Fill slot to capacity (5 tokens)
for i in {1..5}; do
  curl -X POST http://localhost:8080/api/tokens \
    -H "Content-Type: application/json" \
    -d "{
      \"patientId\": \"P00$i\",
      \"patientName\": \"Walk-in Patient $i\",
      \"doctorId\": \"DOC-1234567890\",
      \"source\": \"WALK_IN\",
      \"isEmergency\": false,
      \"preferredTime\": \"09:00\"
    }"
done
```

2. Try to allocate a paid priority token (should displace walk-in tokens):
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P006",
    "patientName": "VIP Patient",
    "doctorId": "DOC-1234567890",
    "source": "PAID_PRIORITY",
    "isEmergency": false,
    "preferredTime": "09:00"
  }'
```

The response should indicate that tokens were reallocated:
```json
{
  "tokenId": "TKN-6",
  "message": "Token allocated. 1 token(s) reallocated."
}
```

## Testing Emergency Insertion

1. Fill a slot completely
2. Request an emergency token:
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P007",
    "patientName": "Emergency Case",
    "doctorId": "DOC-1234567890",
    "source": "WALK_IN",
    "isEmergency": true,
    "preferredTime": "09:00"
  }'
```

The emergency token will displace a non-emergency token regardless of priority.

## Error Handling

### Doctor Not Found
```bash
curl -X POST http://localhost:8080/api/tokens \
  -H "Content-Type: application/json" \
  -d '{
    "patientId": "P001",
    "patientName": "Test",
    "doctorId": "INVALID-DOC",
    "source": "ONLINE_BOOKING"
  }'
```
**Response:** 400 Bad Request

### No Available Capacity
If all slots are full and displacement is not possible:
```bash
# Response: 409 Conflict
```

### Invalid Token ID
```bash
curl -X DELETE http://localhost:8080/api/tokens/INVALID-TKN
```
**Response:** 404 Not Found

## Using Postman

Import these requests into Postman:

1. Create a collection named "OPD Token Allocation"
2. Set base URL variable: `baseUrl = http://localhost:8080/api`
3. Create requests for each endpoint above

## Using Java Client Example

```java
RestTemplate restTemplate = new RestTemplate();
String baseUrl = "http://localhost:8080/api";

// Register doctor
DoctorRequest doctorRequest = new DoctorRequest();
doctorRequest.setName("Dr. John Smith");
doctorRequest.setSpecialization("Cardiology");
Doctor doctor = restTemplate.postForObject(
    baseUrl + "/doctors", 
    doctorRequest, 
    Doctor.class
);

// Create time slot
TimeSlotRequest slotRequest = new TimeSlotRequest();
slotRequest.setDoctorId(doctor.getDoctorId());
slotRequest.setStartTime("09:00");
slotRequest.setEndTime("10:00");
slotRequest.setMaxCapacity(5);
TimeSlot slot = restTemplate.postForObject(
    baseUrl + "/doctors/" + doctor.getDoctorId() + "/slots",
    slotRequest,
    TimeSlot.class
);

// Allocate token
TokenRequest tokenRequest = new TokenRequest();
tokenRequest.setPatientId("P001");
tokenRequest.setPatientName("Alice");
tokenRequest.setDoctorId(doctor.getDoctorId());
tokenRequest.setSource(TokenSource.ONLINE_BOOKING);
TokenResponse token = restTemplate.postForObject(
    baseUrl + "/tokens",
    tokenRequest,
    TokenResponse.class
);
```
