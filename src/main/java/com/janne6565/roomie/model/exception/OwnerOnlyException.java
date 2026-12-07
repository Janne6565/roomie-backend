package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

/** Only the owner may delete an apartment, invite people or change roles. */
public class OwnerOnlyException extends BaseException {

    public OwnerOnlyException(String action) {
        super(HttpStatus.FORBIDDEN, "OWNER_ONLY", "Only the owner may " + action);
    }
}
