# User Registration and Login Module

## Stack

- Backend: Java 21, Spring Boot, Spring MVC, Spring Data JPA, H2.
- Frontend: Streamlit pages in `frontend/app.py`.
- Password hashing: salted PBKDF2-HMAC-SHA256 using the JDK crypto APIs. BCrypt was not added because Maven dependency resolution for `spring-security-crypto` failed in this environment.

## REST Endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/register` | Register a user with first name, last name, email, mobile, username, password, confirm password, and role. |
| `POST` | `/api/login` | Login by username or email, with optional remember-me token lifetime. |
| `POST` | `/api/logout` | Deactivate the current auth session. |
| `GET` | `/api/profile` | Read the authenticated user profile. |
| `PUT` | `/api/profile` | Update first name, last name, email, and mobile number. |
| `POST` | `/api/change-password` | Change password using the current password. |
| `POST` | `/api/forgot-password` | Generate a reset token for a registered email. |
| `POST` | `/api/reset-password` | Reset password with a valid reset token. |
| `GET` | `/api/roles` | List RBAC roles. |
| `POST` | `/api/roles/assign` | Admin-only role assignment. |
| `PUT` | `/api/users/{id}/active` | Admin-only account activation/deactivation. |

## Notes

- Authenticated endpoints use `Authorization: Bearer {token}`.
- Existing demo actor headers and legacy demo tokens remain supported for the original booking/admin workflows.
- `auth-schema.sql` documents the database schema. Local development still uses Hibernate `ddl-auto=update`.
