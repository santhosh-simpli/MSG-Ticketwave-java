package com.ticketwave.controller;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.service.CatalogService;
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

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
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
    public ScheduleResponse createSchedule(@Valid @RequestBody ScheduleCreateRequest request) {
        return catalogService.createSchedule(request);
    }

    @PutMapping("/seats/{id}")
    public SeatResponse updateSeat(@PathVariable Long id, @Valid @RequestBody SeatUpdateRequest request) {
        return catalogService.updateSeat(id, request);
    }
}
