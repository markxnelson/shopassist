package com.example.shopassist.workflow;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkflowEvent(
        String eventType,
        UUID eventId,
        Instant occurredAt,
        String conversationId,
        String orderId,
        String reason,
        String issue,
        String priority
) {
    public static final String RETURN_REQUESTED = "RETURN_REQUESTED";
    public static final String SUPPORT_TICKET_REQUESTED = "SUPPORT_TICKET_REQUESTED";
}
