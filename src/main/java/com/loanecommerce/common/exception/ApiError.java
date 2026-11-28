package com.loanecommerce.common.exception;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Standard JSON error body returned by every failing endpoint. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldIssue> details) {

    public record FieldIssue(String field, String message) {
    }

    public static ApiError of(HttpStatus status, String code, String message, String path) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, path, null);
    }

    public static ApiError of(HttpStatus status, String code, String message, String path,
            List<FieldIssue> details) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, path, details);
    }
}
