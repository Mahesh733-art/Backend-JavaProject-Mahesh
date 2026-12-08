package com.chubb.claims.adapter.out.persistence;

import com.chubb.claims.application.port.out.ClaimEventPort;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

@Repository
class OutboxPersistenceAdapter implements ClaimEventPort {
    private final SpringDataOutboxRepository repository;
    private final ObjectMapper objectMapper;

    OutboxPersistenceAdapter(SpringDataOutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void record(ClaimLifecycleEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            repository.save(OutboxEventEntity.create(event.eventId(), event.claimId(), payload, event.occurredAt()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize claim lifecycle event", exception);
        }
    }
}
