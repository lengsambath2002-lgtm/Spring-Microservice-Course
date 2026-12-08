package com.lsb.portal.payroll.exception;

// Logged in, but not allowed to touch THIS request (e.g. not the employee's manager) → 403
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
