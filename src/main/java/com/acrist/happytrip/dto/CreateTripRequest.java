package com.acrist.happytrip.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateTripRequest(
        @NotBlank(message = "Название поездки не может быть пустым")
        @Size(max = 100, message = "Максимальная длина названия поездки - 100")
        String title,
        @NotBlank(message = "Название города не может быть пустым")
        @Size(max = 70, message = "Максимальная длина названия города - 70")
        String city,
        @NotBlank(message = "Название часового пояса не может быть пустым")
        @Size(max = 40, message = "Максимальная длина названия часового пояса - 40")
        String timeZone,
        @NotNull(message = "Начальная дата не может быть пустой")
        LocalDate startDate,
        @NotNull(message = "Конечная дата не может быть пустой")
        LocalDate endDate
){
}
