package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class PolyPizzaDisabledException extends BaseException {

    public PolyPizzaDisabledException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, "POLY_PIZZA_DISABLED", "Poly Pizza is not set up on this server");
    }
}
