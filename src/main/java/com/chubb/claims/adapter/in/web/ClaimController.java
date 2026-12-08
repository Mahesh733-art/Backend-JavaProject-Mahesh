package com.chubb.claims.adapter.in.web;

import com.chubb.claims.application.port.in.ClaimUseCases;
import com.chubb.claims.application.port.in.ClaimUseCases.AccessLevel;
import com.chubb.claims.application.port.in.ClaimUseCases.SubmitClaimCommand;
import com.chubb.claims.application.port.out.ClaimPage;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.domain.Claim;
import com.chubb.claims.domain.ClaimDecision;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.Market;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/claims")
@Tag(name = "Claims", description = "Claim submission and lifecycle")
@SecurityRequirement(name = "basicAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request",
                content = @Content(mediaType = "application/problem+json",
                        schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required"),
        @ApiResponse(responseCode = "403", description = "Insufficient role or claim access"),
        @ApiResponse(responseCode = "404", description = "Claim not found"),
        @ApiResponse(responseCode = "409", description = "Invalid transition or concurrent update",
                content = @Content(mediaType = "application/problem+json",
                        schema = @Schema(implementation = ApiErrorResponse.class)))
})
public class ClaimController {
    private final ClaimUseCases claims;

    public ClaimController(ClaimUseCases claims) {
        this.claims = claims;
    }

    @PostMapping
    @Operation(summary = "Submit a claim")
    public ResponseEntity<ClaimResponse> submit(@Valid @RequestBody ClaimSubmissionRequest request,
                                                 Authentication authentication) {
        Claim claim = claims.submit(new SubmitClaimCommand(request.claimantName(), request.market(), request.type(),
                request.incidentDate(), request.incidentDescription(), request.currency(),
                request.estimatedLiability()), authentication.getName());
        return ResponseEntity.created(URI.create("/api/v1/claims/" + claim.getId()))
                .body(ClaimResponse.from(claim));
    }

    @GetMapping
    @Operation(summary = "Search claims (paged)")
    public PageResponse<ClaimResponse> search(@RequestParam(required = false) ClaimStatus status,
                                               @RequestParam(required = false) Market market,
                                               @RequestParam(required = false) String officer,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               Authentication authentication) {
        String officerFilter = hasRole(authentication, "CLAIMS_MANAGER") ? officer : authentication.getName();
        ClaimPage result = claims.search(new ClaimSearch(status, market, officerFilter, page, size));
        return PageResponse.from(result, result.content().stream().map(ClaimResponse::from).toList());
    }

    @GetMapping("/{id}")
    public ClaimResponse get(@PathVariable UUID id, Authentication authentication) {
        return ClaimResponse.from(claims.get(id, authentication.getName(), accessLevel(authentication)));
    }

    @GetMapping("/{id}/activities")
    public List<ClaimActivityResponse> activities(@PathVariable UUID id, Authentication authentication) {
        return claims.activities(id, authentication.getName(), accessLevel(authentication)).stream()
                .map(ClaimActivityResponse::from).toList();
    }

    @PostMapping("/{id}/assignment")
    public ClaimResponse assign(@PathVariable UUID id, @Valid @RequestBody AssignClaimRequest request,
                                Authentication authentication) {
        return ClaimResponse.from(claims.assign(id, authentication.getName(), request.officerId().trim()));
    }

    @PostMapping("/{id}/pickup")
    public ClaimResponse pickUp(@PathVariable UUID id, Authentication authentication) {
        return ClaimResponse.from(claims.pickUp(id, authentication.getName()));
    }

    @PostMapping("/{id}/review")
    public ClaimResponse startReview(@PathVariable UUID id, @Valid @RequestBody OfficerActionRequest request,
                                     Authentication authentication) {
        return ClaimResponse.from(claims.startReview(id, authentication.getName(), request.details().trim()));
    }

    @PostMapping("/{id}/information-requests")
    public ClaimResponse requestInformation(@PathVariable UUID id, @Valid @RequestBody OfficerActionRequest request,
                                            Authentication authentication) {
        return ClaimResponse.from(claims.requestInformation(id, authentication.getName(), request.details().trim()));
    }

    @PostMapping("/{id}/information")
    public ClaimResponse provideInformation(@PathVariable UUID id, @Valid @RequestBody OfficerActionRequest request,
                                             Authentication authentication) {
        return ClaimResponse.from(claims.provideInformation(id, authentication.getName(), request.details().trim()));
    }

    @PostMapping("/{id}/decisions")
    public ClaimResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request,
                                Authentication authentication) {
        return ClaimResponse.from(claims.decide(id, authentication.getName(), request.decision(),
                request.rationale().trim()));
    }

    @PostMapping("/{id}/settlement")
    public ClaimResponse settle(@PathVariable UUID id, @Valid @RequestBody SettlementRequest request,
                                Authentication authentication) {
        return ClaimResponse.from(claims.settle(id, authentication.getName(), request.amount()));
    }

    private AccessLevel accessLevel(Authentication authentication) {
        if (hasRole(authentication, "CLAIMS_MANAGER")) return AccessLevel.CLAIMS_MANAGER;
        if (hasRole(authentication, "CLAIMS_OFFICER")) return AccessLevel.CLAIMS_OFFICER;
        return AccessLevel.CLAIMANT;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_" + role));
    }
}
