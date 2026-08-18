package com.ticketwave.repository;

import com.ticketwave.entity.Payment;
import com.ticketwave.entity.PaymentStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findFirstByBookingBookingIdAndStatus(Long bookingId, PaymentStatus status);
    List<Payment> findByBookingBookingId(Long bookingId);
}
