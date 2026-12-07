package com.janne6565.roomie.model.exception;

import org.springframework.http.HttpStatus;

public class DocumentTooLargeException extends BaseException {

    public DocumentTooLargeException(int limit) {
        super(HttpStatus.CONTENT_TOO_LARGE, "DOCUMENT_TOO_LARGE", "The plan is larger than " + limit + " bytes");
    }
}
