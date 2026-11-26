package com.acrist.happytrip.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
        @NotBlank(message = "Комментарий не может быть пустым")
        @Size(max = 2000, message = "Комментарий не должен превышать 2000 символов")
        String text
) {
}
