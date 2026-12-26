package com.minishop.exception;

import org.springframework.http.HttpStatus;

public class ShopException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    private ShopException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }

    public static ShopException invalid(String message) {
        return new ShopException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    public static ShopException missing(String resource) {
        return new ShopException(HttpStatus.NOT_FOUND, "NOT_FOUND", resource + " was not found.");
    }

    public static ShopException conflict(String code, String message) {
        return new ShopException(HttpStatus.CONFLICT, code, message);
    }
}
