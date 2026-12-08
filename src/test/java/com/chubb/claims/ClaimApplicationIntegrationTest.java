package com.chubb.claims;

import com.chubb.claims.adapter.out.persistence.SpringDataOutboxRepository;
import com.chubb.claims.application.exception.ClaimAccessDeniedException;
import com.chubb.claims.application.port.in.ClaimUseCases;
import com.chubb.claims.application.port.in.ClaimUseCases.AccessLevel;
import com.chubb.claims.application.port.in.ClaimUseCases.SubmitClaimCommand;
import com.chubb.claims.application.port.out.ClaimSearch;
import com.chubb.claims.domain.ClaimDecision;
import com.chubb.claims.domain.ClaimStatus;
import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SpringDataOutboxRepository outboxEvents;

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
        var submission = mockMvc.perform(post("/api/v1/claims")
                        .with(httpBasic("claimant@example.com", "test-claimant-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claimantEmail").doesNotExist())
                .andReturn();
        String claimId = objectMapper.readTree(submission.getResponse().getContentAsString())
                .get("id").asText();
        mockMvc.perform(get("/api/v1/claims/" + claimId + "/activities")
                        .with(httpBasic("manager@example.com", "test-manager-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actor").value("CLAIMANT"))
                .andExpect(content().string(not(containsString("claimant@example.com"))));
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.ApiErrorResponse").exists());
    }

    @Test
    void scopesOfficerWorkloadToAuthenticatedOfficer() throws Exception {
        var first = claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");
        var second = claims.submit(new SubmitClaimCommand("Sam Lee", Market.SG, ClaimType.PROPERTY,
                LocalDate.now().minusDays(1), "Property damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");
        claims.pickUp(first.getId(), "officer@example.com");
        claims.pickUp(second.getId(), "officer-two@example.com");

        mockMvc.perform(get("/api/v1/workload?market=SG")
                        .with(httpBasic("officer@example.com", "test-officer-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].assignedOfficer").value("officer@example.com"));
    }

    @Test
    void allowsOnlyOneConcurrentPickup() throws Exception {
        var claim = claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");
        var executor = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/claims/" + claim.getId() + "/pickup")
                                .with(httpBasic("officer@example.com", "test-officer-password")))
                        .andReturn().getResponse().getStatus();
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/claims/" + claim.getId() + "/pickup")
                                .with(httpBasic("officer@example.com", "test-officer-password")))
                        .andReturn().getResponse().getStatus();
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            var statuses = java.util.List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertEquals(1, statuses.stream().filter(status -> status == 200).count());
            assertEquals(1, statuses.stream().filter(status -> status == 409).count());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void excludesDeadLetteredOutboxRowsFromThePublishQueue() {
        claims.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.now().minusDays(1), "Vehicle damage", "SGD", BigDecimal.ZERO),
                "claimant@example.com");
        var eventId = jdbc.queryForObject("select id from claim_event_outbox", java.util.UUID.class);
        jdbc.update("update claim_event_outbox set dead_lettered_at = current_timestamp where id = ?", eventId);

        assertTrue(outboxEvents.findTop100ByPublishedAtIsNullAndDeadLetteredAtIsNullOrderByCreatedAtAsc().isEmpty());
    }
}
