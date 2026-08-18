package com.ticketwave;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.*;
import com.ticketwave.exception.BusinessRuleException;
import com.ticketwave.exception.ForbiddenException;
import com.ticketwave.repository.*;
import com.ticketwave.service.BookingService;
import com.ticketwave.service.CatalogService;
import com.ticketwave.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class TicketWaveServiceTests {
    @Autowired
    CatalogService catalogService;
    @Autowired
    BookingService bookingService;
    @Autowired
    ScheduleRepository scheduleRepository;
    @Autowired
    SeatRepository seatRepository;
    @Autowired
    UserRepository userRepository;
    @Autowired
    PassengerRepository passengerRepository;
    @Autowired
    RouteRepository routeRepository;
    @Autowired
    BookingRepository bookingRepository;
    @Autowired
    PaymentRepository paymentRepository;
    @Autowired
    AuditLogRepository auditLogRepository;
    @Autowired
    UserService userService;
    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    void deterministicDemoSeedDataHasRequiredUsersRoutesSchedulesSeatsAndPassengers() {
        assertThat(userRepository.findAll())
                .extracting(User::getUsername, User::getRole, User::getCreatedAt)
                .containsExactlyInAnyOrder(
                        tuple("admin", Role.ADMIN, LocalDateTime.of(2026, 1, 1, 9, 0)),
                        tuple("operator", Role.OPERATOR, LocalDateTime.of(2026, 1, 1, 9, 0)),
                        tuple("support", Role.SUPPORT, LocalDateTime.of(2026, 1, 1, 9, 0)),
                        tuple("customer", Role.CUSTOMER, LocalDateTime.of(2026, 1, 1, 9, 0)));
        assertThat(userRepository.findAll()).extracting(User::getUserId).containsExactly(1L, 2L, 3L, 4L);
        assertThat(routeRepository.findAll())
                .extracting(Route::getType)
                .containsExactlyInAnyOrder(RouteType.FLIGHT, RouteType.BUS, RouteType.TRAIN, RouteType.EVENT);
        assertThat(routeRepository.findAll()).extracting(Route::getRouteId).containsExactly(1L, 2L, 3L, 4L);
        assertThat(scheduleRepository.findAll())
                .hasSize(4)
                .extracting(Schedule::getDepartureTime)
                .containsExactlyInAnyOrder(
                        LocalDateTime.of(2026, 10, 5, 9, 0),
                        LocalDateTime.of(2026, 10, 6, 8, 0),
                        LocalDateTime.of(2026, 10, 7, 7, 0),
                        LocalDateTime.of(2026, 10, 8, 19, 0));
        assertThat(scheduleRepository.findAll()).extracting(Schedule::getScheduleId).containsExactly(1L, 2L, 3L, 4L);
        scheduleRepository.findAll().forEach(schedule -> {
            List<Seat> seats = seatRepository.findByScheduleScheduleIdOrderBySeatNumber(schedule.getScheduleId());
            assertThat(seats).hasSize(20);
            assertThat(seats).extracting(Seat::getSeatClass).contains("FIRST", "PREMIUM", "STANDARD");
            assertThat(seats).extracting(Seat::getSeatNumber).contains("1A", "1D", "5A", "5D");
        });
        assertThat(passengerRepository.findAll())
                .extracting(Passenger::getFullName)
                .containsExactlyInAnyOrder("Avery Stone", "Maya Chen", "Jordan Rivera");
        assertThat(passengerRepository.findAll()).extracting(Passenger::getPassengerId).containsExactly(1L, 2L, 3L);
    }

    @Test
    void searchFiltersReturnFlightResultsWithMockMvc() throws Exception {
        mockMvc.perform(get("/api/search").param("type", "FLIGHT").param("origin", "New York"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].route.type").value("FLIGHT"))
                .andExpect(jsonPath("$[0].route.origin").value("New York"));
    }

    @Test
    void seatAvailabilityIncludesDisplayPrice() {
        Schedule schedule = firstSchedule(RouteType.BUS);
        List<SeatResponse> seats = catalogService.seats(schedule.getScheduleId());

        assertThat(seats).hasSize(20);
        assertThat(seats).allSatisfy(seat -> assertThat(seat.status()).isEqualTo(SeatStatus.AVAILABLE));
        assertThat(seats.getFirst().displayPrice()).isEqualByComparingTo(schedule.getBaseFare().add(seats.getFirst().priceModifier()));
    }

    @Test
    void bookingHoldMarksSeatsHeldAndCalculatesTotal() {
        BookingResponse booking = createHold(RouteType.TRAIN, 2);

        assertThat(booking.status()).isEqualTo(BookingStatus.INITIATED);
        assertThat(booking.pnr()).matches("TW[A-Z2-9]{8}");
        assertThat(booking.items()).hasSize(2);
        assertThat(booking.totalAmount()).isGreaterThan(BigDecimal.ZERO);
        booking.items().forEach(item -> {
            Seat seat = seatRepository.findById(item.seatId()).orElseThrow();
            assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
            assertThat(seat.getHeldUntil()).isAfter(LocalDateTime.now().plusMinutes(9));
        });
    }

    @Test
    void bookingHoldFailsWhenSeatUnavailable() {
        Schedule schedule = firstSchedule(RouteType.FLIGHT);
        Seat seat = firstSeat(schedule);
        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.save(seat);

        BookingCreateRequest request = new BookingCreateRequest(customerId(), schedule.getScheduleId(),
                List.of(assignment(seat.getSeatId(), "Blocked Passenger")));

        assertThatThrownBy(() -> bookingService.hold(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void bookingRestApisCreateHoldAndFetchById() throws Exception {
        Schedule schedule = firstSchedule(RouteType.EVENT);
        Seat seat = firstSeat(schedule);
        BookingCreateRequest request = new BookingCreateRequest(customerId(), schedule.getScheduleId(),
                List.of(assignment(seat.getSeatId(), "Api Passenger")));

        String createdJson = mockMvc.perform(post("/api/bookings")
                        .header("X-Actor-User-Id", customerId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INITIATED"))
                .andExpect(jsonPath("$.pnr").exists())
                .andExpect(jsonPath("$.items[0].seatId").value(seat.getSeatId()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        BookingResponse created = objectMapper.readValue(createdJson, BookingResponse.class);

        mockMvc.perform(get("/api/bookings/{id}", created.bookingId()).header("X-Actor-User-Id", customerId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(created.bookingId()))
                .andExpect(jsonPath("$.pnr").value(created.pnr()));
    }

    @Test
    void paymentConfirmationBooksSeatsAndDuplicatePaymentReturnsExistingTicket() {
        BookingResponse booking = createHold(RouteType.FLIGHT, 1);

        TicketResponse ticket = bookingService.pay(booking.bookingId(),
                new PaymentRequest(booking.totalAmount(), "CARD", "PAY-001"));
        TicketResponse duplicate = bookingService.pay(booking.bookingId(),
                new PaymentRequest(booking.totalAmount(), "CARD", "PAY-001-DUP"));

        assertThat(ticket.bookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(duplicate.bookingId()).isEqualTo(ticket.bookingId());
        assertThat(paymentRepository.findByBookingBookingId(booking.bookingId())).hasSize(1);
        Seat seat = seatRepository.findById(ticket.passengersAndSeats().getFirst().seatId()).orElseThrow();
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void paymentAndConfirmRestApisReturnETicketsAndRemainIdempotent() throws Exception {
        BookingResponse booking = createHold(RouteType.TRAIN, 2);

        String paidJson = mockMvc.perform(post("/api/bookings/{id}/payments", booking.bookingId())
                        .header("X-Actor-User-Id", customerId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(booking.totalAmount(), "UPI", "DEMO-REF-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pnr").value(booking.pnr()))
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.route").value("Seattle to Portland"))
                .andExpect(jsonPath("$.departureTime").exists())
                .andExpect(jsonPath("$.arrivalTime").exists())
                .andExpect(jsonPath("$.passengersAndSeats[0].passengerName").exists())
                .andExpect(jsonPath("$.passengersAndSeats[0].seatNumber").exists())
                .andExpect(jsonPath("$.amount").value(booking.totalAmount().doubleValue()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        TicketResponse paid = objectMapper.readValue(paidJson, TicketResponse.class);

        mockMvc.perform(put("/api/bookings/{id}/confirm", booking.bookingId()).header("X-Actor-User-Id", customerId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(paid.bookingId()))
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.passengersAndSeats.length()").value(2));

        assertThat(paymentRepository.findByBookingBookingId(booking.bookingId())).hasSize(1);
        paid.passengersAndSeats().forEach(item -> {
            Seat seat = seatRepository.findById(item.seatId()).orElseThrow();
            assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
            assertThat(seat.getHeldUntil()).isNull();
        });
    }

    @Test
    void refundPolicyReturns90PercentMoreThan24HoursBeforeDeparture() {
        BookingResponse booking = paidBookingWithDeparture(RouteType.FLIGHT, LocalDateTime.now().plusHours(30));

        RefundResponse refund = bookingService.refund(booking.bookingId(), new RefundRequest(adminId()));

        assertThat(refund.policyCode()).isEqualTo("REFUND_90_MORE_THAN_24H");
        assertThat(refund.refundAmount()).isEqualByComparingTo(booking.totalAmount().multiply(new BigDecimal("0.90")));
        assertSeatsReleasedAndAuditWritten(refund);
    }

    @Test
    void refundPolicyReturns50PercentBetween2And24HoursBeforeDeparture() {
        BookingResponse booking = paidBookingWithDeparture(RouteType.BUS, LocalDateTime.now().plusHours(3));

        RefundResponse refund = bookingService.refund(booking.bookingId(), new RefundRequest(adminId()));

        assertThat(refund.policyCode()).isEqualTo("REFUND_50_2_TO_24H");
        assertThat(refund.refundAmount()).isEqualByComparingTo(booking.totalAmount().multiply(new BigDecimal("0.50")));
        assertSeatsReleasedAndAuditWritten(refund);
    }

    @Test
    void refundPolicyReturnsZeroLessThan2HoursBeforeDeparture() {
        BookingResponse booking = paidBookingWithDeparture(RouteType.EVENT, LocalDateTime.now().plusMinutes(90));

        RefundResponse refund = bookingService.refund(booking.bookingId(), new RefundRequest(adminId()));

        assertThat(refund.policyCode()).isEqualTo("REFUND_0_LESS_THAN_2H");
        assertThat(refund.refundAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertSeatsReleasedAndAuditWritten(refund);
    }

    @Test
    void expiredHoldReleaseMakesSeatAvailable() {
        Schedule schedule = firstSchedule(RouteType.TRAIN);
        Seat seat = firstSeat(schedule);
        seat.setStatus(SeatStatus.HELD);
        seat.setHeldUntil(LocalDateTime.now().minusMinutes(1));
        seatRepository.save(seat);

        List<SeatResponse> seats = catalogService.seats(schedule.getScheduleId());

        assertThat(seats.stream().filter(response -> response.seatId().equals(seat.getSeatId())).findFirst().orElseThrow().status())
                .isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void userRegistrationLoginLookupAndAuditApisWork() {
        UserResponse registered = userService.register(new RegisterRequest("newuser", "secret", "newuser@ticketwave.local", Role.CUSTOMER));

        LoginResponse login = userService.login(new LoginRequest("newuser", "secret"));

        assertThat(login.token()).contains("demo-token-customer");
        assertThat(userService.getUser(adminId(), registered.userId()).email()).isEqualTo("newuser@ticketwave.local");
        assertThat(userService.users(adminId())).extracting(UserResponse::username).contains("newuser", "admin");
        assertThat(userService.auditLogs(adminId())).anySatisfy(log -> assertThat(log.action()).isEqualTo("REGISTER"));
        assertThatThrownBy(() -> userService.users(supportId()))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("SUPPORT");
        assertThatThrownBy(() -> userService.register(new RegisterRequest("newuser", "secret", "again@ticketwave.local", Role.CUSTOMER)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Username already exists");
        assertThatThrownBy(() -> userService.login(new LoginRequest("newuser", "bad")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid username or password");
        assertThatThrownBy(() -> userService.register(new RegisterRequest("newadmin", "secret", "admin2@ticketwave.local", Role.ADMIN)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Public registration");
    }

    @Test
    void registerAndLoginRestApisReturnUserAndDemoToken() throws Exception {
        RegisterRequest register = new RegisterRequest("apiuser", "secret", "apiuser@ticketwave.local", Role.CUSTOMER);

        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("apiuser"))
                .andExpect(jsonPath("$.email").value("apiuser@ticketwave.local"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("apiuser", "secret"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("apiuser"))
                .andExpect(jsonPath("$.token").value(org.hamcrest.Matchers.startsWith("demo-token-customer-")));
    }

    @Test
    void adminEndpointsRequireAdminDemoTokenOrActorHeader() throws Exception {
        String adminToken = userService.login(new LoginRequest("admin", "admin123")).token();

        mockMvc.perform(get("/api/users/{id}", customerId()).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("customer"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mockMvc.perform(get("/api/audit").header("X-Actor-User-Id", adminId()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/{id}", customerId()).header("X-Actor-User-Id", supportId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Role SUPPORT is not allowed for this action"));

        mockMvc.perform(get("/api/audit"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Actor user id or demo token is required"));

        mockMvc.perform(get("/api/users/{id}", customerId()).header("Authorization", "Bearer demo-token-customer-" + adminId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid demo token"));
    }

    @Test
    void bookingPaymentAndCatalogMutationApisRequireAuthorizedActors() throws Exception {
        BookingResponse booking = createHold(RouteType.BUS, 1);
        Schedule schedule = firstSchedule(RouteType.FLIGHT);
        ScheduleCreateRequest createRequest = new ScheduleCreateRequest(schedule.getRoute().getRouteId(),
                LocalDateTime.now().plusDays(9), LocalDateTime.now().plusDays(9).plusHours(3), new BigDecimal("210.00"), "USD");

        mockMvc.perform(get("/api/bookings/{id}", booking.bookingId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Actor user id or demo token is required"));

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingCreateRequest(customerId(), schedule.getScheduleId(),
                                List.of(assignment(firstSeat(schedule).getSeatId(), "No Actor"))))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Actor user id or demo token is required"));

        mockMvc.perform(post("/api/bookings")
                        .header("X-Actor-User-Id", operatorId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingCreateRequest(customerId(), schedule.getScheduleId(),
                                List.of(assignment(firstSeat(schedule).getSeatId(), "Bad Actor"))))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Role OPERATOR is not allowed to create this booking hold"));

        mockMvc.perform(post("/api/bookings/{id}/payments", booking.bookingId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(booking.totalAmount(), "CARD", "NO-ACTOR"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/seats/{id}", booking.items().getFirst().seatId())
                        .header("X-Actor-User-Id", customerId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SeatUpdateRequest(SeatStatus.BLOCKED))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Role CUSTOMER is not allowed for this action"));
    }

    @Test
    void supportAndAdminCanLookUpBookingsAndProcessRefunds() throws Exception {
        BookingResponse booking = paidBookingWithDeparture(RouteType.FLIGHT, LocalDateTime.now().plusHours(30));

        assertThat(bookingService.getForActor(supportId(), booking.bookingId()).pnr()).isEqualTo(booking.pnr());
        assertThat(bookingService.getByPnrForActor(adminId(), booking.pnr()).bookingId()).isEqualTo(booking.bookingId());
        assertThatThrownBy(() -> bookingService.refund(booking.bookingId(), new RefundRequest(customerId())))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("CUSTOMER");

        mockMvc.perform(get("/api/bookings/{id}", booking.bookingId()).header("X-Actor-User-Id", supportId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pnr").value(booking.pnr()));

        RefundResponse refund = bookingService.refund(booking.bookingId(), new RefundRequest(supportId()));

        assertThat(refund.bookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(refund.policyCode()).isEqualTo("REFUND_90_MORE_THAN_24H");
    }

    @Test
    void catalogFiltersScheduleCreationAndSeatUpdatesWork() {
        Schedule flight = firstSchedule(RouteType.FLIGHT);

        List<ScheduleResponse> filtered = catalogService.search(new SearchRequest(RouteType.FLIGHT, "new", "chi", null,
                flight.getDepartureTime().toLocalDate(), new BigDecimal("180.00"), new BigDecimal("250.00"), "STANDARD"));
        ScheduleResponse created = catalogService.createSchedule(new ScheduleCreateRequest(flight.getRoute().getRouteId(),
                LocalDateTime.now().plusDays(8), LocalDateTime.now().plusDays(8).plusHours(3), new BigDecimal("210.00"), "USD"));
        SeatResponse updated = catalogService.updateSeat(catalogService.seats(created.scheduleId()).getFirst().seatId(),
                new SeatUpdateRequest(SeatStatus.BLOCKED));

        assertThat(filtered).isNotEmpty();
        assertThat(created.availableSeats()).isEqualTo(20);
        assertThat(updated.status()).isEqualTo(SeatStatus.BLOCKED);
        assertThat(catalogService.getSchedule(created.scheduleId()).baseFare()).isEqualByComparingTo("210.00");
    }

    @Test
    void catalogRestApisReturnDtosAndClearErrors() throws Exception {
        Schedule bus = firstSchedule(RouteType.BUS);
        ScheduleCreateRequest createRequest = new ScheduleCreateRequest(bus.getRoute().getRouteId(),
                LocalDateTime.now().plusDays(12), LocalDateTime.now().plusDays(12).plusHours(3),
                new BigDecimal("125.00"), "USD");

        String createdJson = mockMvc.perform(post("/api/schedules")
                        .header("X-Actor-User-Id", operatorId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.route.type").value("BUS"))
                .andExpect(jsonPath("$.availableSeats").value(20))
                .andExpect(jsonPath("$.lowestDisplayPrice").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        ScheduleResponse created = objectMapper.readValue(createdJson, ScheduleResponse.class);

        Long seatId = catalogService.seats(created.scheduleId()).getFirst().seatId();
        mockMvc.perform(put("/api/seats/{id}", seatId)
                        .header("X-Actor-User-Id", operatorId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SeatUpdateRequest(SeatStatus.BLOCKED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.displayPrice").exists());

        mockMvc.perform(get("/api/search").param("minPrice", "500.00").param("maxPrice", "100.00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minPrice must be less than or equal to maxPrice"));

        mockMvc.perform(post("/api/schedules")
                        .header("X-Actor-User-Id", operatorId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ScheduleCreateRequest(bus.getRoute().getRouteId(),
                                LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(1),
                                new BigDecimal("125.00"), "USD"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("arrivalTime must be after departureTime"));

        mockMvc.perform(get("/api/search").param("type", "BOAT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for type"));
    }

    @Test
    void bookingAndPaymentNegativeRulesAreEnforced() {
        Schedule schedule = firstSchedule(RouteType.BUS);
        Seat seat = firstSeat(schedule);

        BookingCreateRequest duplicateSeats = new BookingCreateRequest(customerId(), schedule.getScheduleId(),
                List.of(assignment(seat.getSeatId(), "One"), assignment(seat.getSeatId(), "Two")));
        assertThatThrownBy(() -> bookingService.hold(duplicateSeats))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate seats");

        BookingResponse booking = createHold(schedule, 1);
        assertThatThrownBy(() -> bookingService.pay(booking.bookingId(), new PaymentRequest(new BigDecimal("1.00"), "CARD", "BAD")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Payment amount");
        assertThatThrownBy(() -> bookingService.refund(booking.bookingId(), new RefundRequest(adminId())))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only confirmed");

        TicketResponse confirmed = bookingService.confirm(booking.bookingId());
        assertThat(confirmed.bookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingService.getByPnr(confirmed.pnr()).bookingId()).isEqualTo(booking.bookingId());
    }

    @Test
    void paymentFailsAndDoesNotPersistWhenHoldExpired() {
        BookingResponse booking = createHold(RouteType.EVENT, 1);
        booking.items().forEach(item -> {
            Seat seat = seatRepository.findById(item.seatId()).orElseThrow();
            seat.setHeldUntil(LocalDateTime.now().minusMinutes(1));
            seatRepository.save(seat);
        });

        assertThatThrownBy(() -> bookingService.pay(booking.bookingId(),
                new PaymentRequest(booking.totalAmount(), "CARD", "EXPIRED-HOLD")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("hold has expired");
        assertThat(paymentRepository.findByBookingBookingId(booking.bookingId())).isEmpty();
    }

    private BookingResponse paidBookingWithDeparture(RouteType type, LocalDateTime departure) {
        Schedule schedule = firstSchedule(type);
        schedule.setDepartureTime(departure);
        schedule.setArrivalTime(departure.plusHours(2));
        scheduleRepository.save(schedule);
        BookingResponse booking = createHold(schedule, 1);
        bookingService.pay(booking.bookingId(), new PaymentRequest(booking.totalAmount(), "CARD", "PAY-" + booking.bookingId()));
        return bookingService.get(booking.bookingId());
    }

    private BookingResponse createHold(RouteType type, int seats) {
        return createHold(firstSchedule(type), seats);
    }

    private BookingResponse createHold(Schedule schedule, int seats) {
        List<PassengerSeatRequest> assignments = seatRepository.findByScheduleScheduleIdOrderBySeatNumber(schedule.getScheduleId())
                .stream()
                .filter(seat -> seat.getStatus() == SeatStatus.AVAILABLE)
                .limit(seats)
                .map(seat -> assignment(seat.getSeatId(), "Test Passenger " + seat.getSeatNumber()))
                .toList();
        return bookingService.hold(new BookingCreateRequest(customerId(), schedule.getScheduleId(), assignments));
    }

    private PassengerSeatRequest assignment(Long seatId, String name) {
        return new PassengerSeatRequest(null, seatId, name, LocalDate.of(1990, 1, 1), "PASSPORT", "T" + seatId);
    }

    private Schedule firstSchedule(RouteType type) {
        return scheduleRepository.findAll().stream()
                .filter(schedule -> schedule.getRoute().getType() == type)
                .findFirst()
                .orElseThrow();
    }

    private Seat firstSeat(Schedule schedule) {
        return seatRepository.findByScheduleScheduleIdOrderBySeatNumber(schedule.getScheduleId()).getFirst();
    }

    private Long customerId() {
        return userRepository.findByUsername("customer").orElseThrow().getUserId();
    }

    private Long adminId() {
        return userRepository.findByUsername("admin").orElseThrow().getUserId();
    }

    private Long supportId() {
        return userRepository.findByUsername("support").orElseThrow().getUserId();
    }

    private Long operatorId() {
        return userRepository.findByUsername("operator").orElseThrow().getUserId();
    }

    private void assertSeatsReleasedAndAuditWritten(RefundResponse refund) {
        assertThat(refund.bookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(refund.releasedSeats()).isNotEmpty();
        BookingResponse booking = bookingService.get(refund.bookingId());
        booking.items().forEach(item -> {
            Seat seat = seatRepository.findById(item.seatId()).orElseThrow();
            assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        });
        assertThat(auditLogRepository.findAll()).anySatisfy(log -> assertThat(log.getAction()).isEqualTo("REFUND_PROCESSED"));
    }
}
