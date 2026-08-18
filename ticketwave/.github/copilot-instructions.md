# GitHub Copilot Instructions

Follow the repository-level instructions in `AGENTS.md`.

For TicketWave work, prioritize:

- Java 21 Spring Boot backend standards with the existing layered packages: `controller`, `service`, `repository`, `entity`, `dto`, `exception`, and `config`.
- Streamlit frontend screens that call backend REST APIs instead of using mock-only product flows.
- Embedded H2 database usage so no separate database software is required.
- `/api` REST endpoints with lowercase, noun-based resource names.
- Jakarta Bean Validation, centralized exception handling, and user-displayable error responses.
- Unit and integration tests for behavior changes, with a minimum 80% JaCoCo coverage target.
- No hardcoded secrets or production credentials.
- Deterministic demo data for repeatable tests, screenshots, and presentations.
