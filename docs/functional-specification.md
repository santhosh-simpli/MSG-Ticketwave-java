# TicketWave Functional Specification

## Purpose and Scope

TicketWave is a capstone ticket booking system for flights, buses, trains, and events. It provides a Java Spring Boot REST backend, an H2 embedded database, Swagger/OpenAPI UI, and a Streamlit frontend for demo workflows.

The implemented scope covers:

- User registration and login with demo-token authentication.
- Schedule search by route type, location, venue, date, price range, and seat class.
- Schedule details and seat availability with computed display pricing.
- Multi-passenger booking holds with PNR generation.
- Demo payment confirmation and e-ticket generation.
- Booking lookup by booking ID or PNR.
- Cancellation and refund processing by support or admin users.
- Operator schedule creation and seat status management.
- Admin user listing and audit log viewing.

Out of scope for the current implementation are production-grade authentication, real payment gateway integration, notifications, external inventory providers, distributed seat locking, and production database deployment.

## Actors

### Guest

- Can search active schedules.
- Can view schedule details and seat availability.
- Can register for an account.
- Can log in using username and password.

### Registered User

- Represents any persisted user account with one of the supported roles.
- Can authenticate and receive a demo token.
- May act according to the role assigned at registration or seed time.

### Customer

- Can create booking holds for available seats.
- Can provide passenger details or reuse existing passenger records that belong to the customer.
- Can submit demo payments for held bookings.
- Can receive e-ticket details after successful payment.
- Can view their own bookings when using a demo token or actor header.

### Operator

- Intended to manage schedules and operational seat status from the frontend operator portal.
- Can create schedules from existing routes.
- Can update seat status to `AVAILABLE`, `HELD`, `BOOKED`, or `BLOCKED`.
- Current backend endpoints for schedule and seat operations do not enforce an operator role check.

### Support

- Can look up bookings by booking ID or PNR.
- Can process refunds for confirmed bookings.
- Can view customer bookings for support workflows.

### Admin

- Can view users.
- Can view individual user records.
- Can view audit logs.
- Can process refunds.
- Can perform support-level booking lookup.

## Functional Modules

### Authentication and User Management

- Users register with username, password, email, and role.
- Passwords are stored as SHA-256 hashes.
- Login validates the supplied password and returns a demo token in the format `demo-token-{role}-{userId}`.
- Protected read/admin workflows accept either `Authorization: Bearer {demo-token}` or `X-Actor-User-Id`.
- Registration writes an audit record.

### Search and Catalog

- Search returns only active schedules.
- Supported route types are `FLIGHT`, `BUS`, `TRAIN`, and `EVENT`.
- Search filters include type, origin, destination, venue, departure date, minimum price, maximum price, and seat class.
- Schedule responses include route details, departure and arrival times, base fare, currency, available seat count, and lowest available display price.
- Seat responses include seat number, class, status, price modifier, computed display price, and hold expiry timestamp.

### Seat Management

- Seats can be `AVAILABLE`, `HELD`, `BOOKED`, or `BLOCKED`.
- Expired held seats are released back to `AVAILABLE` when search, seat lookup, or booking hold workflows run.
- New operator-created schedules are seeded with 20 seats:
  - `N1` to `N4` as `PREMIUM` with a 25.00 price modifier.
  - `N5` to `N20` as `STANDARD` with no price modifier.
- Initial demo schedules are seeded with 20 seats numbered `1A` through `5D`:
  - First 4 seats are `FIRST` with a 50.00 price modifier.
  - Next 8 seats are `PREMIUM` with a 20.00 price modifier.
  - Remaining seats are `STANDARD` with no price modifier.

### Booking Holds

- A booking hold is created for a customer, schedule, and one or more passenger-seat assignments.
- The schedule must be active.
- Each requested seat must exist, belong to the selected schedule, and be available.
- The same seat cannot appear twice in one booking request.
- Held seats receive a `heldUntil` timestamp 10 minutes from hold creation.
- Booking status starts as `INITIATED`.
- A unique PNR is generated with the prefix `TW` and an 8-character suffix.
- Booking total is the sum of schedule base fare plus each selected seat's price modifier.

### Payment and Ticketing

- Payment is demo-only and is recorded as `SUCCESS`.
- Payment amount must exactly match the booking total.
- Only `INITIATED` bookings can be paid.
- Successful payment converts held seats to `BOOKED`, clears hold timestamps, and changes booking status to `CONFIRMED`.
- Duplicate successful payment attempts return the existing confirmed ticket rather than creating another payment.
- The confirm endpoint auto-pays an initiated booking using a demo payment reference.
- Ticket responses include booking ID, PNR, route or venue label, departure and arrival times, passenger-seat rows, total amount, and currency.

### Booking Lookup and Support

- Bookings can be fetched by booking ID or PNR.
- Without an actor header or token, lookup endpoints return booking details directly for demo compatibility.
- With an actor header or token, access is restricted to the booking owner, support users, or admins.
- Unauthorized actor access returns a forbidden error.

### Refunds and Cancellation

- Refunds can be processed only by `SUPPORT` or `ADMIN`.
- Only confirmed bookings can be cancelled and refunded.
- A successful payment must exist before a refund can be processed.
- Refund processing creates a refund record, releases all booked seats to `AVAILABLE`, clears hold timestamps, sets booking status to `CANCELLED`, and writes an audit record.

Refund policy:

- More than 24 hours before departure: 90% refund, policy code `REFUND_90_MORE_THAN_24H`.
- Between 2 and 24 hours before departure, inclusive of 2 hours: 50% refund, policy code `REFUND_50_2_TO_24H`.
- Less than 2 hours before departure: 0% refund, policy code `REFUND_0_LESS_THAN_2H`.

### Operator Portal

- Frontend workflow supports schedule creation for existing route IDs.
- Frontend workflow supports direct seat status updates by seat ID.
- Created schedules are active by default and receive generated seats.

### Admin Panel and Audit

- Admins can list all users.
- Admins can fetch a user by ID.
- Admins can list audit logs.
- Audit actions currently include registration, payment success, and refund processing.

## Business Rules

- Usernames must be unique.
- Emails are unique at database level.
- Login uses the same generic invalid-credential message for missing username or wrong password.
- Search `minPrice` must be less than or equal to `maxPrice`.
- Schedule arrival time must be after departure time.
- Schedule creation requires an existing route.
- Seat hold update requires a future `heldUntil` when status is `HELD`.
- Held seats expire after 10 minutes and are lazily released.
- Booking requires at least one passenger-seat assignment.
- Booking seats must be available and must belong to the selected schedule.
- Passenger records referenced by ID must belong to the booking user.
- Payment amount must equal booking total.
- One successful payment is allowed per booking; duplicate payment calls are idempotent.
- Refund requires support or admin role.
- Admin-only endpoints require admin role.
- Booking lookup with actor context is allowed for support, admin, or the owning customer.

## API Summary

Base URL: `http://localhost:8080`

| Method | Path | Purpose | Primary Roles |
| --- | --- | --- | --- |
| `GET` | `/` | Basic application status | Public |
| `GET` | `/health` | Backend health status | Public |
| `POST` | `/api/register` | Register a user | Public |
| `POST` | `/api/login` | Authenticate and receive demo token | Public |
| `GET` | `/api/search` | Search active schedules | Public |
| `GET` | `/api/schedules/{id}` | Get schedule details | Public |
| `GET` | `/api/schedules/{id}/seats` | Get seat availability and prices | Public |
| `POST` | `/api/schedules` | Create schedule and generated seats | Operator workflow |
| `PUT` | `/api/seats/{id}` | Update seat status | Operator workflow |
| `POST` | `/api/bookings` | Create a booking hold | Customer |
| `GET` | `/api/bookings/{id}` | Fetch booking by ID | Owner, Support, Admin; public fallback |
| `GET` | `/api/bookings/pnr/{pnr}` | Fetch booking by PNR | Owner, Support, Admin; public fallback |
| `POST` | `/api/bookings/{id}/payments` | Submit demo payment and generate ticket | Customer |
| `PUT` | `/api/bookings/{id}/confirm` | Auto-confirm with demo payment | Customer/demo |
| `POST` | `/api/bookings/{id}/refunds` | Cancel and refund booking | Support, Admin |
| `GET` | `/api/users/{id}` | Get user details | Admin |
| `GET` | `/api/users` | List users | Admin |
| `GET` | `/api/audit` | List audit logs | Admin |

Error responses use:

```json
{
  "timestamp": "2026-08-17T10:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Business or validation message",
  "path": "/api/example"
}
```

## Database Summary

TicketWave uses embedded H2 file mode at `jdbc:h2:file:./data/ticketwave;AUTO_SERVER=TRUE`. Hibernate `ddl-auto` is set to `update`, and SQL initialization is disabled because deterministic seed data is loaded by `DataSeeder`.

Primary entities:

| Entity/Table | Purpose | Key Fields and Relationships |
| --- | --- | --- |
| `app_user` | User accounts and roles | `userId`, unique `username`, unique `email`, `passwordHash`, `role`, `createdAt` |
| `passenger` | Passenger profiles tied to users | `passengerId`, many-to-one `user`, `fullName`, `dob`, `idType`, `idNumber` |
| `route` | Transport/event route definitions | `routeId`, `operator`, `type`, `origin`, `destination`, `venue`, `duration` |
| `schedule` | Dated inventory for a route | `scheduleId`, many-to-one `route`, `departureTime`, `arrivalTime`, `baseFare`, `currency`, `status` |
| `seat` | Seat inventory per schedule | `seatId`, many-to-one `schedule`, `seatNumber`, `seatClass`, `status`, `priceModifier`, `heldUntil`; unique per schedule and seat number |
| `booking` | Customer booking header | `bookingId`, many-to-one `user`, many-to-one `schedule`, unique `pnr`, `bookingTime`, `status`, `totalAmount` |
| `booking_item` | Passenger and seat rows for a booking | `itemId`, many-to-one `booking`, many-to-one `seat`, many-to-one `passenger`, `fare` |
| `payment` | Demo payment record | `paymentId`, many-to-one `booking`, `amount`, `method`, `reference`, `status`, `paidAt` |
| `refund` | Refund record | `refundId`, many-to-one `payment`, `amount`, `policyCode`, `processedBy`, `processedAt` |
| `audit_log` | Administrative audit trail | `auditId`, `actorUserId`, `action`, `entityType`, `entityId`, `message`, `createdAt` |

Seed data:

- Users: `admin/admin123`, `operator/operator123`, `support/support123`, `customer/customer123`.
- Customer passengers: Avery Stone, Maya Chen, and Jordan Rivera.
- Routes: SkyJet flight, MetroLine bus, RailExpress train, and TicketWave Live event.
- Four active schedules dated October 5 through October 8, 2026.
- 20 available seats per seeded schedule.

## Error Scenarios

- Invalid JSON, missing required fields, malformed query values, invalid enum values, or validation failures return `400 Bad Request`.
- Business rule failures return `400 Bad Request`, including duplicate username, unavailable seats, duplicate seats in one request, inactive schedule, invalid price range, invalid schedule times, incorrect payment amount, invalid payment state, or invalid refund state.
- Missing records return `404 Not Found`, including missing user, route, schedule, seat, booking, passenger, or PNR.
- Missing actor credentials, invalid demo token, unknown actor, insufficient role, or unauthorized booking lookup returns `403 Forbidden`.
- Unexpected server failures return `500 Internal Server Error` with a generic message.
- The API does not expose stack traces, SQL errors, or internal exception details in normal error responses.

## Assumptions and Limitations

- The application is a local demo and capstone implementation, not a production ticketing platform.
- Authentication is demo-token based and is not a secure JWT/OAuth/session implementation.
- Payment is simulated; no card, UPI, bank, gateway, capture, settlement, or chargeback workflow is implemented.
- Seat locking is handled in a single application/database context with lazy hold expiry; it is not designed for distributed concurrency.
- Operator schedule and seat endpoints are available but do not currently enforce an operator role check in the backend.
- Booking lookup without actor context is allowed by the backend for demo compatibility.
- Refunds are calculated from current server time and schedule departure time.
- H2 file storage is suitable for local development and demos only.
- Demo data is deterministic only on an empty database; existing H2 data is preserved between runs.
- No email, SMS, push notification, PDF ticket, or external identity integration is implemented.
