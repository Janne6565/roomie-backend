package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class EmailTakenException extends BaseException {

    public EmailTakenException() {
        super(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists");
    }
}
