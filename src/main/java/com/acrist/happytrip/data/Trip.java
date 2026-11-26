package com.acrist.happytrip.data;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;


@Getter
@Entity
@Table(name = "trips")
@NoArgsConstructor
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 70)
    private String city;

    @Column(name = "time_zone", nullable = false, length = 40)
    private String timeZone;

    @NotNull
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @NotNull
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Trip(String title, String city, String timeZone, LocalDate startDate, LocalDate endDate) {
        this.title = title;
        this.city = city;
        this.timeZone = timeZone;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void updateDetails(
            String title,
            String city,
            String timeZone,
            LocalDate startDate,
            LocalDate endDate
    ){
        this.title = title;
        this.city = city;
        this.timeZone = timeZone;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
