package com.chubb.claims.adapter.in.web;

import com.chubb.claims.adapter.in.security.SecurityConfiguration;
import com.chubb.claims.application.port.in.ClaimUseCases;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClaimController.class)
@Import(SecurityConfiguration.class)
@TestPropertySource(properties = "claims.security.require-https=true")
class HttpsRequirementTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClaimUseCases claims;

    @Test
    void redirectsHttpRequestsToHttpsWhenEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/claims").secure(false))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://")));
    }
}
