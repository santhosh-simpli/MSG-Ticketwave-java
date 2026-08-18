# TicketWave Functional Test Cases

## Purpose

This document defines positive and negative functional test cases for the TicketWave booking workflows. The `Actual Result` and `Status` fields are intentionally left as placeholders for test execution.

## Test Cases

### FTC-001: Search Routes and Events With Valid Filters

| Field | Details |
| --- | --- |
| Test case ID | FTC-001 |
| Requirement/user story mapping | Search and Catalog: Guest can search active schedules by route type, locations, venue, date, price range, and seat class. |
| Preconditions | Backend is running. Seed schedules exist and are active. |
| Steps | 1. Send `GET /api/search?type=FLIGHT&origin=New York&destination=Chicago`.<br>2. Send `GET /api/search?type=EVENT&venue=Grand Arena`.<br>3. Review each response item. |
| Expected result | API returns `200 OK`. Results include only active schedules matching the supplied filters. Each result includes route details, departure/arrival times, base fare, currency, available seat count, and lowest available display price. |
| Actual result | TBD |
| Status | TBD |

### FTC-002: Search Routes and Events With Invalid Price Range

| Field | Details |
| --- | --- |
| Test case ID | FTC-002 |
| Requirement/user story mapping | Business Rules: Search `minPrice` must be less than or equal to `maxPrice`. |
| Preconditions | Backend is running. |
| Steps | 1. Send `GET /api/search?minPrice=500&maxPrice=100`.<br>2. Review the error response. |
| Expected result | API returns `400 Bad Request` with an error message indicating the invalid price range. No schedules are returned. |
| Actual result | TBD |
| Status | TBD |

### FTC-003: View Seat Availability for an Active Schedule

| Field | Details |
| --- | --- |
| Test case ID | FTC-003 |
| Requirement/user story mapping | Search and Catalog: Guest can view schedule details and seat availability with computed display pricing. |
| Preconditions | Backend is running. At least one active schedule exists with seeded seats. |
| Steps | 1. Send `GET /api/schedules/{scheduleId}` for an active schedule.<br>2. Send `GET /api/schedules/{scheduleId}/seats`.<br>3. Review returned seat records. |
| Expected result | API returns `200 OK`. Seat response includes seat number, class, status, price modifier, display price, and hold expiry timestamp when applicable. |
| Actual result | TBD |
| Status | TBD |

### FTC-004: View Seat Availability for a Missing Schedule

| Field | Details |
| --- | --- |
| Test case ID | FTC-004 |
| Requirement/user story mapping | Error Scenarios: Missing schedule records return `404 Not Found`. |
| Preconditions | Backend is running. The selected schedule ID does not exist. |
| Steps | 1. Send `GET /api/schedules/999999/seats`.<br>2. Review the error response. |
| Expected result | API returns `404 Not Found` with a message indicating the schedule was not found. |
| Actual result | TBD |
| Status | TBD |

### FTC-005: Hold Available Seats for a Customer Booking

| Field | Details |
| --- | --- |
| Test case ID | FTC-005 |
| Requirement/user story mapping | Booking Holds: Customer can create a booking hold for one or more available seats. |
| Preconditions | Backend is running. Customer user exists. Active schedule exists with available seats. Passenger details or customer-owned passenger IDs are available. |
| Steps | 1. Send `POST /api/bookings` with customer ID, schedule ID, and one or more passenger-seat assignments for available seats.<br>2. Fetch the selected seats with `GET /api/schedules/{scheduleId}/seats`.<br>3. Review the booking response. |
| Expected result | API returns a successful booking hold. Booking status is `INITIATED`, a unique `TW` PNR is generated, selected seats are marked `HELD`, `heldUntil` is about 10 minutes in the future, and total amount equals base fare plus selected seat modifiers. |
| Actual result | TBD |
| Status | TBD |

### FTC-006: Hold Duplicate Seat in Same Booking Request

| Field | Details |
| --- | --- |
| Test case ID | FTC-006 |
| Requirement/user story mapping | Business Rules: The same seat cannot appear twice in one booking request. |
| Preconditions | Backend is running. Customer user exists. Active schedule exists with at least one available seat. |
| Steps | 1. Send `POST /api/bookings` with two passenger-seat assignments using the same seat ID.<br>2. Review the error response.<br>3. Fetch seat availability for the schedule. |
| Expected result | API returns `400 Bad Request` with a duplicate-seat validation message. No booking hold is created and the seat remains `AVAILABLE`. |
| Actual result | TBD |
| Status | TBD |

### FTC-007: Confirm Payment With Correct Amount

| Field | Details |
| --- | --- |
| Test case ID | FTC-007 |
| Requirement/user story mapping | Payment and Ticketing: Customer can submit demo payment for an initiated booking and receive ticket details. |
| Preconditions | Backend is running. An `INITIATED` booking exists with held seats. Payment amount matches booking total. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/payments` with the exact booking total, method, and reference.<br>2. Fetch booking details by ID or PNR.<br>3. Fetch selected seats. |
| Expected result | API returns `200 OK` with ticket details. Payment is recorded as `SUCCESS`, booking status changes to `CONFIRMED`, selected seats become `BOOKED`, and hold timestamps are cleared. |
| Actual result | TBD |
| Status | TBD |

### FTC-008: Confirm Payment With Incorrect Amount

| Field | Details |
| --- | --- |
| Test case ID | FTC-008 |
| Requirement/user story mapping | Business Rules: Payment amount must equal booking total. |
| Preconditions | Backend is running. An `INITIATED` booking exists with held seats. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/payments` with an amount different from the booking total.<br>2. Review the error response.<br>3. Fetch booking and seat details. |
| Expected result | API returns `400 Bad Request`. No successful payment is recorded, booking remains `INITIATED`, and selected seats remain `HELD` until expiry. |
| Actual result | TBD |
| Status | TBD |

### FTC-009: Generate E-Ticket Response After Successful Payment

| Field | Details |
| --- | --- |
| Test case ID | FTC-009 |
| Requirement/user story mapping | Payment and Ticketing: Ticket responses include booking ID, PNR, route or venue label, travel times, passengers, seats, total amount, and currency. |
| Preconditions | Backend is running. A booking has been successfully paid and confirmed. |
| Steps | 1. Send `GET /api/bookings/{bookingId}` or repeat `POST /api/bookings/{bookingId}/payments` for an already confirmed booking.<br>2. Review returned ticket or booking response fields. |
| Expected result | API returns confirmed booking or ticket details containing booking ID, PNR, route/venue label, departure and arrival times, passenger-seat rows, total amount, and currency. Duplicate payment call returns the existing confirmed ticket without creating another successful payment. |
| Actual result | TBD |
| Status | TBD |

### FTC-010: Generate E-Ticket for Missing Booking

| Field | Details |
| --- | --- |
| Test case ID | FTC-010 |
| Requirement/user story mapping | Error Scenarios: Missing booking records return `404 Not Found`. |
| Preconditions | Backend is running. The selected booking ID does not exist. |
| Steps | 1. Send `GET /api/bookings/999999`.<br>2. Send `POST /api/bookings/999999/payments` with any amount.<br>3. Review both error responses. |
| Expected result | API returns `404 Not Found` for the missing booking. No ticket or payment is generated. |
| Actual result | TBD |
| Status | TBD |

### FTC-011: Cancel Confirmed Booking

| Field | Details |
| --- | --- |
| Test case ID | FTC-011 |
| Requirement/user story mapping | Refunds and Cancellation: Support or Admin can cancel and refund confirmed bookings. |
| Preconditions | Backend is running. Confirmed booking exists with a successful payment. Support or admin actor credentials are available. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/refunds` as support or admin.<br>2. Fetch booking details.<br>3. Fetch seat availability for the schedule. |
| Expected result | API returns a refund response. Booking status changes to `CANCELLED`, booked seats are released to `AVAILABLE`, hold timestamps are cleared, a refund record is created, and an audit record is written. |
| Actual result | TBD |
| Status | TBD |

### FTC-012: Cancel Booking as Unauthorized Customer

| Field | Details |
| --- | --- |
| Test case ID | FTC-012 |
| Requirement/user story mapping | Refunds and Cancellation: Refunds can be processed only by `SUPPORT` or `ADMIN`. |
| Preconditions | Backend is running. Confirmed booking exists. Customer actor credentials are available. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/refunds` using a customer actor token or customer `X-Actor-User-Id`.<br>2. Review the error response.<br>3. Fetch booking details. |
| Expected result | API returns `403 Forbidden`. Booking remains `CONFIRMED`, seats remain `BOOKED`, and no refund record is created. |
| Actual result | TBD |
| Status | TBD |

### FTC-013: Apply Refund Policy More Than 24 Hours Before Departure

| Field | Details |
| --- | --- |
| Test case ID | FTC-013 |
| Requirement/user story mapping | Refund Policy: More than 24 hours before departure gives 90% refund with policy code `REFUND_90_MORE_THAN_24H`. |
| Preconditions | Backend is running. Confirmed booking exists for a departure more than 24 hours in the future. Support or admin actor credentials are available. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/refunds` as support or admin.<br>2. Review refund amount and policy code. |
| Expected result | Refund amount equals 90% of the successful payment amount. Policy code is `REFUND_90_MORE_THAN_24H`. Booking is cancelled and seats are released. |
| Actual result | TBD |
| Status | TBD |

### FTC-014: Apply Refund Policy for Non-Confirmed Booking

| Field | Details |
| --- | --- |
| Test case ID | FTC-014 |
| Requirement/user story mapping | Business Rules: Refunds can be processed only for confirmed bookings with a successful payment. |
| Preconditions | Backend is running. An `INITIATED` booking exists without a successful payment. Support or admin actor credentials are available. |
| Steps | 1. Send `POST /api/bookings/{bookingId}/refunds` as support or admin.<br>2. Review the error response.<br>3. Fetch booking details. |
| Expected result | API returns `400 Bad Request`. No refund is created, booking remains `INITIATED`, and held seats are not released by refund processing. |
| Actual result | TBD |
| Status | TBD |

### FTC-015: Create Operator Schedule

| Field | Details |
| --- | --- |
| Test case ID | FTC-015 |
| Requirement/user story mapping | Operator Portal: Operator can create schedules from existing routes; created schedules are active and receive generated seats. |
| Preconditions | Backend is running. Existing route ID is available. Departure time is before arrival time. |
| Steps | 1. Send `POST /api/schedules` with route ID, departure time, arrival time, base fare, and currency.<br>2. Fetch the created schedule.<br>3. Fetch seats for the created schedule. |
| Expected result | API creates an active schedule and returns schedule details. Seat inventory is generated with 20 seats: `N1` to `N4` as `PREMIUM` and `N5` to `N20` as `STANDARD`. |
| Actual result | TBD |
| Status | TBD |

### FTC-016: Create Operator Schedule With Invalid Time Range

| Field | Details |
| --- | --- |
| Test case ID | FTC-016 |
| Requirement/user story mapping | Business Rules: Schedule arrival time must be after departure time. |
| Preconditions | Backend is running. Existing route ID is available. |
| Steps | 1. Send `POST /api/schedules` with arrival time equal to or earlier than departure time.<br>2. Review the error response.<br>3. Search for schedules using the supplied route and departure date. |
| Expected result | API returns `400 Bad Request` with an invalid schedule time message. No schedule or generated seats are created. |
| Actual result | TBD |
| Status | TBD |

### FTC-017: View Admin Audit Logs

| Field | Details |
| --- | --- |
| Test case ID | FTC-017 |
| Requirement/user story mapping | Admin Panel and Audit: Admins can list audit logs for registration, payment success, and refund processing. |
| Preconditions | Backend is running. Admin actor credentials are available. At least one audited action has occurred. |
| Steps | 1. Send `GET /api/audit` as admin.<br>2. Review returned audit records. |
| Expected result | API returns `200 OK` with audit log entries containing actor, action, entity type, entity ID, message, and created timestamp. |
| Actual result | TBD |
| Status | TBD |

### FTC-018: View Admin Audit Logs as Non-Admin

| Field | Details |
| --- | --- |
| Test case ID | FTC-018 |
| Requirement/user story mapping | Business Rules: Admin-only endpoints require admin role. |
| Preconditions | Backend is running. Customer, support, or operator actor credentials are available. |
| Steps | 1. Send `GET /api/audit` using a non-admin actor token or non-admin `X-Actor-User-Id`.<br>2. Review the error response. |
| Expected result | API returns `403 Forbidden`. Audit records are not returned. |
| Actual result | TBD |
| Status | TBD |

