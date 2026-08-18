package com.ticketwave.dto;

import com.ticketwave.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {
    }

    public record ErrorResponse(LocalDateTime timestamp, int status, String error, String message, String path) {
    }

    public record RegisterRequest(@NotBlank String username,
                                  @NotBlank @Size(min = 6, message = "must be at least 6 characters") String password,
                                  @Email @NotBlank String email,
                                  @NotNull Role role,
                                  @NotBlank String firstName,
                                  @NotBlank String lastName,
                                  @NotBlank @Pattern(regexp = "^[0-9]{10,15}$", message = "must contain 10 to 15 digits") String mobileNumber,
                                  @NotBlank String confirmPassword) {
        public RegisterRequest(String username, String password, String email, Role role) {
            this(username, password, email, role, username, username, "9999999999", password);
        }
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password, boolean rememberMe) {
        public LoginRequest(String username, String password) {
            this(username, password, false);
        }
    }

    public record LoginResponse(Long userId, String username, Role role, String token) {
    }

    public record UserResponse(Long userId, String username, String email, Role role, LocalDateTime createdAt,
                               String firstName, String lastName, String mobileNumber, Long roleId,
                               boolean active, LocalDateTime updatedAt) {
        public UserResponse(Long userId, String username, String email, Role role, LocalDateTime createdAt) {
            this(userId, username, email, role, createdAt, "", "", "", null, true, createdAt);
        }
    }

    public record RoleResponse(Long roleId, String roleName, String description) {
    }

    public record LogoutRequest(@NotBlank String token) {
    }

    public record ProfileUpdateRequest(@NotBlank String firstName,
                                       @NotBlank String lastName,
                                       @Email @NotBlank String email,
                                       @NotBlank @Pattern(regexp = "^[0-9]{10,15}$", message = "must contain 10 to 15 digits") String mobileNumber) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 6, message = "must be at least 6 characters") String newPassword,
                                        @NotBlank String confirmPassword) {
    }

    public record ForgotPasswordRequest(@Email @NotBlank String email) {
    }

    public record ForgotPasswordResponse(String message, String resetToken) {
    }

    public record ResetPasswordRequest(@NotBlank String token,
                                       @NotBlank @Size(min = 6, message = "must be at least 6 characters") String newPassword,
                                       @NotBlank String confirmPassword) {
    }

    public record AssignRoleRequest(@NotNull Long userId, @NotNull Long roleId) {
    }

    public record UserStatusRequest(@NotNull Boolean active) {
    }

    public record RouteResponse(Long routeId, String operator, RouteType type, String origin, String destination,
                                String venue, Long durationMinutes) {
    }

    public record ScheduleResponse(Long scheduleId, RouteResponse route, LocalDateTime departureTime,
                                   LocalDateTime arrivalTime, BigDecimal baseFare, String currency,
                                   ScheduleStatus status, long availableSeats, BigDecimal lowestDisplayPrice) {
    }

    public record SeatResponse(Long seatId, Long scheduleId, String seatNumber, String seatClass, SeatStatus status,
                               BigDecimal priceModifier, BigDecimal displayPrice, LocalDateTime heldUntil) {
    }

    public record SearchRequest(RouteType type, @Size(max = 80) String origin, @Size(max = 80) String destination,
                                @Size(max = 120) String venue,
                                @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                                LocalDate date,
                                @DecimalMin("0.00") BigDecimal minPrice,
                                @DecimalMin("0.00") BigDecimal maxPrice,
                                @Size(max = 40) String seatClass) {
    }

    public record ScheduleCreateRequest(@NotNull Long routeId, @NotNull LocalDateTime departureTime,
                                        @NotNull LocalDateTime arrivalTime,
                                        @NotNull @DecimalMin(value = "0.00", inclusive = false) BigDecimal baseFare,
                                        @NotBlank @Size(min = 3, max = 3) String currency) {
    }

    public record SeatUpdateRequest(@NotNull SeatStatus status, LocalDateTime heldUntil) {
        public SeatUpdateRequest(SeatStatus status) {
            this(status, null);
        }
    }

    public record PassengerSeatRequest(Long passengerId, @NotNull Long seatId, @NotBlank String fullName,
                                       LocalDate dob, String idType, String idNumber) {
    }

    public record BookingCreateRequest(@NotNull Long userId, @NotNull Long scheduleId,
                                       @NotEmpty List<@Valid PassengerSeatRequest> assignments) {
    }

    public record BookingItemResponse(Long itemId, Long seatId, String seatNumber, String seatClass,
                                      String passengerName, BigDecimal fare) {
    }

    public record BookingResponse(Long bookingId, String pnr, Long userId, Long scheduleId, BookingStatus status,
                                  BigDecimal totalAmount, LocalDateTime bookingTime, List<BookingItemResponse> items) {
    }

    public record PaymentRequest(@NotNull @DecimalMin("0.00") BigDecimal amount, @NotBlank String method,
                                 @NotBlank String reference) {
    }

    public record TicketResponse(Long bookingId, String pnr, BookingStatus bookingStatus, String route,
                                 LocalDateTime departureTime, LocalDateTime arrivalTime,
                                 List<BookingItemResponse> passengersAndSeats, BigDecimal amount, String currency) {
    }

    public record RefundRequest(@NotNull Long actorUserId) {
    }

    public record RefundResponse(Long bookingId, String pnr, BookingStatus bookingStatus, BigDecimal refundAmount,
                                 String policyCode, List<String> releasedSeats) {
    }

    public record AuditResponse(Long auditId, Long actorUserId, String action, String entityType, String entityId,
                                String message, LocalDateTime createdAt) {
    }
}
