package com.janne6565.roomie.model.exception;

import java.util.UUID;
import org.springframework.http.HttpStatus;

public class MemberNotFoundException extends BaseException {

    public MemberNotFoundException(UUID userId) {
        super(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "No member " + userId);
    }
}
