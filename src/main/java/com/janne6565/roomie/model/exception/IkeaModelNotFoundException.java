package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class IkeaModelNotFoundException extends BaseException {

    public IkeaModelNotFoundException(String itemNo) {
        super(HttpStatus.NOT_FOUND, "IKEA_MODEL_NOT_FOUND", "IKEA has no 3D model for " + itemNo);
    }
}
