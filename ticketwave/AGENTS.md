# TicketWave AI Coding Instructions

These instructions apply to the entire TicketWave repository. Keep changes small, deterministic, and aligned with the existing `backend/`, `frontend/`, and `docs/` structure.

## Project Shape

- Backend: Java 21, Spring Boot, Maven, Spring Data JPA, Jakarta Bean Validation, H2 embedded database, JUnit 5, MockMvc, and JaCoCo.
- Frontend: Streamlit Python app in `frontend/` that communicates with the backend REST API.
- Do not introduce separate database software, external queues, paid payment gateways, or services that are required to run the local demo.
- Keep generated demo data deterministic so tests, screenshots, and walkthroughs are repeatable.

## Backend Standards

- Use Java 21 language features conservatively and keep code readable for a capstone team.
- Follow the existing package layout under `com.ticketwave`:
  - `controller` for HTTP endpoints and request/response mapping.
  - `service` for business rules, transactions, and orchestration.
  - `repository` for Spring Data JPA access only.
  - `entity` for JPA persistence models.
  - `dto` for API request and response payloads.
  - `exception` for business, not-found, validation, and global error handling.
  - `config` only for application configuration and deterministic seed data.
- Controllers must not expose JPA entities directly. Return DTOs or response wrappers.
- Keep booking, seat hold, payment, refund, operator, and admin logic in services, not controllers.
- Use `@Transactional` on service methods that modify bookings, seats, payments, refunds, or audit logs.
- Prefer constructor injection. Avoid field injection.
- Keep repositories focused on persistence queries; do not put business rules in repositories.

## H2 Database Usage

- Use embedded H2 for local development, demos, and tests. No separate database installation should be required.
- Keep H2 configuration in Spring configuration files and document any profile-specific behavior.
- Seed data must be deterministic: fixed routes, schedules, users, prices, seat layouts, and timestamps where practical.
- Do not rely on random IDs, wall-clock-dependent records, or non-repeatable data for demo flows.
- Avoid database-specific SQL unless it is compatible with H2 and covered by tests.

## REST API Conventions

- Prefix backend APIs with `/api`.
- Use lowercase, plural, noun-based resource paths:
  - `GET /api/schedules`
  - `GET /api/schedules/{scheduleId}/seats`
  - `POST /api/bookings`
  - `POST /api/bookings/{bookingId}/payments`
  - `POST /api/bookings/{bookingId}/refunds`
- Use path variables for resource identity and query parameters for filtering, searching, paging, and sorting.
- Use HTTP methods consistently: `GET` read, `POST` create/action, `PUT` replace, `PATCH` partial update, `DELETE` remove/cancel when supported.
- Return appropriate status codes: `200`, `201`, `204`, `400`, `404`, `409`, and `500`.
- Keep response shapes consistent across endpoints, especially for errors.

## Validation And Error Handling

- Validate inbound DTOs with Jakarta Bean Validation annotations such as `@NotNull`, `@NotBlank`, `@Email`, `@Positive`, `@Size`, and `@Future`.
- Add explicit service-level checks for business rules that annotations cannot express, such as duplicate holds, unavailable seats, expired holds, duplicate payments, invalid refund windows, or invalid role actions.
- Use domain exceptions such as `BusinessRuleException` and `NotFoundException` instead of returning nulls or leaking framework exceptions.
- Centralize error responses in `GlobalExceptionHandler`.
- Error responses should be clear enough for the Streamlit frontend to display without parsing stack traces.
- Never expose stack traces, SQL errors, secrets, or internal implementation details in API responses.

## Streamlit Frontend Standards

- Keep Streamlit screens task-focused and demo-friendly.
- The frontend should call backend APIs for search, seat selection, booking, payment, refund, operator, and admin workflows. Do not add mock-only paths for real product flows.
- Store short-lived UI selections, such as selected schedule, seats, booking, payment result, and ticket details, in `st.session_state`.
- Keep API base URL configurable, with a sensible local default.
- Display backend validation and business-rule errors clearly to the user.
- Avoid duplicating backend business logic in Streamlit. The frontend may format, filter display data, and manage UI state, but the backend remains the source of truth.

## Testing Requirements

- Add or update tests with behavior changes.
- Backend unit tests should cover service-layer business rules.
- Backend integration tests should cover REST API behavior with Spring Boot and MockMvc.
- Include tests for:
  - schedule search and filters.
  - seat availability.
  - booking holds and duplicate hold prevention.
  - hold expiry behavior.
  - payment confirmation and duplicate payment handling.
  - refund policy brackets and invalid refund attempts.
  - validation failures and not-found responses.
- Maintain a minimum 80% coverage target, measured by JaCoCo, with special attention to service-layer business logic.
- Run `mvn test` from `backend/` before reporting backend work complete.
- For frontend changes, run the Streamlit app when practical and verify the modified flow against the backend.

## Security And Configuration

- Do not hardcode secrets, API keys, passwords, tokens, or private credentials.
- Use environment variables or local-only ignored configuration for sensitive values.
- Demo credentials may exist only as deterministic capstone seed data and must be clearly non-production.
- Do not log secrets, payment-like data, or personally sensitive passenger details.
- Validate and sanitize user-controlled inputs before using them in queries, logs, or responses.

## Change Discipline

- Preserve existing architecture and naming unless a requested change requires otherwise.
- Keep DTO, entity, and API changes backward-compatible when possible.
- Update documentation when commands, ports, profiles, or demo flows change.
- Do not commit generated build output such as `target/`, coverage reports, caches, or virtual environments.
