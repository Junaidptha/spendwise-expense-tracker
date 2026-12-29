package com.spendwise.exception;

/** Thrown when email or password is wrong at login (-> HTTP 401). */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
