package com.example.shopassist.workflow;

import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessageCreator;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JmsWorkflowEventPublisherTest {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    @Test
    void publishSerializesEventAsTextMessageToConfiguredQueue() throws Exception {
        JmsTemplate jmsTemplate = mock(JmsTemplate.class);
        JmsWorkflowEventPublisher publisher = new JmsWorkflowEventPublisher(
                jmsTemplate,
                objectMapper,
                "SHOPASSIST_WORKFLOW_TEQ"
        );
        WorkflowEvent event = new WorkflowEvent(
                WorkflowEvent.RETURN_REQUESTED,
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                Instant.parse("2026-05-13T12:00:00Z"),
                "demo-1",
                "ORD-1001",
                "defective",
                null,
                null
        );

        publisher.publish(event);

        ArgumentCaptor<MessageCreator> creatorCaptor = ArgumentCaptor.forClass(MessageCreator.class);
        verify(jmsTemplate).send(eq("SHOPASSIST_WORKFLOW_TEQ"), creatorCaptor.capture());

        Session session = mock(Session.class);
        TextMessage textMessage = mock(TextMessage.class);
        when(session.createTextMessage(anyString())).thenReturn(textMessage);

        assertThat(creatorCaptor.getValue().createMessage(session)).isSameAs(textMessage);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(session).createTextMessage(jsonCaptor.capture());

        assertThat(jsonCaptor.getValue()).contains("\"occurredAt\":\"2026-05-13T12:00:00Z\"");
        assertThat(jsonCaptor.getValue())
                .doesNotContain("\"issue\"")
                .doesNotContain("\"priority\"");
        assertThat(objectMapper.readValue(jsonCaptor.getValue(), WorkflowEvent.class)).isEqualTo(event);
    }
}
