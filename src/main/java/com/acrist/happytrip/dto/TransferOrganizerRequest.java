package com.acrist.happytrip.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record TransferOrganizerRequest(
        @NotNull(message = "Укажите нового организатора")
        UUID userId
) {
}
