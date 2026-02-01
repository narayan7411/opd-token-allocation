# OPD Token Allocation Engine

A dynamic token allocation system for hospital OPD that supports elastic capacity management with intelligent prioritization and reallocation.

## Features

- **Fixed Time Slots**: Doctors operate in fixed time slots with maximum capacity limits
- **Multiple Token Sources**: Supports Online booking, Walk-in, Paid priority, and Follow-up patients
- **Dynamic Reallocation**: Automatically reallocates tokens when cancellations occur
- **Prioritization**: Intelligent priority handling between different token sources
- **Edge Case Handling**: Handles delays, cancellations, no-shows, and emergency insertions

## Prerequisites

- Java 17 or higher
- Maven 3.6+

## Building the Project

```bash
mvn clean install
```

## Running the Application

```bash
mvn spring-boot:run
```

## Running the Simulation

To run the simulation along with the application:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--simulate
```

Or run the application normally and use the API endpoints:

```bash
mvn spring-boot:run
```

## API Documentation

Once the server is running, visit:
- Swagger UI: http://localhost:8080/swagger-ui.html
- API Base URL: http://localhost:8080/api

## Architecture

See `DOCUMENTATION.md` for detailed documentation on:
- Prioritization logic
- Edge cases
- Failure handling
- Algorithm design
