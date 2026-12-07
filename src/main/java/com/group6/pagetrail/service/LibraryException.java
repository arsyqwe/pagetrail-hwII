package com.group6.pagetrail.service;

import org.springframework.http.HttpStatus;

/** Business error with an HTTP status and a stable machine-readable code (e.g. LOAN_LIMIT_REACHED). */
public class LibraryException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public LibraryException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static LibraryException notFound(String what, Object id) {
        return new LibraryException(HttpStatus.NOT_FOUND, what.toUpperCase() + "_NOT_FOUND", what + " #" + id + " was not found");
    }

    public static LibraryException conflict(String code, String message) {
        return new LibraryException(HttpStatus.CONFLICT, code, message);
    }

    public static LibraryException rule(String code, String message) {
        return new LibraryException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
