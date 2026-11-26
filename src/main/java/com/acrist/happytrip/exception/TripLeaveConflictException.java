package com.acrist.happytrip.exception;

import lombok.Getter;

@Getter
public class TripLeaveConflictException extends ConflictException {

    private final Code code;

    public TripLeaveConflictException(String message, Code code) {
        super(message);
        this.code = code;
    }

    public enum Code {
        TRANSFER_REQUIRED,
        DELETE_TRIP_REQUIRED
    }
}
