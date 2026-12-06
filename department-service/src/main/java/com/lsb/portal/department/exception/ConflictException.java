package com.lsb.portal.department.exception;

// Thrown when the request clashes with existing data, e.g. a duplicate code → 409
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
