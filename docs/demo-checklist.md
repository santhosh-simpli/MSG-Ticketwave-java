# TicketWave Demo Checklist

Use this checklist for the final TicketWave demo run. Backend validation was performed against `http://127.0.0.1:8081` because local port `8080` was occupied; update the Streamlit sidebar Backend API field if using a non-default backend port.

## Environment

- [ ] Backend tests pass from `ticketwave/backend` with `mvn test`.
- [ ] Spring Boot backend is running.
- [ ] Streamlit frontend is running.

Screenshot placeholder:

![Environment running](screenshots/demo-01-environment.png)

## Search Seeded Schedules

- [ ] Open Search & Discovery.
- [ ] Search for `FLIGHT` from `New York` to `Chicago` on `2026-10-05`.
- [ ] Confirm the seeded `SkyJet TW101` schedule is returned.

Screenshot placeholder:

![Search seeded schedules](screenshots/demo-02-search-seeded-schedules.png)

## Seat Statuses

- [ ] Select the returned schedule.
- [ ] Confirm seats show status labels such as `AVAILABLE`, `HELD`, or `BOOKED`.
- [ ] Confirm unavailable seats cannot be selected.

Screenshot placeholder:

![Seat status map](screenshots/demo-03-seat-statuses.png)

## Booking Hold And PNR

- [ ] Select an available seat.
- [ ] Enter passenger details.
- [ ] Hold seats.
- [ ] Confirm the booking hold returns a PNR.
- [ ] Return to the seat map and confirm the selected seat changes to `HELD`.

Screenshot placeholder:

![Booking hold PNR](screenshots/demo-04-booking-hold-pnr.png)

## Payment Confirmation

- [ ] Open Checkout & Payment.
- [ ] Submit demo payment for the held booking.
- [ ] Confirm booking status is `CONFIRMED`.
- [ ] Return to the seat map and confirm the selected seat changes to `BOOKED`.

Screenshot placeholder:

![Payment confirmation](screenshots/demo-05-payment-confirmation.png)

## Refund And Seat Release

- [ ] Open Manage Booking.
- [ ] Look up the booking by booking ID or PNR.
- [ ] Run Cancel & Refund as support/admin.
- [ ] Confirm booking status is `CANCELLED`.
- [ ] Confirm refund policy and amount are shown.
- [ ] Return to the seat map and confirm released seats are `AVAILABLE`.

Screenshot placeholder:

![Refund seat release](screenshots/demo-06-refund-seat-release.png)

## Audit Log

- [ ] Open Admin Panel.
- [ ] Load Audit Logs as admin.
- [ ] Confirm `REFUND_PROCESSED` is recorded for the refunded booking.
- [ ] Confirm actor user ID reflects the support/admin refund actor.

Screenshot placeholder:

![Audit log refund activity](screenshots/demo-07-audit-log-refund.png)
