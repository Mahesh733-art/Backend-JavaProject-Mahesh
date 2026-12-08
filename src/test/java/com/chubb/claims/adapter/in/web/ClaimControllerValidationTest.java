package com.chubb.claims.adapter.in.web;

import com.chubb.claims.adapter.in.security.SecurityConfiguration;
import com.chubb.claims.application.port.in.ClaimUseCases;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.verifyNoInteractions;

@WebMvcTest(ClaimController.class)
@Import(SecurityConfiguration.class)
class ClaimControllerValidationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClaimUseCases claims;

    @Test
    void rejectsFutureIncidentDateWithFieldValidationDetails() throws Exception {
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
                """.formatted(LocalDate.now().plusDays(1));

        mockMvc.perform(post("/api/v1/claims")
                        .with(httpBasic("claimant@example.com", "test-claimant-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.incidentDate").exists());
        verifyNoInteractions(claims);
    }

    @Test
    void rejectsInvalidCurrencyAndBlankClaimantName() throws Exception {
        String request = """
                {
                  "claimantName": " ",
                  "market": "SG",
                  "type": "MOTOR",
                  "incidentDate": "%s",
                  "incidentDescription": "Vehicle damage",
                  "currency": "SG",
                  "estimatedLiability": 1500.00
                }
                """.formatted(LocalDate.now().minusDays(1));

        mockMvc.perform(post("/api/v1/claims")
                        .with(httpBasic("claimant@example.com", "test-claimant-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.claimantName").exists())
                .andExpect(jsonPath("$.errors.currency").exists());
        verifyNoInteractions(claims);
    }
}
