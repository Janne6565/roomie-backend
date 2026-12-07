package com.janne6565.roomie.model.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class ApartmentFullException extends BaseException {

    public ApartmentFullException(int max) {
        super(HttpStatus.CONFLICT, "APARTMENT_FULL", "An apartment can have at most " + max + " people",
                Map.of("max", max));
    }
}
