# TicketWave Ticket Booking System

TicketWave is a full-stack capstone demo for route and event ticket booking. It includes a Java 21 Spring Boot backend, H2 embedded file database, Swagger UI, JUnit/MockMvc tests, JaCoCo coverage, and a Streamlit frontend.

## Run Backend

```powershell
cd ticketwave\backend
mvn spring-boot:run
```

Backend URLs:
- Backend API: `http://localhost:18080`
- Swagger UI: `http://localhost:18080/swagger-ui.html`
- H2 Console: `http://localhost:18080/h2-console`

H2 JDBC URL: `jdbc:h2:file:./data/ticketwave`

## Run Frontend

```powershell
cd ticketwave\frontend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
streamlit run app.py
```

Frontend URL:
- Streamlit: `http://localhost:8501`

## Demo Users

| Username | Password | Role |
| --- | --- | --- |
| `admin` | `admin123` | ADMIN |
| `operator` | `operator123` | OPERATOR |
| `support` | `support123` | SUPPORT |
| `customer` | `customer123` | CUSTOMER |

## Test Backend

```powershell
cd ticketwave\backend
mvn test
```

JaCoCo report:

```text
ticketwave/backend/target/site/jacoco/index.html
```

## Implemented Scope

- Registration and login with demo token response.
- Search for flight, bus, train, and event schedules.
- Schedule details and seat availability with display price.
- 10-minute booking hold.
- Demo payment confirmation and e-ticket response.
- Duplicate successful payment returns the existing confirmed ticket.
- Cancellation and refund policy: 90%, 50%, or 0%.
- Operator schedule creation and seat status updates.
- Support lookup by booking ID or PNR.
- Admin user and audit log views.
