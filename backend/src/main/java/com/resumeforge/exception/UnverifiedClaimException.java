package com.resumeforge.exception;

import java.util.List;

public class UnverifiedClaimException extends RuntimeException {
    private final List<String> unapprovedClaims;

    public UnverifiedClaimException(String message, List<String> unapprovedClaims) {
        super(message);
        this.unapprovedClaims = unapprovedClaims;
    }

    public List<String> getUnapprovedClaims() {
        return unapprovedClaims;
    }
}
