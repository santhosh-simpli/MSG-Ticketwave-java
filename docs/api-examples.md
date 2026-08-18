# API Examples

These examples assume the backend is running at `http://localhost:8080`.

## Search

Search for active flight schedules from New York to Chicago:

```bash
curl "http://localhost:8080/api/search?type=FLIGHT&origin=New%20York&destination=Chicago&date=2026-10-05"
```

Search by price and seat class:

```bash
curl "http://localhost:8080/api/search?minPrice=100.00&maxPrice=250.00&seatClass=STANDARD"
```

## Booking

Create a booking hold. Replace `scheduleId` and `seatId` values with IDs returned from search and seat lookup responses.

```bash
curl -X POST "http://localhost:8080/api/bookings" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": 4,
    "scheduleId": 1,
    "assignments": [
      {
        "seatId": 13,
        "fullName": "Avery Stone",
        "dob": "1994-05-12",
        "idType": "PASSPORT",
        "idNumber": "P10001"
      }
    ]
  }'
```

Fetch a booking by ID:

```bash
curl "http://localhost:8080/api/bookings/1"
```

## Payment

Pay for a booking. Replace `1` with the booking ID and use the booking `totalAmount` as `amount`.

```bash
curl -X POST "http://localhost:8080/api/bookings/1/payments" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 180.00,
    "method": "CARD",
    "reference": "PAY-DEMO-001"
  }'
```

## Refund

Request a refund for a booking. `actorUserId` should be a user allowed to perform the refund action.

```bash
curl -X POST "http://localhost:8080/api/bookings/1/refunds" \
  -H "Content-Type: application/json" \
  -d '{
    "actorUserId": 4
  }'
```

