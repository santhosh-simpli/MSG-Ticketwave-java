# TicketWave Ticket Booking System - AI Build Prompts

## 1. Demo Goal

Build TicketWave as a full-stack capstone project using:

- Backend: Java 21, Spring Boot, Maven, REST APIs
- Frontend: Streamlit calling the Java REST APIs
- Database: H2 embedded database, so no separate database software download is required
- IDE/AI: VS Code with GitHub Copilot Chat, or Codex

The project should demonstrate route/event search, seat availability, seat holds, booking confirmation, payment recording, refund/cancellation logic, operator inventory management, support lookup, admin audit logs, tests, and documentation.

## 2. Recommended Architecture

Use this structure:

```text
ticketwave/
  backend/
    pom.xml
    src/main/java/com/ticketwave/
      TicketWaveApplication.java
      config/
      controller/
      dto/
      entity/
      repository/
      service/
      exception/
      security/
    src/main/resources/
      application.yml
      data.sql
    src/test/java/com/ticketwave/
  frontend/
    app.py
    pages/
    requirements.txt
  docs/
    functional-specification.md
    functional-test-cases.md
    traceability-matrix.md
    api-examples.md
  AGENTS.md
  README.md
```

Database choice:

- Use H2 file mode: `jdbc:h2:file:./data/ticketwave`
- Enable H2 console only for local demo.
- Use Spring Data JPA entities and repositories.
- Seed demo users, routes, schedules, and seats through `data.sql`.

## 3. Step-by-Step Prompts

Use each prompt in order. In VS Code Copilot Chat, run these from the repository root. In Codex, paste each prompt as a new task and let Codex edit files, run tests, and report results.

### Prompt 1 - Create Repo Instructions

```text
Create repo-level AI coding instructions for the TicketWave project.

Generate AGENTS.md and, if this is a GitHub Copilot workspace, also generate .github/copilot-instructions.md.

Instructions must cover:
- Java 21 Spring Boot backend coding standards.
- Streamlit frontend standards.
- H2 embedded database usage because no separate database software should be required.
- Layered architecture: controller, service, repository, entity, dto, exception.
- REST API naming conventions.
- Validation and error handling.
- Unit and integration testing requirements.
- Minimum 80% coverage target.
- Avoid hardcoded secrets.
- Keep demo data deterministic.
```

### Prompt 2 - Scaffold the Backend

```text
Create a Java 21 Spring Boot Maven backend in backend/.

Use dependencies:
- spring-boot-starter-web
- spring-boot-starter-data-jpa
- spring-boot-starter-validation
- spring-boot-starter-security only if needed for simple JWT/demo authentication
- h2 database
- springdoc-openapi starter for Swagger UI
- spring-boot-starter-test
- jacoco-maven-plugin

Create package com.ticketwave.

Configure application.yml for:
- server port 8080
- H2 file database at ./data/ticketwave
- H2 console enabled for local demo
- JPA ddl-auto update or create-drop for demo
- SQL logging disabled by default

Add a health endpoint or use Spring Boot actuator only if lightweight.
```

### Prompt 3 - Create Domain Entities

```text
Implement JPA entities for the TicketWave schema:

- User: userId, username, passwordHash, email, role, createdAt
- Passenger: passengerId, user, fullName, dob, idType, idNumber
- Route: routeId, operator, type, origin, destination, venue, duration
- Schedule: scheduleId, route, departureTime, arrivalTime, baseFare, currency, status
- Seat: seatId, schedule, seatNumber, seatClass, status, priceModifier, heldUntil
- Booking: bookingId, user, schedule, pnr, bookingTime, status, totalAmount
- BookingItem: itemId, booking, seat, passenger, fare
- Payment: paymentId, booking, amount, method, reference, status, paidAt
- Refund: refundId, payment, amount, policyCode, processedBy, processedAt
- AuditLog: auditId, actorUserId, action, entityType, entityId, message, createdAt

Use enums for roles, route type, seat status, booking status, payment status, and schedule status.

Add repositories for each entity.
```

### Prompt 4 - Seed Demo Data

```text
Create deterministic demo seed data for H2.

Include:
- Admin, operator, support, and customer demo users.
- At least 3 travel routes: flight, bus, train.
- At least 1 event route.
- At least 4 schedules.
- 20 seats per schedule with multiple classes.
- Sample passengers for the customer.

Keep IDs and data stable so screenshots and demo scripts are repeatable.
```

### Prompt 5 - Search and Inventory APIs

```text
Implement catalog and inventory APIs:

- GET /api/search with optional filters: type, origin, destination, venue, date, minPrice, maxPrice, seatClass
- GET /api/schedules/{id}
- GET /api/schedules/{id}/seats
- POST /api/schedules for operator schedule creation
- PUT /api/seats/{id} for operator/admin seat status updates

Use DTOs for requests and responses.
Do not return entity objects directly.
Add validation and clear error responses.
Add service-layer logic for availability and dynamic display price:
displayPrice = baseFare + priceModifier.
```

### Prompt 6 - Booking Hold Flow

```text
Implement booking hold APIs:

- POST /api/bookings
- GET /api/bookings/{id}

POST /api/bookings must:
- Accept userId, scheduleId, passenger-seat assignments.
- Validate the schedule exists.
- Validate seats are available.
- Mark selected seats as HELD.
- Set heldUntil to 10 minutes from now.
- Create a booking with status INITIATED.
- Create booking items.
- Generate a unique PNR.
- Calculate total amount from base fare and seat price modifiers.

Add a service method to release expired holds before checking availability.
Use transaction boundaries so seat hold and booking creation are atomic.
```

### Prompt 7 - Payment and E-Ticket Flow

```text
Implement payment APIs:

- POST /api/bookings/{id}/payments
- PUT /api/bookings/{id}/confirm

For demo payment:
- Do not integrate a real payment gateway.
- Accept method, amount, and reference.
- Validate amount equals booking total.
- Record payment status SUCCESS.
- Confirm booking.
- Mark held seats as BOOKED.
- Generate a simple e-ticket response containing PNR, passenger names, route, schedule, seats, and amount.

Make payment confirmation idempotent by rejecting duplicate successful payment records or returning the existing confirmed booking.
```

### Prompt 8 - Cancellation and Refund Flow

```text
Implement cancellation and refund APIs:

- POST /api/bookings/{id}/refunds

Rules:
- Confirmed bookings can be cancelled.
- If departure is more than 24 hours away, refund 90%.
- If departure is between 2 and 24 hours away, refund 50%.
- If departure is less than 2 hours away, refund 0%.
- Cancelled seats become AVAILABLE.
- Booking status becomes CANCELLED.
- Create a refund record linked to the payment.
- Write an audit log entry.

Return refund amount, policy code, booking status, and released seats.
```

### Prompt 9 - User, Support, and Admin APIs

```text
Implement simple user/admin APIs:

- POST /api/register
- POST /api/login
- GET /api/users/{id}
- GET /api/audit

For the demo, authentication may be simplified:
- Hash passwords using BCrypt if Spring Security is included.
- Return a demo token or JWT.
- Enforce role checks in service methods or controller methods.

Support role should be able to look up bookings and process refunds.
Admin role should be able to view users and audit logs.
```

### Prompt 10 - Backend Tests and Coverage

```text
Create backend tests for:

- Search filters.
- Seat availability.
- Booking hold success.
- Booking hold failure when a seat is unavailable.
- Payment confirmation.
- Duplicate payment behavior.
- Refund policy for 90%, 50%, and 0% cases.
- Expired hold release.

Use JUnit 5, Spring Boot Test, MockMvc where useful, and H2 test database.
Configure JaCoCo coverage report.

Run:
mvn test

Fix all failures and make sure coverage is at least 80% for service-layer logic.
```

### Prompt 11 - Streamlit Frontend

```text
Create a Streamlit frontend in frontend/.

Use Python requests to call the Java backend at http://localhost:8080.

Create screens:
- Search & Discovery: filters for route type, origin, destination, venue, date, class.
- Schedule Results: show route, departure, arrival, base fare, available seats.
- Seat Map & Selection: show seats by status with available, held, booked indicators.
- Passenger Details: enter passenger data or select seeded passenger.
- Checkout & Payment: show total, enter demo payment method/reference, confirm booking.
- Manage Booking: search by booking ID or PNR, show itinerary, cancel/refund.
- Operator Portal: create schedule and update seats.
- Admin Panel: view users and audit logs.

Keep UI functional and demo-friendly. Avoid mock-only screens; every main action should call the backend API.
```

### Prompt 12 - Run Scripts and README

```text
Create README.md with exact commands:

Backend:
cd backend
mvn spring-boot:run

Frontend:
cd frontend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
streamlit run app.py

Document URLs:
- Backend API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html or generated springdoc URL
- H2 Console: http://localhost:8080/h2-console
- Streamlit: http://localhost:8501

Also create docs/api-examples.md with curl examples for search, booking, payment, and refund.
```

### Prompt 13 - Functional Specification

```text
Generate docs/functional-specification.md from the implemented code and TicketWave requirements.

Include:
- Purpose and scope.
- Actors: guest, registered user, customer, operator, support, admin.
- Functional modules.
- Business rules.
- API summary.
- Database summary.
- Error scenarios.
- Assumptions and limitations.
```

### Prompt 14 - Functional Test Cases

```text
Generate docs/functional-test-cases.md.

Include positive and negative test cases for:
- Search routes/events.
- View seat availability.
- Hold seats.
- Confirm payment.
- Generate e-ticket response.
- Cancel booking.
- Apply refund policy.
- Operator schedule creation.
- Admin audit view.

For each test case include:
- Test case ID
- Requirement/user story mapping
- Preconditions
- Steps
- Expected result
- Actual result placeholder
- Status placeholder
```

### Prompt 15 - Traceability Matrix

```text
Generate docs/traceability-matrix.md mapping:

- US1 guest search
- US2 account and passengers
- US3 seat selection and real-time prices
- US4 secure demo payment and e-ticket
- US5 cancellation/reschedule/refunds
- US6 operator schedules/inventory/fares
- US7 support booking lookup and refunds
- US8 admin users/partners/audit logs

Map each user story to:
- Backend controllers
- Service classes
- Database entities
- Frontend screens
- Test classes
- Demo screenshot evidence placeholder
```

### Prompt 16 - AI Code Review

```text
Review the current TicketWave codebase as a senior Java reviewer.

Focus on:
- Transaction safety in booking/payment/refund flows.
- Race conditions in seat holds.
- Validation and error handling.
- Idempotency of payment confirmation.
- Security gaps around roles and user data.
- Test coverage gaps.
- Clean architecture and DTO usage.

Return findings ordered by severity with file and line references.
Then apply critical corrections only after listing the findings.
```

### Prompt 17 - Fix Review Findings

```text
Apply the critical code review fixes from the previous review.

Keep changes focused.
After editing:
- Run mvn test.
- Confirm zero test failures.
- Confirm coverage target remains at least 80%.
- Summarize changed files and behavior.
```

### Prompt 18 - Final Demo Validation

```text
Perform final validation for TicketWave.

Run backend tests.
Start the backend.
Start the Streamlit frontend.
Verify manually or with API calls:
- Search returns seeded schedules.
- Seats show available/held/booked status.
- Booking hold creates a PNR.
- Payment confirms the booking.
- Refund cancels the booking and releases seats.
- Audit log records refund/admin activity.

Create a demo checklist in docs/demo-checklist.md with screenshot placeholders for each feature.
```

## 4. Demo Script

Use this sequence during the live demo:

1. Show the repo instructions file: `AGENTS.md` or `.github/copilot-instructions.md`.
2. Show backend project structure and entity/service/controller layers.
3. Run backend tests and show zero failures.
4. Start backend with `mvn spring-boot:run`.
5. Open Swagger UI and show key APIs.
6. Start Streamlit with `streamlit run app.py`.
7. Search for a route or event.
8. Open a schedule and show seat availability.
9. Select seats and create a booking hold.
10. Confirm demo payment and show the e-ticket/PNR.
11. Cancel the booking and show refund calculation.
12. Show admin audit logs.
13. Show functional specification, functional test cases, and traceability matrix.
14. Show AI chat history for prompts, code review findings, fixes, tests, and learnings.

## 5. Screenshot Evidence Checklist

Capture these for the Word demo document:

- Prompt used to create repo instructions and generated instruction file.
- Prompt used to scaffold backend and generated project structure.
- Entity and schema files.
- Search API prompt and output.
- Booking hold prompt and output.
- Payment/e-ticket prompt and output.
- Refund prompt and output.
- Streamlit search screen.
- Streamlit seat map screen.
- Streamlit checkout screen.
- Streamlit manage booking/refund screen.
- Test execution output showing zero failures.
- Coverage report showing at least 80%.
- AI code review findings.
- Applied critical fixes.
- Functional specification document.
- Functional test cases document.
- Traceability matrix.

## 6. High-Value Prompting Guidelines

Use prompts that include:

- Role: "Act as a senior Java Spring Boot developer."
- Scope: exact file/module/API to change.
- Business rule: exact TicketWave rule being implemented.
- Constraints: H2 embedded DB, no external payment gateway, DTOs only, tests required.
- Verification: command to run and expected result.
- Output format: files changed, assumptions, test result, known gaps.

Example:

```text
Act as a senior Java Spring Boot developer. Implement the TicketWave refund service only.

Business rules:
- More than 24 hours before departure: 90% refund.
- 2 to 24 hours before departure: 50% refund.
- Less than 2 hours before departure: 0% refund.

Constraints:
- Use existing Booking, Payment, Refund, Seat, and AuditLog entities.
- Keep the method transactional.
- Release seats only after cancellation succeeds.
- Add JUnit tests for all three refund brackets.

Verification:
- Run mvn test.
- Report changed files and test results.
```

## 7. Minimum Completion Criteria

For a strong capstone demo, the project should show:

- Java backend starts successfully.
- Streamlit frontend starts successfully.
- H2 database works without separate DB installation.
- Search, seat selection, booking, payment, and refund flows are functional.
- Operator/admin/support capabilities are represented.
- Tests pass with at least 80% coverage for important service logic.
- Documentation exists for functional specification, test cases, traceability, API examples, and demo checklist.
- AI chat history shows prompt quality, code generation, review findings, fixes, and test resolution.
