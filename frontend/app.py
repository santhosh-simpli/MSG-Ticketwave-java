import datetime as dt
from decimal import Decimal, InvalidOperation
from typing import Any

import requests
import streamlit as st


DEFAULT_API_BASE = "http://localhost:18080"

DEMO_USERS = {
    "admin": {"password": "admin123", "user_id": 1, "role": "ADMIN"},
    "operator": {"password": "operator123", "user_id": 2, "role": "OPERATOR"},
    "support": {"password": "support123", "user_id": 3, "role": "SUPPORT"},
    "customer": {"password": "customer123", "user_id": 4, "role": "CUSTOMER"},
}

SEEDED_PASSENGERS = [
    {"passengerId": 1, "fullName": "Avery Stone", "dob": "1994-05-12", "idType": "PASSPORT", "idNumber": "P10001"},
    {"passengerId": 2, "fullName": "Maya Chen", "dob": "1992-09-02", "idType": "NATIONAL_ID", "idNumber": "N20002"},
    {"passengerId": 3, "fullName": "Jordan Rivera", "dob": "1988-01-24", "idType": "PASSPORT", "idNumber": "P30003"},
]


st.set_page_config(page_title="TicketWave", page_icon="TW", layout="wide")


def inject_theme() -> None:
    st.markdown(
        """
        <style>
        :root {
            --tw-bg: #f6f8fb;
            --tw-surface: #ffffff;
            --tw-surface-soft: #eef5ff;
            --tw-text: #172033;
            --tw-muted: #617087;
            --tw-line: #dbe4ef;
            --tw-blue: #1663d8;
            --tw-blue-dark: #0b3f94;
            --tw-teal: #0f9f9a;
            --tw-orange: #f28c28;
            --tw-green: #178a53;
            --tw-red: #c43d4b;
            --tw-shadow: 0 18px 42px rgba(23, 32, 51, 0.08);
        }

        html, body, [class*="stApp"] {
            background:
                radial-gradient(circle at top left, rgba(22, 99, 216, 0.10), transparent 32rem),
                linear-gradient(180deg, #f8fbff 0%, var(--tw-bg) 45%, #f4f7fb 100%);
            color: var(--tw-text);
        }

        .block-container {
            max-width: 1320px;
            padding-top: 2rem;
            padding-bottom: 3rem;
        }

        [data-testid="stSidebar"] {
            background: linear-gradient(180deg, #0f243d 0%, #142d4d 58%, #10243c 100%);
            border-right: 1px solid rgba(255, 255, 255, 0.08);
        }

        [data-testid="stSidebar"] * {
            color: rgba(255, 255, 255, 0.90);
        }

        [data-testid="stSidebar"] label,
        [data-testid="stSidebar"] .stCaptionContainer {
            color: rgba(255, 255, 255, 0.70) !important;
        }

        [data-testid="stSidebar"] input,
        [data-testid="stSidebar"] [data-baseweb="select"] > div {
            background: #ffffff;
            border-color: rgba(255, 255, 255, 0.24);
            color: #10243c !important;
        }

        [data-testid="stSidebar"] input *,
        [data-testid="stSidebar"] [data-baseweb="select"] * {
            color: #10243c !important;
        }

        [data-testid="stSidebar"] .stButton > button {
            background: linear-gradient(180deg, #ffffff, #eef5ff);
            border-color: rgba(255, 255, 255, 0.55);
            color: #10243c !important;
        }

        [data-testid="stSidebar"] .stButton > button * {
            color: #10243c !important;
        }

        .tw-sidebar-brand {
            padding: 0.35rem 0 1rem;
        }

        .tw-mark {
            display: inline-grid;
            width: 2.6rem;
            height: 2.6rem;
            margin-right: 0.7rem;
            place-items: center;
            border-radius: 0.8rem;
            background: linear-gradient(135deg, #35d0c8, #2d72ec 62%, #ff9b3d);
            color: white;
            font-weight: 800;
            box-shadow: 0 10px 24px rgba(53, 208, 200, 0.26);
            vertical-align: middle;
        }

        .tw-brand-name {
            display: inline-block;
            color: #ffffff;
            font-size: 1.35rem;
            font-weight: 800;
            letter-spacing: 0;
            vertical-align: middle;
        }

        .tw-brand-subtitle {
            margin-top: 0.6rem;
            color: rgba(255, 255, 255, 0.66);
            font-size: 0.88rem;
            line-height: 1.45;
        }

        .tw-hero {
            position: relative;
            overflow: hidden;
            margin: 0 0 1.2rem;
            padding: 1.65rem 1.75rem;
            border: 1px solid rgba(22, 99, 216, 0.12);
            border-radius: 0.95rem;
            background:
                linear-gradient(120deg, rgba(255, 255, 255, 0.95), rgba(239, 247, 255, 0.92)),
                linear-gradient(135deg, rgba(22, 99, 216, 0.16), rgba(15, 159, 154, 0.10));
            box-shadow: var(--tw-shadow);
        }

        .tw-hero::after {
            content: "";
            position: absolute;
            inset: auto -2rem -4rem auto;
            width: 18rem;
            height: 18rem;
            border: 1px solid rgba(22, 99, 216, 0.13);
            border-radius: 999px;
            background: radial-gradient(circle, rgba(15, 159, 154, 0.16), transparent 64%);
        }

        .tw-hero h1 {
            margin: 0;
            color: var(--tw-text);
            font-size: 2.35rem;
            line-height: 1.08;
            font-weight: 800;
            letter-spacing: 0;
        }

        .tw-hero p {
            max-width: 48rem;
            margin: 0.75rem 0 0;
            color: var(--tw-muted);
            font-size: 1.02rem;
            line-height: 1.55;
        }

        .tw-hero-grid {
            display: grid;
            grid-template-columns: 1fr auto;
            gap: 1.2rem;
            align-items: center;
            position: relative;
            z-index: 1;
        }

        .tw-status-strip {
            display: grid;
            grid-template-columns: repeat(3, minmax(7.5rem, 1fr));
            gap: 0.65rem;
            min-width: 26rem;
        }

        .tw-status-card {
            padding: 0.85rem 0.9rem;
            border: 1px solid rgba(22, 99, 216, 0.12);
            border-radius: 0.75rem;
            background: rgba(255, 255, 255, 0.82);
        }

        .tw-status-card strong {
            display: block;
            color: var(--tw-text);
            font-size: 1rem;
            line-height: 1.2;
        }

        .tw-status-card span {
            display: block;
            margin-top: 0.18rem;
            color: var(--tw-muted);
            font-size: 0.76rem;
            line-height: 1.25;
        }

        h1, h2, h3 {
            color: var(--tw-text);
            letter-spacing: 0;
        }

        div[data-testid="stMarkdownContainer"] h3 {
            margin-top: 0.5rem;
            padding-bottom: 0.35rem;
            border-bottom: 1px solid var(--tw-line);
            font-size: 1.3rem;
        }

        div[data-testid="stForm"],
        div[data-testid="stVerticalBlockBorderWrapper"] {
            border-color: var(--tw-line) !important;
            border-radius: 0.85rem !important;
            background: rgba(255, 255, 255, 0.88);
            box-shadow: 0 10px 26px rgba(23, 32, 51, 0.05);
        }

        div[data-testid="stMetric"] {
            padding: 0.75rem 0.85rem;
            border: 1px solid var(--tw-line);
            border-radius: 0.75rem;
            background: linear-gradient(180deg, #ffffff, #f8fbff);
        }

        [data-testid="stMetricLabel"] {
            color: var(--tw-muted);
            font-size: 0.78rem;
            font-weight: 700;
        }

        [data-testid="stMetricValue"] {
            color: var(--tw-blue-dark);
            font-weight: 800;
        }

        .stTabs {
            position: relative;
            margin-top: 0.55rem;
        }

        .stTabs::before,
        .stTabs::after {
            content: "";
            position: absolute;
            top: 0.3rem;
            z-index: 1;
            width: 1.6rem;
            height: 3.2rem;
            pointer-events: none;
        }

        .stTabs::before {
            left: 0;
            background: linear-gradient(90deg, var(--tw-bg), rgba(246, 248, 251, 0));
        }

        .stTabs::after {
            right: 0;
            background: linear-gradient(270deg, var(--tw-bg), rgba(246, 248, 251, 0));
        }

        .stTabs [role="tablist"] {
            gap: 0.45rem;
            min-height: 3.7rem;
            padding: 0.48rem;
            border: 1px solid rgba(22, 99, 216, 0.14);
            border-radius: 999px;
            background:
                linear-gradient(180deg, rgba(255, 255, 255, 0.94), rgba(242, 247, 255, 0.86)),
                rgba(255, 255, 255, 0.82);
            box-shadow:
                inset 0 1px 0 rgba(255, 255, 255, 0.92),
                0 14px 34px rgba(23, 32, 51, 0.08);
            backdrop-filter: blur(14px);
            overflow-x: auto;
            scrollbar-width: none;
        }

        .stTabs [role="tablist"]::-webkit-scrollbar {
            display: none;
        }

        .stTabs [data-testid="stTab"] {
            position: relative;
            z-index: 2;
            height: 2.75rem;
            min-width: max-content;
            padding: 0 1.05rem;
            border: 1px solid transparent;
            border-radius: 999px;
            color: #40506a;
            font-size: 0.92rem;
            font-weight: 800;
            letter-spacing: 0;
            transition:
                background 160ms ease,
                color 160ms ease,
                border-color 160ms ease,
                box-shadow 160ms ease,
                transform 160ms ease;
        }

        .stTabs [data-testid="stTab"] p {
            margin: 0;
            color: inherit;
            white-space: nowrap;
        }

        .stTabs [data-testid="stTab"]:hover {
            background: rgba(22, 99, 216, 0.08);
            border-color: rgba(22, 99, 216, 0.14);
            color: var(--tw-blue-dark);
        }

        .stTabs [data-testid="stTab"][aria-selected="true"] {
            border-color: rgba(255, 255, 255, 0.52) !important;
            background:
                linear-gradient(135deg, var(--tw-blue) 0%, #1976ed 48%, var(--tw-teal) 100%) !important;
            background-color: var(--tw-blue) !important;
            color: #ffffff !important;
            box-shadow:
                0 10px 22px rgba(22, 99, 216, 0.28),
                inset 0 1px 0 rgba(255, 255, 255, 0.28) !important;
            transform: translateY(-1px) !important;
        }

        .stTabs [data-testid="stTab"][aria-selected="true"] p {
            color: #ffffff !important;
        }

        .stTabs [data-baseweb="tab-highlight"],
        .stTabs [data-baseweb="tab-border"],
        .stTabs [data-testid="stTabHighlight"],
        .stTabs [data-testid="stTabBorder"],
        .stTabs .react-aria-SelectionIndicator {
            display: none;
        }

        .stTabs button[aria-label*="Scroll"],
        .stTabs button[title*="Scroll"] {
            z-index: 3;
            width: 2.4rem;
            height: 2.4rem;
            margin-top: 0.62rem;
            border: 1px solid rgba(22, 99, 216, 0.18);
            border-radius: 999px;
            background: rgba(255, 255, 255, 0.96);
            color: var(--tw-blue-dark);
            box-shadow: 0 10px 20px rgba(23, 32, 51, 0.10);
        }

        .stButton > button,
        .stFormSubmitButton > button {
            border: 1px solid rgba(22, 99, 216, 0.24);
            border-radius: 0.7rem;
            background: linear-gradient(180deg, #ffffff, #f3f7ff);
            color: var(--tw-blue-dark);
            font-weight: 800;
            box-shadow: 0 8px 18px rgba(22, 99, 216, 0.08);
        }

        .stButton > button:hover,
        .stFormSubmitButton > button:hover {
            border-color: var(--tw-blue);
            color: var(--tw-blue);
            transform: translateY(-1px);
        }

        .stButton > button[kind="primary"],
        .stFormSubmitButton > button[kind="primary"] {
            background: linear-gradient(135deg, var(--tw-blue), var(--tw-teal));
            color: white;
        }

        input, textarea, [data-baseweb="select"] > div {
            border-radius: 0.65rem !important;
        }

        [data-testid="stDataFrame"] {
            border: 1px solid var(--tw-line);
            border-radius: 0.85rem;
            overflow: hidden;
            box-shadow: 0 10px 26px rgba(23, 32, 51, 0.04);
        }

        [data-testid="stAlert"] {
            border-radius: 0.75rem;
            border: 1px solid rgba(23, 32, 51, 0.08);
        }

        [data-testid="stJson"] {
            border-radius: 0.75rem;
            overflow: hidden;
        }

        [data-testid="stToolbar"],
        [data-testid="stDecoration"],
        [data-testid="stStatusWidget"],
        [data-testid="stSkillsNudgeAnchor"],
        #MainMenu,
        footer {
            display: none !important;
        }

        hr {
            border-color: rgba(255, 255, 255, 0.14);
        }

        @media (max-width: 980px) {
            .tw-hero-grid {
                grid-template-columns: 1fr;
            }

            .tw-status-strip {
                min-width: 0;
                grid-template-columns: 1fr;
            }

            .tw-hero {
                padding: 1.25rem;
            }

            .tw-hero h1 {
                font-size: 1.85rem;
            }
        }
        </style>
        """,
        unsafe_allow_html=True,
    )


def init_state() -> None:
    defaults = {
        "has_searched": False,
        "results": [],
        "last_search_params": {},
        "selected_schedule": None,
        "seats": [],
        "selected_seat_ids": [],
        "booking": None,
        "ticket": None,
        "managed_booking": None,
        "refund": None,
        "auth": None,
    }
    for key, value in defaults.items():
        st.session_state.setdefault(key, value)


def api_base() -> str:
    return st.session_state.get("api_base", DEFAULT_API_BASE).rstrip("/")


def auth_headers(actor_user_id: int | None = None) -> dict[str, str]:
    headers: dict[str, str] = {}
    if actor_user_id:
        headers["X-Actor-User-Id"] = str(actor_user_id)
    auth = st.session_state.get("auth")
    if auth and auth.get("token"):
        headers["Authorization"] = f"Bearer {auth['token']}"
    return headers


def api(method: str, path: str, *, actor_user_id: int | None = None, **kwargs: Any) -> Any:
    headers = kwargs.pop("headers", {})
    headers.update(auth_headers(actor_user_id))
    response = requests.request(method, f"{api_base()}{path}", timeout=10, headers=headers, **kwargs)
    if response.status_code >= 400:
        try:
            payload = response.json()
            message = payload.get("message") or payload.get("error") or response.text
        except ValueError:
            message = response.text
        raise RuntimeError(message)
    if not response.text:
        return None
    return response.json()


def money(value: Any, currency: str = "USD") -> str:
    try:
        amount = Decimal(str(value))
    except (InvalidOperation, TypeError):
        amount = Decimal("0")
    symbol = "$" if currency == "USD" else f"{currency} "
    return f"{symbol}{amount:.2f}"


def format_time(value: str | None) -> str:
    if not value:
        return "-"
    return value.replace("T", " ")


def route_label(schedule: dict[str, Any]) -> str:
    route = schedule.get("route", {})
    if route.get("type") == "EVENT":
        return route.get("venue") or "Event"
    origin = route.get("origin") or "-"
    destination = route.get("destination") or "-"
    return f"{origin} to {destination}"


def schedule_summary(schedule: dict[str, Any]) -> dict[str, Any]:
    route = schedule.get("route", {})
    currency = schedule.get("currency", "USD")
    return {
        "Schedule ID": schedule.get("scheduleId"),
        "Type": route.get("type"),
        "Operator": route.get("operator"),
        "Route": route_label(schedule),
        "Departure": format_time(schedule.get("departureTime")),
        "Arrival": format_time(schedule.get("arrivalTime")),
        "Base fare": money(schedule.get("baseFare"), currency),
        "Lowest fare": money(schedule.get("lowestDisplayPrice"), currency),
        "Available seats": schedule.get("availableSeats"),
        "Status": schedule.get("status"),
    }


def seat_badge(status: str) -> str:
    return {
        "AVAILABLE": "Available",
        "HELD": "Held",
        "BOOKED": "Booked",
        "BLOCKED": "Blocked",
    }.get(status, status)


def show_callout(kind: str, message: str) -> None:
    getattr(st, kind)(message)


def app_header() -> None:
    st.markdown(
        """
        <section class="tw-hero">
            <div class="tw-hero-grid">
                <div>
                    <h1>TicketWave Operations</h1>
                    <p>
                        Search routes, manage seats, hold bookings, process demo payments,
                        and review operations from one connected booking console.
                    </p>
                </div>
                <div class="tw-status-strip" aria-label="TicketWave workflow summary">
                    <div class="tw-status-card">
                        <strong>Search</strong>
                        <span>Live schedules</span>
                    </div>
                    <div class="tw-status-card">
                        <strong>Select</strong>
                        <span>Seat inventory</span>
                    </div>
                    <div class="tw-status-card">
                        <strong>Confirm</strong>
                        <span>Ticket issued</span>
                    </div>
                </div>
            </div>
        </section>
        """,
        unsafe_allow_html=True,
    )


def sidebar() -> None:
    with st.sidebar:
        st.markdown(
            """
            <div class="tw-sidebar-brand">
                <span class="tw-mark">TW</span>
                <span class="tw-brand-name">TicketWave</span>
                <div class="tw-brand-subtitle">
                    Capstone booking console for search, seats, payments, refunds, and admin workflows.
                </div>
            </div>
            """,
            unsafe_allow_html=True,
        )
        st.text_input("Backend API", DEFAULT_API_BASE, key="api_base")
        if st.button("Check backend health", use_container_width=True):
            try:
                api("GET", "/actuator/health")
                st.success("Backend reachable")
            except Exception:
                try:
                    api("GET", "/api/search")
                    st.success("Backend reachable")
                except Exception as exc:
                    st.error(str(exc))

        st.divider()
        st.subheader("Demo actor")
        user_choice = st.selectbox("Login as", list(DEMO_USERS.keys()), index=0)
        password = st.text_input("Password", value=DEMO_USERS[user_choice]["password"], type="password")
        if st.button("Login", use_container_width=True):
            try:
                auth = api("POST", "/api/login", json={"username": user_choice, "password": password})
                st.session_state["auth"] = auth
                st.success(f"{auth['username']} ({auth['role']})")
            except Exception as exc:
                st.error(str(exc))
        auth = st.session_state.get("auth")
        if auth:
            st.caption(f"Active: {auth['username']} / {auth['role']} / user {auth['userId']}")


def valid_registration(first_name: str, last_name: str, email: str, mobile: str,
                       username: str, password: str, confirm: str) -> list[str]:
    errors: list[str] = []
    if not first_name.strip():
        errors.append("First name is required.")
    if not last_name.strip():
        errors.append("Last name is required.")
    if "@" not in email or "." not in email.split("@")[-1]:
        errors.append("Enter a valid email address.")
    if not mobile.isdigit() or not 10 <= len(mobile) <= 15:
        errors.append("Mobile number must contain 10 to 15 digits.")
    if not username.strip():
        errors.append("Username is required.")
    if len(password) < 6:
        errors.append("Password must be at least 6 characters.")
    if password != confirm:
        errors.append("Password and confirm password must match.")
    return errors


def account_screen() -> None:
    st.subheader("User Registration & Login")
    mode = st.session_state.setdefault("account_mode", "Login")
    cols = st.columns([1, 1, 1, 1])
    for label in ["Login", "Register", "Forgot Password", "Profile"]:
        if cols[["Login", "Register", "Forgot Password", "Profile"].index(label)].button(
            label,
            type="primary" if mode == label else "secondary",
            use_container_width=True,
        ):
            st.session_state["account_mode"] = label
            mode = label

    if mode == "Login":
        with st.form("full_login_form"):
            username = st.text_input("Username / Email", placeholder="santhosh or santhosh@example.com")
            password = st.text_input("Password", type="password")
            remember = st.checkbox("Remember me")
            login = st.form_submit_button("Login", use_container_width=True)
        if login:
            try:
                auth = api("POST", "/api/login", json={
                    "username": username.strip(),
                    "password": password,
                    "rememberMe": remember,
                })
                st.session_state["auth"] = auth
                st.success(f"Welcome {auth['username']}. Redirect role: {auth['role']}.")
            except Exception as exc:
                st.error(str(exc))
        st.caption("Not a user?")
        if st.button("Register here", use_container_width=True):
            st.session_state["account_mode"] = "Register"
            st.rerun()

    elif mode == "Register":
        with st.form("registration_form"):
            row1 = st.columns(2)
            first_name = row1[0].text_input("First Name")
            last_name = row1[1].text_input("Last Name")
            row2 = st.columns(2)
            email = row2[0].text_input("Email Address")
            mobile = row2[1].text_input("Mobile Number")
            row3 = st.columns(2)
            username = row3[0].text_input("Username")
            role = row3[1].selectbox("Role", ["USER", "MANAGER", "ADMIN"], index=0)
            row4 = st.columns(2)
            password = row4[0].text_input("Password", type="password")
            confirm = row4[1].text_input("Confirm Password", type="password")
            register = st.form_submit_button("Create account", use_container_width=True)
        if register:
            errors = valid_registration(first_name, last_name, email, mobile, username, password, confirm)
            if errors:
                for error in errors:
                    st.error(error)
            else:
                try:
                    created = api("POST", "/api/register", json={
                        "firstName": first_name.strip(),
                        "lastName": last_name.strip(),
                        "email": email.strip(),
                        "mobileNumber": mobile.strip(),
                        "username": username.strip(),
                        "password": password,
                        "confirmPassword": confirm,
                        "role": role,
                    })
                    st.success(f"Registration successful for {created['username']}. You can now log in.")
                    st.session_state["account_mode"] = "Login"
                    st.json(created)
                except Exception as exc:
                    st.error(str(exc))

    elif mode == "Forgot Password":
        left, right = st.columns(2)
        with left:
            st.markdown("**Request reset**")
            with st.form("forgot_form"):
                email = st.text_input("Registered email")
                request_reset = st.form_submit_button("Generate reset token", use_container_width=True)
            if request_reset:
                try:
                    result = api("POST", "/api/forgot-password", json={"email": email.strip()})
                    st.success(result["message"])
                    st.code(result["resetToken"])
                except Exception as exc:
                    st.error(str(exc))
        with right:
            st.markdown("**Reset password**")
            with st.form("reset_form"):
                token = st.text_input("Reset token")
                new_password = st.text_input("New password", type="password")
                confirm_password = st.text_input("Confirm new password", type="password")
                reset = st.form_submit_button("Reset password", use_container_width=True)
            if reset:
                try:
                    result = api("POST", "/api/reset-password", json={
                        "token": token.strip(),
                        "newPassword": new_password,
                        "confirmPassword": confirm_password,
                    })
                    st.success(result["message"])
                except Exception as exc:
                    st.error(str(exc))

    else:
        auth = st.session_state.get("auth")
        if not auth:
            st.info("Log in to view and update your profile.")
            return
        token = auth.get("token", "")
        profile = None
        if st.button("Load profile", use_container_width=True):
            try:
                profile = api("GET", "/api/profile", headers={"Authorization": f"Bearer {token}"})
                st.session_state["profile"] = profile
            except Exception as exc:
                st.error(str(exc))
        profile = st.session_state.get("profile") or profile
        if profile:
            st.markdown("**Profile**")
            with st.form("profile_form"):
                row1 = st.columns(2)
                first_name = row1[0].text_input("First Name", value=profile.get("firstName") or "")
                last_name = row1[1].text_input("Last Name", value=profile.get("lastName") or "")
                row2 = st.columns(2)
                email = row2[0].text_input("Email Address", value=profile.get("email") or "")
                mobile = row2[1].text_input("Mobile Number", value=profile.get("mobileNumber") or "")
                update = st.form_submit_button("Update profile", use_container_width=True)
            if update:
                try:
                    updated = api("PUT", "/api/profile", headers={"Authorization": f"Bearer {token}"}, json={
                        "firstName": first_name.strip(),
                        "lastName": last_name.strip(),
                        "email": email.strip(),
                        "mobileNumber": mobile.strip(),
                    })
                    st.session_state["profile"] = updated
                    st.success("Profile updated.")
                except Exception as exc:
                    st.error(str(exc))

        with st.form("change_password_form"):
            st.markdown("**Change password**")
            current = st.text_input("Current password", type="password")
            new_password = st.text_input("New password", type="password")
            confirm_password = st.text_input("Confirm new password", type="password")
            change = st.form_submit_button("Change password", use_container_width=True)
        if change:
            try:
                result = api("POST", "/api/change-password", headers={"Authorization": f"Bearer {token}"}, json={
                    "currentPassword": current,
                    "newPassword": new_password,
                    "confirmPassword": confirm_password,
                })
                st.success(result["message"])
            except Exception as exc:
                st.error(str(exc))

        if st.button("Logout", use_container_width=True):
            try:
                api("POST", "/api/logout", headers={"Authorization": f"Bearer {token}"}, json={"token": token})
                st.session_state["auth"] = None
                st.session_state["profile"] = None
                st.success("Logged out successfully.")
            except Exception as exc:
                st.error(str(exc))

        if auth.get("role") == "ADMIN":
            st.divider()
            st.markdown("**Admin role and account controls**")
            role_cols = st.columns(2)
            if role_cols[0].button("Load roles", use_container_width=True):
                try:
                    st.session_state["roles"] = api("GET", "/api/roles")
                except Exception as exc:
                    st.error(str(exc))
            if role_cols[1].button("Load users", use_container_width=True):
                try:
                    st.session_state["admin_users"] = api("GET", "/api/users", headers={"Authorization": f"Bearer {token}"})
                except Exception as exc:
                    st.error(str(exc))
            if st.session_state.get("roles"):
                st.dataframe(st.session_state["roles"], use_container_width=True)
            if st.session_state.get("admin_users"):
                st.dataframe(st.session_state["admin_users"], use_container_width=True)
            with st.form("assign_role_form"):
                assign_cols = st.columns(3)
                user_id = assign_cols[0].number_input("User ID", min_value=1, step=1)
                role_id = assign_cols[1].number_input("Role ID", min_value=1, step=1)
                active = assign_cols[2].checkbox("Active", value=True)
                assign = st.form_submit_button("Assign role and status", use_container_width=True)
            if assign:
                try:
                    assigned = api("POST", "/api/roles/assign", headers={"Authorization": f"Bearer {token}"}, json={
                        "userId": int(user_id),
                        "roleId": int(role_id),
                    })
                    api("PUT", f"/api/users/{int(user_id)}/active", headers={"Authorization": f"Bearer {token}"}, json={
                        "active": active,
                    })
                    st.success(f"Updated user {assigned['username']}.")
                except Exception as exc:
                    st.error(str(exc))


def search_screen() -> None:
    st.subheader("Search & Discovery")
    with st.form("search_form"):
        first = st.columns(4)
        route_type = first[0].selectbox("Route type", ["", "FLIGHT", "BUS", "TRAIN", "EVENT"])
        origin = first[1].text_input("Origin", placeholder="New York")
        destination = first[2].text_input("Destination", placeholder="Chicago")
        venue = first[3].text_input("Venue", placeholder="Madison Square Garden")

        second = st.columns(4)
        travel_date = second[0].date_input("Date", value=None)
        seat_class = second[1].selectbox("Class", ["", "FIRST", "PREMIUM", "STANDARD"])
        min_price = second[2].number_input("Min price", min_value=0.0, value=0.0, step=10.0)
        max_price = second[3].number_input("Max price", min_value=0.0, value=0.0, step=10.0)
        submitted = st.form_submit_button("Search schedules", use_container_width=True)

    if submitted:
        params: dict[str, Any] = {}
        if route_type:
            params["type"] = route_type
        if origin.strip():
            params["origin"] = origin.strip()
        if destination.strip():
            params["destination"] = destination.strip()
        if venue.strip():
            params["venue"] = venue.strip()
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
            st.session_state["selected_schedule"] = None
            st.session_state["seats"] = []
            st.session_state["selected_seat_ids"] = []
            result_count = len(st.session_state["results"])
            if result_count:
                show_callout("success", f"Found {result_count} schedules.")
            else:
                show_callout("warning", "No schedules matched those filters.")
        except Exception as exc:
            show_callout("error", str(exc))

    if st.session_state["results"]:
        st.dataframe([schedule_summary(item) for item in st.session_state["results"]], use_container_width=True)
    elif st.session_state.get("has_searched"):
        filters = st.session_state.get("last_search_params", {})
        st.warning("No schedules matched the current filters.")
        if filters:
            st.caption(f"Active filters: {filters}")
        st.caption("Demo schedules are seeded for October 5-8, 2026. Clear the date filter or use those dates to see results.")
    else:
        st.info("Run a search to load schedules from the backend.")


def results_screen() -> None:
    st.subheader("Schedule Results")
    results = st.session_state.get("results", [])
    if not results:
        st.info("No results loaded. Use Search & Discovery first.")
        return

    for schedule in results:
        summary = schedule_summary(schedule)
        with st.container(border=True):
            top = st.columns([3, 1, 1])
            top[0].markdown(f"**{summary['Type']} - {summary['Route']}**")
            top[0].caption(f"{summary['Operator']} | Schedule {summary['Schedule ID']} | {summary['Status']}")
            top[1].metric("Base fare", summary["Base fare"])
            top[2].metric("Available", summary["Available seats"])

            details = st.columns(4)
            details[0].write(f"Departure: {summary['Departure']}")
            details[1].write(f"Arrival: {summary['Arrival']}")
            details[2].write(f"Lowest fare: {summary['Lowest fare']}")
            if details[3].button("Load seats", key=f"load_seats_{schedule['scheduleId']}", use_container_width=True):
                try:
                    st.session_state["selected_schedule"] = api("GET", f"/api/schedules/{schedule['scheduleId']}")
                    st.session_state["seats"] = api("GET", f"/api/schedules/{schedule['scheduleId']}/seats")
                    st.session_state["selected_seat_ids"] = []
                    st.success("Schedule and seats loaded.")
                except Exception as exc:
                    st.error(str(exc))


def seat_map_screen() -> None:
    st.subheader("Seat Map & Selection")
    schedule = st.session_state.get("selected_schedule")
    if not schedule:
        st.info("Load seats from a schedule result first.")
        return

    st.caption(f"{route_label(schedule)} | {format_time(schedule.get('departureTime'))}")
    if st.button("Refresh seat map"):
        try:
            st.session_state["seats"] = api("GET", f"/api/schedules/{schedule['scheduleId']}/seats")
            st.success("Seat map refreshed.")
        except Exception as exc:
            st.error(str(exc))

    legend = st.columns(4)
    legend[0].success("Available")
    legend[1].warning("Held")
    legend[2].error("Booked")
    legend[3].info("Blocked")

    seats = st.session_state.get("seats", [])
    selected_ids: list[int] = []
    for row_start in range(0, len(seats), 4):
        cols = st.columns(4)
        for offset, seat in enumerate(seats[row_start:row_start + 4]):
            status = seat.get("status", "")
            disabled = status != "AVAILABLE"
            label = (
                f"{seat.get('seatNumber')} - {seat.get('seatClass')}\n\n"
                f"{money(seat.get('displayPrice'), schedule.get('currency', 'USD'))} | {seat_badge(status)}"
            )
            checked = cols[offset].checkbox(
                label,
                key=f"select_seat_{seat['seatId']}",
                value=seat["seatId"] in st.session_state.get("selected_seat_ids", []),
                disabled=disabled,
            )
            if checked and not disabled:
                selected_ids.append(seat["seatId"])

    st.session_state["selected_seat_ids"] = selected_ids
    selected = [seat for seat in seats if seat["seatId"] in selected_ids]
    total = sum(Decimal(str(seat["displayPrice"])) for seat in selected)
    cols = st.columns(2)
    cols[0].metric("Selected seats", len(selected))
    cols[1].metric("Estimated total", money(total, schedule.get("currency", "USD")))


def passenger_screen() -> None:
    st.subheader("Passenger Details")
    schedule = st.session_state.get("selected_schedule")
    selected_ids = st.session_state.get("selected_seat_ids", [])
    seats = [seat for seat in st.session_state.get("seats", []) if seat["seatId"] in selected_ids]
    if not schedule or not seats:
        st.info("Select available seats before entering passenger details.")
        return

    customer_id = st.number_input("Booking customer user ID", min_value=1, value=4, step=1)
    st.caption("Use seeded passengers for the demo customer, or enter a new passenger for a seat.")

    assignments: list[dict[str, Any]] = []
    with st.form("passenger_form"):
        for index, seat in enumerate(seats):
            st.markdown(f"**Seat {seat['seatNumber']} - {seat['seatClass']}**")
            mode_key = f"passenger_mode_{seat['seatId']}"
            mode = st.radio("Passenger source", ["Seeded passenger", "New passenger"], key=mode_key, horizontal=True)
            if mode == "Seeded passenger":
                seeded = st.selectbox(
                    "Passenger",
                    SEEDED_PASSENGERS,
                    index=index % len(SEEDED_PASSENGERS),
                    format_func=lambda item: f"{item['fullName']} ({item['idType']} {item['idNumber']})",
                    key=f"seeded_{seat['seatId']}",
                )
                assignments.append({"seatId": seat["seatId"], **seeded})
            else:
                cols = st.columns(4)
                name = cols[0].text_input("Full name", value=f"Passenger {seat['seatNumber']}", key=f"name_{seat['seatId']}")
                dob = cols[1].date_input("DOB", value=dt.date(1990, 1, 1), key=f"dob_{seat['seatId']}")
                id_type = cols[2].text_input("ID type", value="PASSPORT", key=f"id_type_{seat['seatId']}")
                id_number = cols[3].text_input("ID number", value=f"ID{seat['seatId']}", key=f"id_number_{seat['seatId']}")
                assignments.append({
                    "seatId": seat["seatId"],
                    "fullName": name,
                    "dob": dob.isoformat(),
                    "idType": id_type,
                    "idNumber": id_number,
                })
            st.divider()
        hold = st.form_submit_button("Hold selected seats", use_container_width=True)

    if hold:
        try:
            payload = {
                "userId": int(customer_id),
                "scheduleId": schedule["scheduleId"],
                "assignments": assignments,
            }
            st.session_state["booking"] = api("POST", "/api/bookings", json=payload)
            st.session_state["ticket"] = None
            st.success(f"Booking hold created. PNR {st.session_state['booking']['pnr']}")
            st.json(st.session_state["booking"])
            st.session_state["seats"] = api("GET", f"/api/schedules/{schedule['scheduleId']}/seats")
        except Exception as exc:
            st.error(str(exc))


def checkout_screen() -> None:
    st.subheader("Checkout & Payment")
    booking = st.session_state.get("booking")
    if not booking:
        st.info("Create a booking hold before checkout.")
        return

    st.dataframe(booking.get("items", []), use_container_width=True)
    st.metric("Total", money(booking.get("totalAmount")))

    with st.form("payment_form"):
        method = st.selectbox("Demo payment method", ["CARD", "UPI", "CASH_DEMO", "DEMO"])
        reference = st.text_input("Payment reference", value=f"DEMO-{booking['pnr']}")
        pay = st.form_submit_button("Confirm booking", use_container_width=True)

    if pay:
        try:
            payload = {
                "amount": booking["totalAmount"],
                "method": method,
                "reference": reference,
            }
            st.session_state["ticket"] = api("POST", f"/api/bookings/{booking['bookingId']}/payments", json=payload)
            st.success("Payment accepted and booking confirmed.")
            st.json(st.session_state["ticket"])
        except Exception as exc:
            st.error(str(exc))

    if st.session_state.get("ticket"):
        st.info("Confirmed e-ticket")
        st.json(st.session_state["ticket"])


def manage_booking_screen() -> None:
    st.subheader("Manage Booking")
    cols = st.columns([1, 1, 1])
    lookup_id = cols[0].text_input("Booking ID")
    lookup_pnr = cols[1].text_input("PNR")
    actor_id = cols[2].number_input("Lookup actor user ID", min_value=1, value=3, step=1)
    if st.button("Search booking", use_container_width=True):
        try:
            if lookup_id.strip():
                path = f"/api/bookings/{int(lookup_id.strip())}"
            elif lookup_pnr.strip():
                path = f"/api/bookings/pnr/{lookup_pnr.strip()}"
            else:
                raise RuntimeError("Enter a booking ID or PNR.")
            st.session_state["managed_booking"] = api("GET", path, actor_user_id=int(actor_id))
            st.session_state["refund"] = None
            st.success("Booking loaded.")
        except Exception as exc:
            st.error(str(exc))

    managed = st.session_state.get("managed_booking")
    if not managed:
        return

    st.json(managed)
    refund_actor = st.number_input("Support/Admin refund actor user ID", min_value=1, value=3, step=1)
    if st.button("Cancel and refund", type="primary", use_container_width=True):
        try:
            st.session_state["refund"] = api(
                "POST",
                f"/api/bookings/{managed['bookingId']}/refunds",
                json={"actorUserId": int(refund_actor)},
            )
            st.success(
                f"Refund processed: {money(st.session_state['refund']['refundAmount'])} "
                f"via {st.session_state['refund']['policyCode']}."
            )
            st.json(st.session_state["refund"])
        except Exception as exc:
            st.error(str(exc))


def operator_screen() -> None:
    st.subheader("Operator Portal")
    left, right = st.columns(2)

    with left:
        st.markdown("**Create schedule**")
        st.caption("Seeded route IDs: 1 SkyJet, 2 MetroLine, 3 RailExpress, 4 TicketWave Live.")
        with st.form("create_schedule_form"):
            route_id = st.number_input("Route ID", min_value=1, value=1, step=1)
            departure = st.datetime_input("Departure", value=dt.datetime.now() + dt.timedelta(days=7))
            arrival = st.datetime_input("Arrival", value=dt.datetime.now() + dt.timedelta(days=7, hours=2))
            base_fare = st.number_input("Base fare", min_value=0.01, value=100.0, step=5.0)
            currency = st.text_input("Currency", value="USD", max_chars=3)
            create = st.form_submit_button("Create schedule", use_container_width=True)
        if create:
            try:
                payload = {
                    "routeId": int(route_id),
                    "departureTime": departure.isoformat(timespec="seconds"),
                    "arrivalTime": arrival.isoformat(timespec="seconds"),
                    "baseFare": base_fare,
                    "currency": currency.upper(),
                }
                created = api("POST", "/api/schedules", json=payload)
                st.success(f"Schedule {created['scheduleId']} created with seeded seats.")
                st.json(created)
            except Exception as exc:
                st.error(str(exc))

    with right:
        st.markdown("**Update seat status**")
        with st.form("update_seat_form"):
            seat_id = st.number_input("Seat ID", min_value=1, value=1, step=1)
            status = st.selectbox("Status", ["AVAILABLE", "HELD", "BOOKED", "BLOCKED"])
            held_until = st.datetime_input("Held until", value=dt.datetime.now() + dt.timedelta(minutes=10))
            update = st.form_submit_button("Update seat", use_container_width=True)
        if update:
            try:
                payload: dict[str, Any] = {"status": status}
                if status == "HELD":
                    payload["heldUntil"] = held_until.isoformat(timespec="seconds")
                updated = api("PUT", f"/api/seats/{int(seat_id)}", json=payload)
                st.success(f"Seat {updated['seatNumber']} updated to {updated['status']}.")
                st.json(updated)
            except Exception as exc:
                st.error(str(exc))


def admin_screen() -> None:
    st.subheader("Admin Panel")
    actor_id = st.number_input("Admin actor user ID", min_value=1, value=1, step=1)
    cols = st.columns(2)
    if cols[0].button("Load users", use_container_width=True):
        try:
            st.session_state["admin_users"] = api("GET", "/api/users", actor_user_id=int(actor_id))
            st.success("Users loaded.")
        except Exception as exc:
            st.error(str(exc))
    if cols[1].button("Load audit logs", use_container_width=True):
        try:
            st.session_state["audit_logs"] = api("GET", "/api/audit", actor_user_id=int(actor_id))
            st.success("Audit logs loaded.")
        except Exception as exc:
            st.error(str(exc))

    if st.session_state.get("admin_users"):
        st.markdown("**Users**")
        st.dataframe(st.session_state["admin_users"], use_container_width=True)
    if st.session_state.get("audit_logs"):
        st.markdown("**Audit logs**")
        st.dataframe(st.session_state["audit_logs"], use_container_width=True)


def main() -> None:
    init_state()
    inject_theme()
    sidebar()
    app_header()

    tabs = st.tabs([
        "Account",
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
        account_screen()
    with tabs[1]:
        search_screen()
    with tabs[2]:
        results_screen()
    with tabs[3]:
        seat_map_screen()
    with tabs[4]:
        passenger_screen()
    with tabs[5]:
        checkout_screen()
    with tabs[6]:
        manage_booking_screen()
    with tabs[7]:
        operator_screen()
    with tabs[8]:
        admin_screen()


if __name__ == "__main__":
    main()
