package com.ticketwave.repository;

import com.ticketwave.entity.Booking;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    Optional<Booking> findByPnr(String pnr);
    boolean existsByPnr(String pnr);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Booking> findByBookingId(Long bookingId);
}
