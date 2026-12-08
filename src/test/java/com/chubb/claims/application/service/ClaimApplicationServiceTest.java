package com.chubb.claims.application.service;

import com.chubb.claims.application.port.out.ClaimActivityRepositoryPort;
import com.chubb.claims.application.port.out.ClaimEventPort;
import com.chubb.claims.application.port.out.ClaimRepositoryPort;
import com.chubb.claims.application.port.in.ClaimUseCases.SubmitClaimCommand;
import com.chubb.claims.domain.ClaimActivity;
import com.chubb.claims.domain.ClaimActivityType;
import com.chubb.claims.domain.ClaimType;
import com.chubb.claims.domain.Market;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClaimApplicationServiceTest {
    @Mock
    private ClaimRepositoryPort claims;
    @Mock
    private ClaimActivityRepositoryPort activities;
    @Mock
    private ClaimEventPort events;

    @Test
    void submitPersistsClaimActivityAndLifecycleEventThroughPorts() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        when(claims.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(activities.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new ClaimApplicationService(claims, activities, events,
                Clock.fixed(now, ZoneOffset.UTC));

        var claim = service.submit(new SubmitClaimCommand("Alex Tan", Market.SG, ClaimType.MOTOR,
                LocalDate.of(2025, 12, 31), "Vehicle damage", "SGD", new BigDecimal("1500.00")),
                "alex@example.com");

        assertEquals("alex@example.com", claim.getClaimantEmail());
        ArgumentCaptor<ClaimActivity> activity = ArgumentCaptor.forClass(ClaimActivity.class);
        verify(activities).save(activity.capture());
        assertEquals(ClaimActivityType.SUBMITTED, activity.getValue().type());
        assertEquals(now, activity.getValue().createdAt());
        ArgumentCaptor<ClaimEventPort.ClaimLifecycleEvent> event =
                ArgumentCaptor.forClass(ClaimEventPort.ClaimLifecycleEvent.class);
        verify(events).record(event.capture());
        assertEquals(claim.getId(), event.getValue().claimId());
        assertEquals(ClaimActivityType.SUBMITTED.name(), event.getValue().activityType());
    }
}
