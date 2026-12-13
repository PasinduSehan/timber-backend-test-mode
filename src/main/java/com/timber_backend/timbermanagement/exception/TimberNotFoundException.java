package com.timber_backend.timbermanagement.exception;

public class TimberNotFoundException extends RuntimeException {
    public TimberNotFoundException(String message) {
        super(message);
    }
}
