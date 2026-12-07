package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class BadGatewayException extends BaseException {

    public BadGatewayException(String detail) {
        super(HttpStatus.BAD_GATEWAY, "UPSTREAM_FAILED", detail);
    }
}
