package com.chubb.claims.application.port.out;

import com.chubb.claims.domain.Claim;

import java.util.List;

public record ClaimPage(List<Claim> content, long totalElements, int page, int size) {
}
