package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class ApartmentNotFoundException extends BaseException {

    public ApartmentNotFoundException(java.util.UUID id) {
        super(HttpStatus.NOT_FOUND, "APARTMENT_NOT_FOUND", "Apartment not found: " + id);
    }
}
