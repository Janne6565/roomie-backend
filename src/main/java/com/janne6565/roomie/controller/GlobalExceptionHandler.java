package com.janne6565.roomie.controller;

import com.janne6565.roomie.model.exception.BaseException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * Every error is an RFC 7807 problem with a stable {@code code} the client translates. Field
 * validation errors list the failing fields, so forms can point at them.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log4xx = LoggerFactory.getLogger("roomie.http.4xx");
    private static final Logger log5xx = LoggerFactory.getLogger("roomie.http.5xx");
    private static final String CODE = "code";

    @ExceptionHandler(BaseException.class)
    public ProblemDetail handle(BaseException ex) {
        if (ex.getStatus().is5xxServerError()) {
            log5xx.error("{} {}", ex.getStatus().value(), ex.getDetail(), ex);
        } else {
            log4xx.debug("{} {}: {}", ex.getStatus().value(), ex.getCode(), ex.getDetail());
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getDetail());
        problem.setProperty(CODE, ex.getCode());
        ex.getProperties().forEach(problem::setProperty);
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handle(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getCode()));
        log4xx.debug("400 validation failed: {}", errors.keySet());
        return validationProblem("Invalid fields: " + String.join(", ", errors.keySet()), errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handle(HandlerMethodValidationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result ->
                errors.putIfAbsent(result.getMethodParameter().getParameterName(), "Invalid"));
        return validationProblem("Invalid parameters", errors);
    }

    /** Never echo the body back: on an auth endpoint that would put a password in the response. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handle(HttpMessageNotReadableException ex) {
        // The message names the field and type, not the value, so it is safe to log at debug.
        log4xx.debug("400 unreadable body: {}", ex.getMostSpecificCause().getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed request body");
        problem.setProperty(CODE, "MALFORMED_BODY");
        return problem;
    }

    private static ProblemDetail validationProblem(String detail, Map<String, String> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setProperty(CODE, "VALIDATION_FAILED");
        problem.setProperty("errors", errors);
        return problem;
    }
}
