package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

/** A viewer tried to change a shared apartment. */
public class ApartmentReadOnlyException extends BaseException {

    public ApartmentReadOnlyException(java.util.UUID id) {
        super(HttpStatus.FORBIDDEN, "READ_ONLY", "View-only access to apartment " + id);
    }
}
