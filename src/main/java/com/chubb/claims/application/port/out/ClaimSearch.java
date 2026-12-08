package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;

public record ClaimSearch(ClaimStatus status, Market market, String officerId, int page, int size) {
    public ClaimSearch {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
