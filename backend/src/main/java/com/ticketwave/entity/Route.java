package com.ticketwave.entity;

import jakarta.persistence.*;
import java.time.Duration;

@Entity
@Table(name = "route")
public class Route {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long routeId;
    @Column(nullable = false)
    private String operator;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RouteType type;
    private String origin;
    private String destination;
    private String venue;
    private Duration duration;

    public Long getRouteId() { return routeId; }
    public void setRouteId(Long routeId) { this.routeId = routeId; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public RouteType getType() { return type; }
    public void setType(RouteType type) { this.type = type; }
    public String getOrigin() { return origin; }
    public void setOrigin(String origin) { this.origin = origin; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public Duration getDuration() { return duration; }
    public void setDuration(Duration duration) { this.duration = duration; }
}
