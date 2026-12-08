package com.chubb.claims.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;
import java.util.Map;

@Schema(name = "ApiErrorResponse", description = "RFC 9457 problem details; validation failures include field errors.")
public record ApiErrorResponse(
        @Schema(description = "Problem type URI") URI type,
        @Schema(description = "Short problem title") String title,
        @Schema(description = "HTTP status code", example = "400") int status,
        @Schema(description = "Human-readable problem detail") String detail,
        @Schema(description = "Request URI that caused the problem") URI instance,
        @Schema(description = "Field-specific validation messages", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        Map<String, String> errors) {
}
