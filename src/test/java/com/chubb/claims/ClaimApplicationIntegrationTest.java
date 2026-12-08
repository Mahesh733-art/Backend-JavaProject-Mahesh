package com.chubb.claims;

import com.chubb.claims.application.port.in.ClaimUseCases;
import com.chubb.claims.application.port.in.ClaimUseCases.AccessLevel;
import com.chubb.claims.application.port.in.ClaimUseCases.SubmitClaimCommand;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.application.exception.ClaimAccessDeniedException;
import com.chubb.claims.domain.ClaimDecision;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
class ClaimApplicationIntegrationTest {
    @Autowired
    private ClaimUseCases claims;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void clearDatabase() {
        jdbc.update("delete from claim_event_outbox");
        jdbc.update("delete from claim_activities");
        jdbc.update("delete from claims");
    }

    @Test
    void persistsLifecycleActivityAndExcludesSettledClaimsFromWorkload() {
        var claim = claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", new BigDecimal("1500.00")),
                "claimant@example.com");
        claims.pickUp(claim.getId(), "officer@example.com");
        claims.startReview(claim.getId(), "officer@example.com", "Review started");
        assertEquals(ClaimStatus.IN_REVIEW,
                claims.get(claim.getId(), "officer@example.com", AccessLevel.CLAIMS_OFFICER).getStatus());
        assertEquals(new BigDecimal("1500.0000"), claims.workload(Market.SG, null).get(0).exposure());

        claims.decide(claim.getId(), "officer@example.com", ClaimDecision.APPROVE, "Covered event");
        claims.settle(claim.getId(), "officer@example.com", new BigDecimal("1200.00"));

        assertEquals(ClaimStatus.SETTLED,
                claims.get(claim.getId(), "manager@example.com", AccessLevel.CLAIMS_MANAGER).getStatus());
        assertTrue(claims.workload(Market.SG, null).isEmpty());
        assertEquals(5, claims.activities(claim.getId(), "manager@example.com", AccessLevel.CLAIMS_MANAGER).size());
        assertEquals(1, claims.search(new ClaimSearch(null, Market.SG, null, 0, 20)).totalElements());
    }

    @Test
    void preventsClaimantFromReadingAnotherOwnersClaim() {
        var claim = claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");

        assertThrows(ClaimAccessDeniedException.class,
                () -> claims.get(claim.getId(), "other@example.com", AccessLevel.CLAIMANT));
    }

    @Test
    void recordsManagerAsActorWhenAssigningToOfficer() {
        var claim = claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");

        claims.assign(claim.getId(), "manager@example.com", "officer@example.com");

        var assignment = claims.activities(claim.getId(), "manager@example.com", AccessLevel.CLAIMS_MANAGER).get(1);
        assertEquals("manager@example.com", assignment.actor());
        assertEquals("Assigned to officer@example.com", assignment.details());
    }

    @Test
    void enforcesApiRolesAndExposesOpenApiDocumentation() throws Exception {
        mockMvc.perform(get("/api/v1/claims"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/claims")
                        .with(httpBasic("officer@example.com", "test-officer-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        String request = """
                {
                  "claimantName": "Alex Tan",
                  "market": "SG",
                  "type": "MOTOR",
                  "incidentDate": "%s",
                  "incidentDescription": "Vehicle damage",
                  "currency": "SGD",
                  "estimatedLiability": 1500.00
                }
                """.formatted(LocalDate.now().minusDays(1));
        mockMvc.perform(post("/api/v1/claims")
                        .with(httpBasic("claimant@example.com", "test-claimant-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claimantEmail").value("claimant@example.com"));
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }
}
