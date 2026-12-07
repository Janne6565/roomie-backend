package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class OwnerCannotLeaveException extends BaseException {

    public OwnerCannotLeaveException() {
        super(HttpStatus.CONFLICT, "OWNER_CANNOT_LEAVE", "The owner cannot leave; delete the apartment instead");
    }
}
