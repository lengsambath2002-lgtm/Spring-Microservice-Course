package com.lsb.portal.attendance.exception;

// A service we need (employee-service) is down and there is no safe fallback → 503
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
