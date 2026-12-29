package com.spendwise.exception;

/** Thrown when we would create something that already exists, e.g. same email twice (-> HTTP 409). */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
