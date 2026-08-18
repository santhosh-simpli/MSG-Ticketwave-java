package com.ticketwave.repository;

import com.ticketwave.entity.Booking;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    Optional<Booking> findByPnr(String pnr);
    boolean existsByPnr(String pnr);
}
