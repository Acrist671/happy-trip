package com.acrist.happytrip.exception;

import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends AppException {
    public InvalidCredentialsException() {
        super("Неверный пароль или email", HttpStatus.UNAUTHORIZED);
    }
}
