import datetime as dt
from decimal import Decimal

import requests
import streamlit as st


DEFAULT_API_BASE = "http://localhost:18080"
API_BASE = st.sidebar.text_input("Backend API", DEFAULT_API_BASE).rstrip("/")

st.session_state.setdefault("has_searched", False)
st.session_state.setdefault("last_search_params", {})


def api(method, path, **kwargs):
    response = requests.request(method, f"{API_BASE}{path}", timeout=10, **kwargs)
    if response.status_code >= 400:
        try:
            payload = response.json()
            message = payload.get("message") or payload.get("error") or response.text
        except ValueError:
            message = response.text or f"Backend endpoint not found: {API_BASE}{path}"
        raise RuntimeError(message)
    if response.text:
        return response.json()
    return None


def money(value):
    return f"${Decimal(str(value)):.2f}"


def actor_headers(actor_id):
    return {"X-Actor-User-Id": str(int(actor_id))}


st.set_page_config(page_title="TicketWave", layout="wide")
st.title("TicketWave")

tabs = st.tabs([
    "Search & Discovery",
    "Schedule Results",
    "Seat Map & Selection",
    "Passenger Details",
    "Checkout & Payment",
    "Manage Booking",
    "Operator Portal",
    "Admin Panel",
])

with tabs[0]:
    with st.form("search_form"):
        cols = st.columns(4)
        route_type = cols[0].selectbox("Type", ["", "FLIGHT", "BUS", "TRAIN", "EVENT"])
        origin = cols[1].text_input("Origin")
        destination = cols[2].text_input("Destination")
        venue = cols[3].text_input("Venue")
        cols2 = st.columns(4)
        travel_date = cols2[0].date_input("Date", value=None)
        seat_class = cols2[1].selectbox("Class", ["", "FIRST", "PREMIUM", "STANDARD"])
        min_price = cols2[2].number_input("Min price", min_value=0.0, value=0.0, step=10.0)
        max_price = cols2[3].number_input("Max price", min_value=0.0, value=0.0, step=10.0)
        submitted = st.form_submit_button("Search")
    if submitted:
        params = {}
        if route_type:
            params["type"] = route_type
        if origin:
            params["origin"] = origin
        if destination:
            params["destination"] = destination
        if venue:
            params["venue"] = venue
        if travel_date:
            params["date"] = travel_date.isoformat()
        if seat_class:
            params["seatClass"] = seat_class
        if min_price > 0:
            params["minPrice"] = min_price
        if max_price > 0:
            params["maxPrice"] = max_price
        try:
            st.session_state["results"] = api("GET", "/api/search", params=params)
            st.session_state["has_searched"] = True
            st.session_state["last_search_params"] = params
            result_count = len(st.session_state["results"])
            if result_count:
                st.success(f"{result_count} schedules found")
            else:
                st.warning("No schedules matched those filters.")
        except Exception as exc:
            st.error(str(exc))

with tabs[1]:
    results = st.session_state.get("results", [])
    if results:
        for schedule in results:
            route = schedule["route"]
            label = route["venue"] or f"{route['origin']} to {route['destination']}"
            cols = st.columns([3, 2, 2, 1, 1])
            cols[0].markdown(f"**{route['type']} - {label}**")
            cols[1].write(schedule["departureTime"].replace("T", " "))
            cols[2].write(f"From {money(schedule['lowestDisplayPrice'])}")
            cols[3].write(f"{schedule['availableSeats']} seats")
            if cols[4].button("Select", key=f"schedule_{schedule['scheduleId']}"):
                st.session_state["schedule"] = schedule
                st.session_state["seats"] = api("GET", f"/api/schedules/{schedule['scheduleId']}/seats")
                st.success("Schedule selected")
    else:
        if st.session_state.get("has_searched"):
            st.warning("No schedules matched the current filters.")
            filters = st.session_state.get("last_search_params", {})
            if filters:
                st.caption(f"Active filters: {filters}")
            st.caption("Demo schedules are seeded for October 5-8, 2026. Clear the date filter or use those dates to see results.")
        else:
            st.info("No search results yet.")

with tabs[2]:
    schedule = st.session_state.get("schedule")
    seats = st.session_state.get("seats", [])
    if schedule:
        st.subheader(f"Schedule {schedule['scheduleId']}")
        selected = []
        grid = st.columns(5)
        for index, seat in enumerate(seats):
            disabled = seat["status"] != "AVAILABLE"
            label = f"{seat['seatNumber']} {seat['seatClass']} {money(seat['displayPrice'])} [{seat['status']}]"
            if grid[index % 5].checkbox(label, key=f"seat_{seat['seatId']}", disabled=disabled):
                selected.append(seat)
        st.session_state["selected_seats"] = selected
        st.metric("Selected seats", len(selected))
    else:
        st.info("Select a schedule first.")

with tabs[3]:
    selected = st.session_state.get("selected_seats", [])
    if selected:
        user_id = st.number_input("Customer user ID", min_value=1, value=4, step=1)
        assignments = []
        with st.form("passenger_form"):
            for seat in selected:
                st.markdown(f"**Seat {seat['seatNumber']}**")
                cols = st.columns(4)
                name = cols[0].text_input("Full name", value=f"Passenger {seat['seatNumber']}", key=f"name_{seat['seatId']}")
                dob = cols[1].date_input("DOB", value=dt.date(1990, 1, 1), key=f"dob_{seat['seatId']}")
                id_type = cols[2].text_input("ID type", value="PASSPORT", key=f"idt_{seat['seatId']}")
                id_number = cols[3].text_input("ID number", value=f"ID{seat['seatId']}", key=f"idn_{seat['seatId']}")
                assignments.append({
                    "seatId": seat["seatId"],
                    "fullName": name,
                    "dob": dob.isoformat(),
                    "idType": id_type,
                    "idNumber": id_number,
                })
            hold = st.form_submit_button("Hold Seats")
        if hold:
            try:
                payload = {
                    "userId": int(user_id),
                    "scheduleId": st.session_state["schedule"]["scheduleId"],
                    "assignments": assignments,
                }
                st.session_state["booking"] = api("POST", "/api/bookings", json=payload, headers=actor_headers(user_id))
                st.success(f"Hold created: {st.session_state['booking']['pnr']}")
            except Exception as exc:
                st.error(str(exc))
    else:
        st.info("Select available seats first.")

with tabs[4]:
    booking = st.session_state.get("booking")
    if booking:
        st.json(booking)
        with st.form("payment_form"):
            method = st.selectbox("Payment method", ["CARD", "UPI", "CASH_DEMO"])
            reference = st.text_input("Reference", value=f"DEMO-{booking['bookingId']}")
            pay = st.form_submit_button(f"Pay {money(booking['totalAmount'])}")
        if pay:
            try:
                st.session_state["ticket"] = api("POST", f"/api/bookings/{booking['bookingId']}/payments",
                                                 json={"amount": booking["totalAmount"], "method": method, "reference": reference},
                                                 headers=actor_headers(booking["userId"]))
                st.success("Payment confirmed")
                st.json(st.session_state["ticket"])
            except Exception as exc:
                st.error(str(exc))
    else:
        st.info("Create a booking hold first.")

with tabs[5]:
    cols = st.columns(2)
    lookup_id = cols[0].text_input("Booking ID")
    lookup_pnr = cols[1].text_input("PNR")
    lookup_actor = st.number_input("Lookup actor user ID", min_value=1, value=4, step=1)
    if st.button("Lookup Booking"):
        try:
            path = f"/api/bookings/{lookup_id}" if lookup_id else f"/api/bookings/pnr/{lookup_pnr}"
            st.session_state["managed_booking"] = api("GET", path, headers=actor_headers(lookup_actor))
        except Exception as exc:
            st.error(str(exc))
    managed = st.session_state.get("managed_booking")
    if managed:
        st.json(managed)
        actor = st.number_input("Support/admin user ID", min_value=1, value=3, step=1)
        if st.button("Cancel & Refund"):
            try:
                refund = api("POST", f"/api/bookings/{managed['bookingId']}/refunds", json={"actorUserId": int(actor)},
                             headers=actor_headers(actor))
                st.success(f"Refund policy: {refund['policyCode']} amount {money(refund['refundAmount'])}")
                st.json(refund)
            except Exception as exc:
                st.error(str(exc))

with tabs[6]:
    with st.form("operator_schedule"):
        route_id = st.number_input("Route ID", min_value=1, value=1, step=1)
        departure = st.datetime_input("Departure", value=dt.datetime.now() + dt.timedelta(days=7))
        arrival = st.datetime_input("Arrival", value=dt.datetime.now() + dt.timedelta(days=7, hours=2))
        fare = st.number_input("Base fare", min_value=0.0, value=100.0, step=5.0)
        create = st.form_submit_button("Create Schedule")
    if create:
        try:
            created = api("POST", "/api/schedules", json={
                "routeId": int(route_id),
                "departureTime": departure.isoformat(),
                "arrivalTime": arrival.isoformat(),
                "baseFare": fare,
                "currency": "USD",
            }, headers=actor_headers(2))
            st.success(f"Schedule {created['scheduleId']} created")
            st.json(created)
        except Exception as exc:
            st.error(str(exc))
    with st.form("seat_update"):
        seat_id = st.number_input("Seat ID", min_value=1, value=1, step=1)
        status = st.selectbox("Status", ["AVAILABLE", "HELD", "BOOKED", "BLOCKED"])
        update = st.form_submit_button("Update Seat")
    if update:
        try:
            st.json(api("PUT", f"/api/seats/{int(seat_id)}", json={"status": status}, headers=actor_headers(2)))
        except Exception as exc:
            st.error(str(exc))

with tabs[7]:
    cols = st.columns(2)
    if cols[0].button("Load Users"):
        try:
            st.session_state["users"] = api("GET", "/api/users", headers=actor_headers(1))
        except Exception as exc:
            st.error(str(exc))
    if cols[1].button("Load Audit Logs"):
        try:
            st.session_state["audit"] = api("GET", "/api/audit", headers=actor_headers(1))
        except Exception as exc:
            st.error(str(exc))
    if "users" in st.session_state:
        st.dataframe(st.session_state["users"], use_container_width=True)
    if "audit" in st.session_state:
        st.dataframe(st.session_state["audit"], use_container_width=True)
