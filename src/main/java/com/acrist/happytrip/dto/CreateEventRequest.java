package com.acrist.happytrip.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateEventRequest(
        @NotBlank(message = "Укажите название мероприятия")
        @Size(max = 100, message = "Название не должно превышать 100 символов")
        String title,

        @NotBlank(message = "Укажите место проведения")
        @Size(max = 100, message = "Место не должно превышать 100 символов")
        String venue,

        Double latitude,
        Double longitude,

        @NotNull(message = "Укажите время начала")
        Instant startsAt,

        @NotBlank(message = "Укажите часовой пояс")
        @Size(max = 40, message = "Часовой пояс не должен превышать 40 символов")
        String timeZone,

        @Size(max = 2000, message = "Описание не должно превышать 2000 символов")
        String description,

        @Size(max = 2048, message = "Ссылка не должна превышать 2048 символов")
        String url,

        @DecimalMin(value = "0.00", message = "Стоимость не может быть отрицательной")
        @Digits(integer = 8, fraction = 2, message = "Укажите до 8 цифр до запятой и до 2 после")
        BigDecimal estimatedCost,

        @Pattern(regexp = "[A-Z]{3}", message = "Укажите трёхбуквенный код валюты")
        String currency
) {
}
