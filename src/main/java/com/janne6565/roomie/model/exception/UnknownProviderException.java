package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class UnknownProviderException extends BaseException {

    public UnknownProviderException(String provider) {
        super(HttpStatus.NOT_FOUND, "UNKNOWN_PROVIDER", "Sign-in provider not available: " + provider);
    }
}
