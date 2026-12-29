package com.spendwise.dto;

/** Returned after register/login: the JWT the frontend must send on every later request. */
public record AuthResponse(String token, String name, String email) {
}
