package com.acrist.happytrip.exception;

import org.springframework.http.HttpStatus;

public class EmailAlreadyExistException extends AppException {
    public EmailAlreadyExistException() {
        super("Пользователь с данным email уже существует", HttpStatus.CONFLICT);
    }
}
