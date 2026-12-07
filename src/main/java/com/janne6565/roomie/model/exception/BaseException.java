package com.janne6565.roomie.model.exception;

import java.util.Map;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Parent of every domain exception. {@code code} is a stable machine-readable reason the client
 * maps to its own (German) copy; {@code detail} is English and meant for logs and developers.
 */
@Getter
public abstract class BaseException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String detail;
    private final Map<String, Object> properties;

    protected BaseException(HttpStatus status, String code, String detail) {
        this(status, code, detail, Map.of());
    }

    protected BaseException(HttpStatus status, String code, String detail, Map<String, Object> properties) {
        super(detail);
        this.status = status;
        this.code = code;
        this.detail = detail;
        this.properties = properties;
    }
}
