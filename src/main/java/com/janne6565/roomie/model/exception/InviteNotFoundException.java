package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class InviteNotFoundException extends BaseException {

    public InviteNotFoundException() {
        super(HttpStatus.NOT_FOUND, "INVITE_NOT_FOUND", "No such invite link");
    }
}
