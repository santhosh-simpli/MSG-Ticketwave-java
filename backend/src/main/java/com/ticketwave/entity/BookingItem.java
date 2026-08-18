package com.ticketwave.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class BookingItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long itemId;
    @ManyToOne(optional = false)
    private Booking booking;
    @ManyToOne(optional = false)
    private Seat seat;
    @ManyToOne(optional = false, cascade = CascadeType.PERSIST)
    private Passenger passenger;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fare;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Booking getBooking() { return booking; }
    public void setBooking(Booking booking) { this.booking = booking; }
    public Seat getSeat() { return seat; }
    public void setSeat(Seat seat) { this.seat = seat; }
    public Passenger getPassenger() { return passenger; }
    public void setPassenger(Passenger passenger) { this.passenger = passenger; }
    public BigDecimal getFare() { return fare; }
    public void setFare(BigDecimal fare) { this.fare = fare; }
}
