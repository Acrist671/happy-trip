package com.acrist.happytrip.data;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false, updatable = false)
    private User organizer;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 100)
    private String venue;

    private Double latitude;

    private Double longitude;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "time_zone", nullable = false, length = 40)
    private String timeZone;

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 2048)
    private String url;

    @Column(name = "estimated_cost", precision = 10, scale = 2)
    private BigDecimal estimatedCost;

    @Column(length = 3)
    private String currency;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Event(
            User organizer,
            String title,
            String venue,
            Double latitude,
            Double longitude,
            Instant startsAt,
            String timeZone,
            String description,
            String url,
            BigDecimal estimatedCost,
            String currency
    ) {
        this.organizer = organizer;
        update(title, venue, latitude, longitude, startsAt, timeZone, description, url, estimatedCost, currency);
    }

    public void update(String title, String venue, Double latitude, Double longitude, Instant startsAt, String timeZone,
                       String description, String url, BigDecimal estimatedCost, String currency) {
        this.title = title;
        this.venue = venue;
        this.latitude = latitude;
        this.longitude = longitude;
        this.startsAt = startsAt;
        this.timeZone = timeZone;
        this.description = description;
        this.url = url;
        this.estimatedCost = estimatedCost;
        this.currency = currency;
    }

    public void cancel(Instant now) {
        this.cancelledAt = now;
    }

    public void complete(Instant now) {
        this.completedAt = now;
    }

    public Status statusAt(Instant now) {
        if (cancelledAt != null) {
            return Status.CANCELLED;
        }
        if (completedAt != null) {
            return Status.COMPLETED;
        }
        return startsAt.isAfter(now) ? Status.UPCOMING : Status.STARTED;
    }

    public enum Status {
        UPCOMING, STARTED, COMPLETED, CANCELLED
    }
}
