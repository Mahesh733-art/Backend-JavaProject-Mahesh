package com.chubb.claims.application.exception;

public class ClaimAccessDeniedException extends RuntimeException {
    public ClaimAccessDeniedException() {
        super("You are not allowed to access this claim");
    }
}
