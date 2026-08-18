package com.ticketwave.service;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.*;
import com.ticketwave.exception.BusinessRuleException;
import com.ticketwave.exception.ForbiddenException;
import com.ticketwave.exception.NotFoundException;
import com.ticketwave.repository.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
    private static final SecureRandom PNR_RANDOM = new SecureRandom();
    private static final String PNR_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;
    private final PassengerRepository passengerRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final UserService userService;
    private final CatalogService catalogService;

    public BookingService(BookingRepository bookingRepository, UserRepository userRepository,
                          ScheduleRepository scheduleRepository, SeatRepository seatRepository,
                          PassengerRepository passengerRepository, PaymentRepository paymentRepository,
                          RefundRepository refundRepository, UserService userService, CatalogService catalogService) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.scheduleRepository = scheduleRepository;
        this.seatRepository = seatRepository;
        this.passengerRepository = passengerRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.userService = userService;
        this.catalogService = catalogService;
    }

    @Transactional
    public BookingResponse hold(BookingCreateRequest request) {
        catalogService.releaseExpiredHolds();
        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new NotFoundException("User not found: " + request.userId()));
        Schedule schedule = scheduleRepository.findById(request.scheduleId())
                .orElseThrow(() -> new NotFoundException("Schedule not found: " + request.scheduleId()));
        if (schedule.getStatus() != ScheduleStatus.ACTIVE) {
            throw new BusinessRuleException("Schedule is not active");
        }

        List<Long> seatIds = request.assignments().stream().map(PassengerSeatRequest::seatId).toList();
        if (new HashSet<>(seatIds).size() != seatIds.size()) {
            throw new BusinessRuleException("Duplicate seats in booking request");
        }
        List<Seat> seats = seatRepository.findBySeatIdIn(seatIds);
        if (seats.size() != seatIds.size()) {
            throw new NotFoundException("One or more seats were not found");
        }
        Map<Long, Seat> seatsById = new HashMap<>();
        for (Seat seat : seats) {
            if (!Objects.equals(seat.getSchedule().getScheduleId(), schedule.getScheduleId())) {
                throw new BusinessRuleException("Seat " + seat.getSeatId() + " does not belong to schedule " + schedule.getScheduleId());
            }
            if (seat.getStatus() != SeatStatus.AVAILABLE) {
                throw new BusinessRuleException("Seat " + seat.getSeatNumber() + " is not available");
            }
            seatsById.put(seat.getSeatId(), seat);
        }

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setSchedule(schedule);
        booking.setPnr(generateUniquePnr());
        booking.setBookingTime(LocalDateTime.now());
        booking.setStatus(BookingStatus.INITIATED);

        BigDecimal total = BigDecimal.ZERO;
        LocalDateTime heldUntil = LocalDateTime.now().plusMinutes(10);
        for (PassengerSeatRequest assignment : request.assignments()) {
            Seat seat = seatsById.get(assignment.seatId());
            seat.setStatus(SeatStatus.HELD);
            seat.setHeldUntil(heldUntil);

            Passenger passenger = resolvePassenger(user, assignment);
            BigDecimal fare = schedule.getBaseFare().add(seat.getPriceModifier());
            BookingItem item = new BookingItem();
            item.setBooking(booking);
            item.setSeat(seat);
            item.setPassenger(passenger);
            item.setFare(fare);
            booking.getItems().add(item);
            total = total.add(fare);
        }
        booking.setTotalAmount(total.setScale(2, RoundingMode.HALF_UP));
        return toBookingResponse(bookingRepository.save(booking));
    }

    @Transactional
    public BookingResponse holdForActor(Long actorUserId, BookingCreateRequest request) {
        assertBookingHoldAllowed(actorUserId, request.userId());
        return hold(request);
    }

    @Transactional(readOnly = true)
    public BookingResponse get(Long id) {
        return toBookingResponse(findBooking(id));
    }

    @Transactional(readOnly = true)
    public BookingResponse getForActor(Long actorUserId, Long id) {
        Booking booking = findBooking(id);
        assertBookingLookupAllowed(actorUserId, booking);
        return toBookingResponse(booking);
    }

    @Transactional(readOnly = true)
    public BookingResponse getByPnr(String pnr) {
        return bookingRepository.findByPnr(pnr).map(this::toBookingResponse)
                .orElseThrow(() -> new NotFoundException("Booking not found for PNR: " + pnr));
    }

    @Transactional(readOnly = true)
    public BookingResponse getByPnrForActor(Long actorUserId, String pnr) {
        Booking booking = bookingRepository.findByPnr(pnr)
                .orElseThrow(() -> new NotFoundException("Booking not found for PNR: " + pnr));
        assertBookingLookupAllowed(actorUserId, booking);
        return toBookingResponse(booking);
    }

    @Transactional
    public TicketResponse pay(Long bookingId, PaymentRequest request) {
        Booking booking = findLockedBooking(bookingId);
        return payLocked(booking, request);
    }

    @Transactional
    public TicketResponse payForActor(Long actorUserId, Long bookingId, PaymentRequest request) {
        Booking booking = findLockedBooking(bookingId);
        assertBookingPaymentAllowed(actorUserId, booking);
        return payLocked(booking, request);
    }

    private TicketResponse payLocked(Booking booking, PaymentRequest request) {
        Long bookingId = booking.getBookingId();
        Optional<Payment> existing = paymentRepository.findFirstByBookingBookingIdAndStatus(bookingId, PaymentStatus.SUCCESS);
        if (existing.isPresent()) {
            return confirmPaidBooking(booking);
        }
        if (booking.getStatus() != BookingStatus.INITIATED) {
            throw new BusinessRuleException("Only initiated bookings can be paid");
        }
        if (booking.getTotalAmount().compareTo(request.amount()) != 0) {
            throw new BusinessRuleException("Payment amount must equal booking total " + booking.getTotalAmount());
        }
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
        payment.setMethod(request.method());
        payment.setReference(request.reference());
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);
        return confirmPaidBooking(booking);
    }

    @Transactional
    public TicketResponse confirm(Long bookingId) {
        Booking booking = findLockedBooking(bookingId);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toTicketResponse(booking);
        }
        return payLocked(booking, new PaymentRequest(booking.getTotalAmount(), "DEMO", "AUTO-CONFIRM-" + bookingId));
    }

    @Transactional
    public TicketResponse confirmForActor(Long actorUserId, Long bookingId) {
        Booking booking = findLockedBooking(bookingId);
        assertBookingPaymentAllowed(actorUserId, booking);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toTicketResponse(booking);
        }
        return payLocked(booking, new PaymentRequest(booking.getTotalAmount(), "DEMO", "AUTO-CONFIRM-" + bookingId));
    }

    private TicketResponse confirmPaidBooking(Booking booking) {
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toTicketResponse(booking);
        }
        if (booking.getStatus() != BookingStatus.INITIATED) {
            throw new BusinessRuleException("Only initiated bookings can be confirmed");
        }
        for (BookingItem item : booking.getItems()) {
            Seat seat = item.getSeat();
            if (seat.getStatus() == SeatStatus.BOOKED) {
                continue;
            }
            if (seat.getStatus() != SeatStatus.HELD) {
                throw new BusinessRuleException("Seat " + seat.getSeatNumber() + " is not held for payment");
            }
            if (seat.getHeldUntil() == null || !seat.getHeldUntil().isAfter(LocalDateTime.now())) {
                throw new BusinessRuleException("Seat " + seat.getSeatNumber() + " hold has expired");
            }
            seat.setStatus(SeatStatus.BOOKED);
            seat.setHeldUntil(null);
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        userService.audit(booking.getUser().getUserId(), "PAYMENT_SUCCESS", "Booking", booking.getBookingId().toString(),
                "Demo payment confirmed for PNR " + booking.getPnr());
        return toTicketResponse(booking);
    }

    @Transactional
    public RefundResponse refund(Long bookingId, RefundRequest request) {
        userService.requireRole(request.actorUserId(), Role.SUPPORT, Role.ADMIN);
        Booking booking = findLockedBooking(bookingId);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessRuleException("Only confirmed bookings can be cancelled and refunded");
        }
        Payment payment = paymentRepository.findFirstByBookingBookingIdAndStatus(bookingId, PaymentStatus.SUCCESS)
                .orElseThrow(() -> new BusinessRuleException("No successful payment found for booking"));
        RefundPolicy policy = refundPolicy(booking.getSchedule().getDepartureTime(), booking.getTotalAmount());
        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(policy.amount());
        refund.setPolicyCode(policy.code());
        refund.setProcessedBy(request.actorUserId());
        refundRepository.save(refund);

        List<String> released = new ArrayList<>();
        for (BookingItem item : booking.getItems()) {
            Seat seat = item.getSeat();
            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setHeldUntil(null);
            released.add(seat.getSeatNumber());
        }
        booking.setStatus(BookingStatus.CANCELLED);
        userService.audit(request.actorUserId(), "REFUND_PROCESSED", "Booking", booking.getBookingId().toString(),
                "Refund " + policy.amount() + " using " + policy.code() + " for PNR " + booking.getPnr());
        return new RefundResponse(booking.getBookingId(), booking.getPnr(), booking.getStatus(), policy.amount(), policy.code(), released);
    }

    RefundPolicy refundPolicy(LocalDateTime departureTime, BigDecimal total) {
        long minutes = Duration.between(LocalDateTime.now(), departureTime).toMinutes();
        BigDecimal percent;
        String code;
        if (minutes > 24 * 60) {
            percent = BigDecimal.valueOf(0.90);
            code = "REFUND_90_MORE_THAN_24H";
        } else if (minutes >= 2 * 60) {
            percent = BigDecimal.valueOf(0.50);
            code = "REFUND_50_2_TO_24H";
        } else {
            percent = BigDecimal.ZERO;
            code = "REFUND_0_LESS_THAN_2H";
        }
        return new RefundPolicy(total.multiply(percent).setScale(2, RoundingMode.HALF_UP), code);
    }

    private Passenger resolvePassenger(User user, PassengerSeatRequest assignment) {
        if (assignment.passengerId() != null) {
            Passenger passenger = passengerRepository.findById(assignment.passengerId())
                    .orElseThrow(() -> new NotFoundException("Passenger not found: " + assignment.passengerId()));
            if (!Objects.equals(passenger.getUser().getUserId(), user.getUserId())) {
                throw new BusinessRuleException("Passenger does not belong to booking user");
            }
            return passenger;
        }
        Passenger passenger = new Passenger();
        passenger.setUser(user);
        passenger.setFullName(assignment.fullName());
        passenger.setDob(assignment.dob());
        passenger.setIdType(assignment.idType());
        passenger.setIdNumber(assignment.idNumber());
        return passenger;
    }

    private Booking findBooking(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Booking not found: " + id));
    }

    private Booking findLockedBooking(Long id) {
        return bookingRepository.findByBookingId(id)
                .orElseThrow(() -> new NotFoundException("Booking not found: " + id));
    }

    private void assertBookingLookupAllowed(Long actorUserId, Booking booking) {
        User actor = userService.actor(actorUserId);
        if (actor.getRole() == Role.SUPPORT || actor.getRole() == Role.ADMIN) {
            return;
        }
        if (Objects.equals(actor.getUserId(), booking.getUser().getUserId())) {
            return;
        }
        throw new ForbiddenException("Role " + actor.getRole() + " is not allowed to view this booking");
    }

    private void assertBookingPaymentAllowed(Long actorUserId, Booking booking) {
        User actor = userService.actor(actorUserId);
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPPORT) {
            return;
        }
        if (actor.getRole() == Role.CUSTOMER && Objects.equals(actor.getUserId(), booking.getUser().getUserId())) {
            return;
        }
        throw new ForbiddenException("Role " + actor.getRole() + " is not allowed to pay for this booking");
    }

    private void assertBookingHoldAllowed(Long actorUserId, Long bookingUserId) {
        User actor = userService.actor(actorUserId);
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPPORT) {
            return;
        }
        if (actor.getRole() == Role.CUSTOMER && Objects.equals(actor.getUserId(), bookingUserId)) {
            return;
        }
        throw new ForbiddenException("Role " + actor.getRole() + " is not allowed to create this booking hold");
    }

    private String generateUniquePnr() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String pnr = "TW" + randomPnrSuffix();
            if (!bookingRepository.existsByPnr(pnr)) {
                return pnr;
            }
        }
        throw new BusinessRuleException("Could not generate a unique PNR");
    }

    private String randomPnrSuffix() {
        StringBuilder suffix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            suffix.append(PNR_ALPHABET.charAt(PNR_RANDOM.nextInt(PNR_ALPHABET.length())));
        }
        return suffix.toString();
    }

    private BookingResponse toBookingResponse(Booking booking) {
        return new BookingResponse(booking.getBookingId(), booking.getPnr(), booking.getUser().getUserId(),
                booking.getSchedule().getScheduleId(), booking.getStatus(), booking.getTotalAmount(), booking.getBookingTime(),
                booking.getItems().stream().map(this::toItemResponse).toList());
    }

    private BookingItemResponse toItemResponse(BookingItem item) {
        return new BookingItemResponse(item.getItemId(), item.getSeat().getSeatId(), item.getSeat().getSeatNumber(),
                item.getSeat().getSeatClass(), item.getPassenger().getFullName(), item.getFare());
    }

    private TicketResponse toTicketResponse(Booking booking) {
        Route route = booking.getSchedule().getRoute();
        String routeLabel = route.getType() == RouteType.EVENT
                ? route.getVenue()
                : route.getOrigin() + " to " + route.getDestination();
        return new TicketResponse(booking.getBookingId(), booking.getPnr(), booking.getStatus(), routeLabel,
                booking.getSchedule().getDepartureTime(), booking.getSchedule().getArrivalTime(),
                booking.getItems().stream().map(this::toItemResponse).toList(), booking.getTotalAmount(),
                booking.getSchedule().getCurrency());
    }

    record RefundPolicy(BigDecimal amount, String code) {
    }
}
