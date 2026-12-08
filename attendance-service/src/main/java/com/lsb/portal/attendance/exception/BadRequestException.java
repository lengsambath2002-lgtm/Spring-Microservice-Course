package com.lsb.portal.attendance.exception;

// Data breaks a business rule, e.g. endDate before startDate → 400
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
