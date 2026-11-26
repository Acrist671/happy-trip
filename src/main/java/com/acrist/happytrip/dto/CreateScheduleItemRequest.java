package com.acrist.happytrip.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record CreateScheduleItemRequest(
        @NotNull(message = "Укажите идею для расписания")
        UUID ideaId,
        @NotNull(message = "Укажите дату начала")
        Instant startsAt,
        @NotNull(message = "Укажите дату окончания")
        Instant endsAt
) {
}
