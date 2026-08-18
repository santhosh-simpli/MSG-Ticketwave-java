package com.ticketwave.repository;

import com.ticketwave.entity.Seat;
import com.ticketwave.entity.SeatStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByScheduleScheduleIdOrderBySeatNumber(Long scheduleId);
    List<Seat> findByStatusAndHeldUntilBefore(SeatStatus status, LocalDateTime heldUntil);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Seat> findBySeatIdIn(Collection<Long> seatIds);
}
