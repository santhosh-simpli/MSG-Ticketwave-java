package com.ticketwave.controller;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.Role;
import com.ticketwave.service.CatalogService;
import com.ticketwave.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Validated
public class CatalogController {
    private final CatalogService catalogService;
    private final UserService userService;

    public CatalogController(CatalogService catalogService, UserService userService) {
        this.catalogService = catalogService;
        this.userService = userService;
    }

    @GetMapping("/search")
    public List<ScheduleResponse> search(@Valid @ModelAttribute SearchRequest request) {
        return catalogService.search(request);
    }

    @GetMapping("/schedules/{id}")
    public ScheduleResponse schedule(@PathVariable Long id) {
        return catalogService.getSchedule(id);
    }

    @GetMapping("/schedules/{id}/seats")
    public List<SeatResponse> seats(@PathVariable Long id) {
        return catalogService.seats(id);
    }

    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleResponse createSchedule(@Valid @RequestBody ScheduleCreateRequest request,
                                           @RequestHeader(value = "Authorization", required = false) String authorization,
                                           @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        userService.requireRole(userService.resolveDemoActorId(authorization, actorUserId), Role.OPERATOR, Role.ADMIN);
        return catalogService.createSchedule(request);
    }

    @PutMapping("/seats/{id}")
    public SeatResponse updateSeat(@PathVariable Long id, @Valid @RequestBody SeatUpdateRequest request,
                                   @RequestHeader(value = "Authorization", required = false) String authorization,
                                   @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        userService.requireRole(userService.resolveDemoActorId(authorization, actorUserId), Role.OPERATOR, Role.ADMIN);
        return catalogService.updateSeat(id, request);
    }
}
