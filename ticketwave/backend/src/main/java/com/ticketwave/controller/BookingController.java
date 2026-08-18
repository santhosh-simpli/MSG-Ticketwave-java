package com.ticketwave.controller;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.service.BookingService;
import com.ticketwave.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookingService;
    private final UserService userService;

    public BookingController(BookingService bookingService, UserService userService) {
        this.bookingService = bookingService;
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse hold(@Valid @RequestBody BookingCreateRequest request,
                                @RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.holdForActor(resolvedActorId, request);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id,
                               @RequestHeader(value = "Authorization", required = false) String authorization,
                               @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.getForActor(resolvedActorId, id);
    }

    @GetMapping("/pnr/{pnr}")
    public BookingResponse getByPnr(@PathVariable String pnr,
                                    @RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.getByPnrForActor(resolvedActorId, pnr);
    }

    @PostMapping("/{id}/payments")
    public TicketResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request,
                              @RequestHeader(value = "Authorization", required = false) String authorization,
                              @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.payForActor(resolvedActorId, id, request);
    }

    @PutMapping("/{id}/confirm")
    public TicketResponse confirm(@PathVariable Long id,
                                  @RequestHeader(value = "Authorization", required = false) String authorization,
                                  @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.confirmForActor(resolvedActorId, id);
    }

    @PostMapping("/{id}/refunds")
    public RefundResponse refund(@PathVariable Long id, @Valid @RequestBody RefundRequest request,
                                 @RequestHeader(value = "Authorization", required = false) String authorization,
                                 @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        Long resolvedActorId = userService.resolveDemoActorId(authorization, actorUserId);
        return bookingService.refund(id, new RefundRequest(resolvedActorId));
    }
}
