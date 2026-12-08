package com.chubb.claims.adapter.in.web;

import com.chubb.claims.application.port.in.ClaimUseCases;
import com.chubb.claims.domain.Market;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/workload")
@Tag(name = "Workload", description = "Open claim counts and liability exposure")
@SecurityRequirement(name = "basicAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Authentication required"),
        @ApiResponse(responseCode = "403", description = "Insufficient role",
                content = @Content(mediaType = "application/problem+json",
                        schema = @Schema(implementation = ApiErrorResponse.class)))
})
public class WorkloadController {
    private final ClaimUseCases claims;

    public WorkloadController(ClaimUseCases claims) {
        this.claims = claims;
    }

    @GetMapping
    @Operation(summary = "Get workload grouped by market, currency, officer, and status")
    public List<WorkloadResponse> get(@RequestParam(required = false) Market market,
                                      @RequestParam(required = false) String officer,
                                      Authentication authentication) {
        boolean manager = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_CLAIMS_MANAGER"));
        String filter = manager ? officer : authentication.getName();
        return claims.workload(market, filter).stream().map(WorkloadResponse::from).toList();
    }
}
