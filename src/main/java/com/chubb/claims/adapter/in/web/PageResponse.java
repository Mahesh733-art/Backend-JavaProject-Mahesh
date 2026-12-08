package com.chubb.claims.adapter.in.web;

import com.chubb.claims.application.port.out.ClaimPage;

import java.util.List;

public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    static <T> PageResponse<T> from(ClaimPage page, List<T> content) {
        int pages = page.totalElements() == 0 ? 0
                : (int) Math.ceil((double) page.totalElements() / page.size());
        return new PageResponse<>(content, page.page(), page.size(), page.totalElements(), pages);
    }
}
