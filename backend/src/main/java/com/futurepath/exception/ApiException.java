package com.futurepath.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception that carries an HTTP status and a stable machine-readable code.
 * The code lets the frontend react to a specific error (for example 2FA) without matching text.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
