package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.Trip;

import java.time.LocalDate;
import java.util.UUID;

public record TripResponse(
        UUID id,
        String title,
        String city,
        String timeZone,
        LocalDate startDate,
        LocalDate endDate
) {
    public static TripResponse from(Trip trip) {
        return new TripResponse(
                trip.getId(),
                trip.getTitle(),
                trip.getCity(),
                trip.getTimeZone(),
                trip.getStartDate(),
                trip.getEndDate()
        );
    }
}
