package com.lsb.portal.payroll.exception;

// Clashes with existing data, e.g. overlapping leave or a request that is no longer PENDING → 409
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
