package com.example.shopassist.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
class JmsWorkflowEventPublisher implements WorkflowEventPublisher {

    private static final Logger logger = LoggerFactory.getLogger(JmsWorkflowEventPublisher.class);

    private final JmsTemplate jmsTemplate;
    private final ObjectMapper objectMapper;
    private final String queueName;

    JmsWorkflowEventPublisher(
            JmsTemplate jmsTemplate,
            ObjectMapper objectMapper,
            @Value("${app.workflow.queue-name}") String queueName
    ) {
        this.jmsTemplate = jmsTemplate;
        this.objectMapper = objectMapper;
        this.queueName = queueName;
    }

    @Override
    public void publish(WorkflowEvent event) {
        String json;
        try {
            json = objectMapper.writeValueAsString(event);
        } catch (JacksonException e) {
            throw new IllegalStateException("Workflow event could not be serialized", e);
        }

        jmsTemplate.send(queueName, session -> session.createTextMessage(json));
        logger.info(
                "Published workflow event eventType={} eventId={} orderId={} conversationId={}",
                event.eventType(),
                event.eventId(),
                event.orderId(),
                event.conversationId()
        );
    }
}
