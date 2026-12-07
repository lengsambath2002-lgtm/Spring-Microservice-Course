package com.lsb.portal.employee.exception;

// Thrown when an id does not exist → 404 (see GlobalExceptionHandler)
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
