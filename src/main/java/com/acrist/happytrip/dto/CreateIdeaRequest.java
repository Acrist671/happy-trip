package com.acrist.happytrip.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateIdeaRequest(
        @NotBlank(message = "Название идеи не может быть пустым")
        @Size(max = 60, message = "Название идеи не должно превышать 60 символов")
        String title,

        @NotBlank(message = "Описание идеи не может быть пустым")
        @Size(max = 2000, message = "Описание идеи не должно превышать 2000 символов")
        String description,

        @DecimalMin(value = "0.00", message = "Стоимость не может быть отрицательной")
        @Digits(integer = 8, fraction = 2,
                message = "Стоимость может содержать не более 8 цифр до запятой и 2 после")
        BigDecimal estimatedCost,

        @Pattern(regexp = "[A-Z]{3}",
                message = "Код валюты должен состоять из трёх заглавных латинских букв")
        String currency,

        @Size(max = 2048, message = "Ссылка не должна превышать 2048 символов")
        @Pattern(regexp = "https?://.+", message = "Ссылка должна начинаться с http:// или https://")
        String url
) {

}
