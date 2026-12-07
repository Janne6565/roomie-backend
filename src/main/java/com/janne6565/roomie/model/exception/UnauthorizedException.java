package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends BaseException {

    public UnauthorizedException(String detail) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", detail);
    }
}
