package com.janne6565.roomie.model.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** The client edited an older revision than the server holds; it carries the current one. */
public class RevisionConflictException extends BaseException {

    public RevisionConflictException(long currentRevision) {
        super(HttpStatus.CONFLICT, "REVISION_CONFLICT", "The apartment changed on another device",
                Map.of("currentRevision", currentRevision));
    }
}
