package com.chubb.claims.domain;

public class InvalidClaimTransitionException extends RuntimeException {
    public InvalidClaimTransitionException(String message) {
        super(message);
    }
}
