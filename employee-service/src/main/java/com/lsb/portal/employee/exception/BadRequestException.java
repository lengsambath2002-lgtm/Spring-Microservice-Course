package com.lsb.portal.employee.exception;

// Thrown when the data is well-formed but breaks a business rule, e.g. "you can't manage yourself" → 400
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
