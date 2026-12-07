package com.lsb.portal.employee.exception;

// Thrown when the request clashes with existing data, e.g. a duplicate email → 409
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
