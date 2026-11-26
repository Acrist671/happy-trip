package com.acrist.happytrip.data;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ideas")
@Getter
@NoArgsConstructor
public class Idea {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false, updatable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "estimated_cost", precision = 10, scale = 2)
    private BigDecimal estimatedCost;

    @Column(length = 3)
    private String currency;

    @Column(length = 2048)
    private String url;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Idea(
            Trip trip,
            User author,
            String title,
            String description,
            BigDecimal estimatedCost,
            String currency,
            String url
    ) {
        this.trip = trip;
        this.author = author;
        this.title = title;
        this.description = description;
        this.estimatedCost = estimatedCost;
        this.currency = currency;
        this.url = url;
    }

    public void updateDetails(
            String title,
            String description,
            BigDecimal estimatedCost,
            String currency,
            String url
    ){
        this.title = title;
        this.description = description;
        this.estimatedCost = estimatedCost;
        this.currency = currency;
        this.url = url;
    }
}
