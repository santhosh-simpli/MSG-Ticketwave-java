package com.ticketwave.repository;

import com.ticketwave.entity.Passenger;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PassengerRepository extends JpaRepository<Passenger, Long> {
    List<Passenger> findByUserUserId(Long userId);
}
