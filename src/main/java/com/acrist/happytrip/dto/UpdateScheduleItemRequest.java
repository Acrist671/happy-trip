package com.acrist.happytrip.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record UpdateScheduleItemRequest(
        @NotNull(message = "Дата начала должна быть указана")
        Instant startsAt,
        @NotNull(message = "Дата конца должна быть указана")
        Instant endsAt
) {
}
