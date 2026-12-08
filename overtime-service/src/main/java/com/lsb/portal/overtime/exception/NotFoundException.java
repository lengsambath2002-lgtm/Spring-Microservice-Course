package com.lsb.portal.overtime.exception;

// The id does not exist → 404
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
