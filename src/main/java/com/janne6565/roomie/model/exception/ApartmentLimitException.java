package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class ApartmentLimitException extends BaseException {

    public ApartmentLimitException(int limit) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "APARTMENT_LIMIT", "At most " + limit + " synced apartments per account");
    }
}
