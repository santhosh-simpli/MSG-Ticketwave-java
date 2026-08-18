package com.ticketwave.service;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.*;
import com.ticketwave.exception.BusinessRuleException;
import com.ticketwave.exception.NotFoundException;
import com.ticketwave.repository.RouteRepository;
import com.ticketwave.repository.ScheduleRepository;
import com.ticketwave.repository.SeatRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;
    private final RouteRepository routeRepository;

    public CatalogService(ScheduleRepository scheduleRepository, SeatRepository seatRepository, RouteRepository routeRepository) {
        this.scheduleRepository = scheduleRepository;
        this.seatRepository = seatRepository;
        this.routeRepository = routeRepository;
    }

    @Transactional
    public List<ScheduleResponse> search(SearchRequest request) {
        validateSearchRequest(request);
        releaseExpiredHolds();
        Specification<Schedule> spec = Specification.where((root, query, cb) -> cb.equal(root.get("status"), ScheduleStatus.ACTIVE));
        if (request.type() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("route").get("type"), request.type()));
        }
        if (hasText(request.origin())) {
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("route").get("origin")), like(request.origin())));
        }
        if (hasText(request.destination())) {
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("route").get("destination")), like(request.destination())));
        }
        if (hasText(request.venue())) {
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("route").get("venue")), like(request.venue())));
        }
        if (request.date() != null) {
            spec = spec.and((root, query, cb) -> cb.between(root.get("departureTime"), request.date().atStartOfDay(), request.date().plusDays(1).atStartOfDay()));
        }
        return scheduleRepository.findAll(spec).stream()
                .map(this::toScheduleResponse)
                .filter(response -> request.minPrice() == null || response.lowestDisplayPrice().compareTo(request.minPrice()) >= 0)
                .filter(response -> request.maxPrice() == null || response.lowestDisplayPrice().compareTo(request.maxPrice()) <= 0)
                .filter(response -> !hasText(request.seatClass()) || seats(response.scheduleId()).stream()
                        .anyMatch(seat -> seat.status() == SeatStatus.AVAILABLE && seat.seatClass().equalsIgnoreCase(request.seatClass())))
                .sorted(Comparator.comparing(ScheduleResponse::departureTime))
                .toList();
    }

    @Transactional(readOnly = true)
    public ScheduleResponse getSchedule(Long id) {
        return toScheduleResponse(scheduleRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Schedule not found: " + id)));
    }

    @Transactional
    public List<SeatResponse> seats(Long scheduleId) {
        releaseExpiredHolds();
        Schedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Schedule not found: " + scheduleId));
        return seatRepository.findByScheduleScheduleIdOrderBySeatNumber(scheduleId).stream()
                .map(seat -> toSeatResponse(seat, schedule.getBaseFare()))
                .toList();
    }

    @Transactional
    public ScheduleResponse createSchedule(ScheduleCreateRequest request) {
        validateScheduleCreateRequest(request);
        Route route = routeRepository.findById(request.routeId())
                .orElseThrow(() -> new NotFoundException("Route not found: " + request.routeId()));
        Schedule schedule = new Schedule();
        schedule.setRoute(route);
        schedule.setDepartureTime(request.departureTime());
        schedule.setArrivalTime(request.arrivalTime());
        schedule.setBaseFare(request.baseFare());
        schedule.setCurrency(request.currency());
        schedule.setStatus(ScheduleStatus.ACTIVE);
        Schedule saved = scheduleRepository.save(schedule);
        for (int i = 1; i <= 20; i++) {
            Seat seat = new Seat();
            seat.setSchedule(saved);
            seat.setSeatNumber("N" + i);
            seat.setSeatClass(i <= 4 ? "PREMIUM" : "STANDARD");
            seat.setPriceModifier(i <= 4 ? BigDecimal.valueOf(25) : BigDecimal.ZERO);
            seatRepository.save(seat);
        }
        return toScheduleResponse(saved);
    }

    @Transactional
    public SeatResponse updateSeat(Long seatId, SeatUpdateRequest request) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new NotFoundException("Seat not found: " + seatId));
        seat.setStatus(request.status());
        if (request.status() == SeatStatus.HELD) {
            if (request.heldUntil() == null || !request.heldUntil().isAfter(java.time.LocalDateTime.now())) {
                throw new BusinessRuleException("heldUntil must be a future timestamp when status is HELD");
            }
            seat.setHeldUntil(request.heldUntil());
        } else {
            seat.setHeldUntil(null);
        }
        return toSeatResponse(seat, seat.getSchedule().getBaseFare());
    }

    @Transactional
    public void releaseExpiredHolds() {
        seatRepository.findByStatusAndHeldUntilBefore(SeatStatus.HELD, java.time.LocalDateTime.now())
                .forEach(seat -> {
                    seat.setStatus(SeatStatus.AVAILABLE);
                    seat.setHeldUntil(null);
                });
    }

    ScheduleResponse toScheduleResponse(Schedule schedule) {
        List<Seat> seatList = seatRepository.findByScheduleScheduleIdOrderBySeatNumber(schedule.getScheduleId());
        long available = seatList.stream().filter(seat -> seat.getStatus() == SeatStatus.AVAILABLE).count();
        BigDecimal lowest = seatList.stream()
                .filter(seat -> seat.getStatus() == SeatStatus.AVAILABLE)
                .map(seat -> schedule.getBaseFare().add(seat.getPriceModifier()))
                .min(BigDecimal::compareTo)
                .orElse(schedule.getBaseFare());
        Route route = schedule.getRoute();
        return new ScheduleResponse(schedule.getScheduleId(),
                new RouteResponse(route.getRouteId(), route.getOperator(), route.getType(), route.getOrigin(),
                        route.getDestination(), route.getVenue(),
                        route.getDuration() == null ? null : route.getDuration().toMinutes()),
                schedule.getDepartureTime(), schedule.getArrivalTime(), schedule.getBaseFare(), schedule.getCurrency(),
                schedule.getStatus(), available, lowest);
    }

    SeatResponse toSeatResponse(Seat seat, BigDecimal baseFare) {
        return new SeatResponse(seat.getSeatId(), seat.getSchedule().getScheduleId(), seat.getSeatNumber(),
                seat.getSeatClass(), seat.getStatus(), seat.getPriceModifier(), baseFare.add(seat.getPriceModifier()),
                seat.getHeldUntil());
    }

    private static String like(String value) {
        return "%" + value.toLowerCase() + "%";
    }

    private static void validateSearchRequest(SearchRequest request) {
        if (request.minPrice() != null && request.maxPrice() != null
                && request.minPrice().compareTo(request.maxPrice()) > 0) {
            throw new BusinessRuleException("minPrice must be less than or equal to maxPrice");
        }
    }

    private static void validateScheduleCreateRequest(ScheduleCreateRequest request) {
        if (!request.arrivalTime().isAfter(request.departureTime())) {
            throw new BusinessRuleException("arrivalTime must be after departureTime");
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
