package com.ticketwave.config;

import com.ticketwave.entity.*;
import com.ticketwave.repository.*;
import com.ticketwave.service.UserService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {
    private static final LocalDateTime DEMO_CREATED_AT = LocalDateTime.of(2026, 1, 1, 9, 0);
    private static final LocalDateTime DEMO_START = LocalDateTime.of(2026, 10, 5, 8, 0);

    private final UserRepository userRepository;
    private final UserRoleRepository roleRepository;
    private final PassengerRepository passengerRepository;
    private final RouteRepository routeRepository;
    private final ScheduleRepository scheduleRepository;
    private final SeatRepository seatRepository;

    public DataSeeder(UserRepository userRepository, UserRoleRepository roleRepository, PassengerRepository passengerRepository,
                      RouteRepository routeRepository, ScheduleRepository scheduleRepository, SeatRepository seatRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passengerRepository = passengerRepository;
        this.routeRepository = routeRepository;
        this.scheduleRepository = scheduleRepository;
        this.seatRepository = seatRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedRoles();
        backfillUserRoles();
        if (userRepository.count() > 0) {
            return;
        }
        User admin = user("admin", "admin123", "admin@ticketwave.local", Role.ADMIN);
        User operator = user("operator", "operator123", "operator@ticketwave.local", Role.OPERATOR);
        User support = user("support", "support123", "support@ticketwave.local", Role.SUPPORT);
        User customer = user("customer", "customer123", "customer@ticketwave.local", Role.CUSTOMER);
        userRepository.saveAll(List.of(admin, operator, support, customer));

        passenger(customer, "Avery Stone", LocalDate.of(1994, 5, 12), "PASSPORT", "P10001");
        passenger(customer, "Maya Chen", LocalDate.of(1992, 9, 2), "NATIONAL_ID", "N20002");
        passenger(customer, "Jordan Rivera", LocalDate.of(1988, 1, 24), "PASSPORT", "P30003");

        Route flight = route("SkyJet TW101", RouteType.FLIGHT, "New York", "Chicago", null, 150);
        Route bus = route("MetroLine BX55", RouteType.BUS, "Boston", "New York", null, 260);
        Route train = route("RailExpress Cascadia", RouteType.TRAIN, "Seattle", "Portland", null, 210);
        Route event = route("TicketWave Live 2026", RouteType.EVENT, null, null, "Madison Square Garden", 180);
        routeRepository.saveAll(List.of(flight, bus, train, event));

        seedSchedule(flight, DEMO_START.plusHours(1), new BigDecimal("180.00"), "USD");
        seedSchedule(bus, DEMO_START.plusDays(1), new BigDecimal("45.00"), "USD");
        seedSchedule(train, DEMO_START.plusDays(2).minusHours(1), new BigDecimal("65.00"), "USD");
        seedSchedule(event, DEMO_START.plusDays(3).plusHours(11), new BigDecimal("120.00"), "USD");
    }

    private User user(String username, String password, String email, Role role) {
        User user = new User();
        user.setFirstName(username);
        user.setLastName(username);
        user.setUsername(username);
        user.setPasswordHash(UserService.hash(password));
        user.setEmail(email);
        user.setMobileNumber("9999999999");
        user.setRole(role);
        user.setRoleRecord(roleRepository.findByRoleNameIgnoreCase(role.name()).orElseThrow());
        user.setActive(true);
        user.setCreatedAt(DEMO_CREATED_AT);
        user.setUpdatedAt(DEMO_CREATED_AT);
        return user;
    }

    private void seedRoles() {
        role(Role.ADMIN, "System administrator with user, role, and audit access.");
        role(Role.MANAGER, "Manager role for restricted operational workflows.");
        role(Role.USER, "Default registered web application user.");
        role(Role.CUSTOMER, "TicketWave customer booking user.");
        role(Role.OPERATOR, "Schedule and inventory operator.");
        role(Role.SUPPORT, "Support agent for booking lookup and refunds.");
    }

    private void role(Role role, String description) {
        roleRepository.findByRoleNameIgnoreCase(role.name()).orElseGet(() -> {
            UserRole entity = new UserRole();
            entity.setRoleName(role.name());
            entity.setDescription(description);
            return roleRepository.save(entity);
        });
    }

    private void backfillUserRoles() {
        if (userRepository.count() == 0) {
            return;
        }
        userRepository.findAll().forEach(user -> {
            if (user.getRoleRecord() == null) {
                user.setRoleRecord(roleRepository.findByRoleNameIgnoreCase(user.getRole().name()).orElseThrow());
            }
            if (user.getFirstName() == null || user.getFirstName().isBlank()) {
                user.setFirstName(user.getUsername());
            }
            if (user.getLastName() == null || user.getLastName().isBlank()) {
                user.setLastName(user.getUsername());
            }
            if (user.getMobileNumber() == null || user.getMobileNumber().isBlank()) {
                user.setMobileNumber("9999999999");
            }
            if (user.getUpdatedAt() == null) {
                user.setUpdatedAt(user.getCreatedAt());
            }
        });
    }

    private void passenger(User user, String name, LocalDate dob, String idType, String idNumber) {
        Passenger passenger = new Passenger();
        passenger.setUser(user);
        passenger.setFullName(name);
        passenger.setDob(dob);
        passenger.setIdType(idType);
        passenger.setIdNumber(idNumber);
        passengerRepository.save(passenger);
    }

    private Route route(String operator, RouteType type, String origin, String destination, String venue, long minutes) {
        Route route = new Route();
        route.setOperator(operator);
        route.setType(type);
        route.setOrigin(origin);
        route.setDestination(destination);
        route.setVenue(venue);
        route.setDuration(Duration.ofMinutes(minutes));
        return route;
    }

    private void seedSchedule(Route route, LocalDateTime departure, BigDecimal baseFare, String currency) {
        Schedule schedule = new Schedule();
        schedule.setRoute(route);
        schedule.setDepartureTime(departure);
        schedule.setArrivalTime(departure.plus(route.getDuration()));
        schedule.setBaseFare(baseFare);
        schedule.setCurrency(currency);
        schedule.setStatus(ScheduleStatus.ACTIVE);
        Schedule saved = scheduleRepository.save(schedule);
        for (int i = 1; i <= 20; i++) {
            Seat seat = new Seat();
            seat.setSchedule(saved);
            seat.setSeatNumber(seatNumber(i));
            seat.setSeatClass(seatClass(i));
            seat.setPriceModifier(priceModifier(i));
            seat.setStatus(SeatStatus.AVAILABLE);
            seatRepository.save(seat);
        }
    }

    private String seatNumber(int index) {
        int row = ((index - 1) / 4) + 1;
        char column = (char) ('A' + ((index - 1) % 4));
        return row + String.valueOf(column);
    }

    private String seatClass(int index) {
        if (index <= 4) {
            return "FIRST";
        }
        if (index <= 12) {
            return "PREMIUM";
        }
        return "STANDARD";
    }

    private BigDecimal priceModifier(int index) {
        if (index <= 4) {
            return new BigDecimal("50.00");
        }
        if (index <= 12) {
            return new BigDecimal("20.00");
        }
        return BigDecimal.ZERO;
    }
}
