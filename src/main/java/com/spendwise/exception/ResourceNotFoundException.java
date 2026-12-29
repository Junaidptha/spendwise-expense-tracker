package com.spendwise.exception;

/** Thrown when something does not exist OR belongs to another user (-> HTTP 404). */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
