package com.example.shopassist.workflow;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.model.SupportTicket;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Component
public class WorkflowEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowEventConsumer.class);
    private static final int RETURN_WINDOW_DAYS = 30;
    private static final String DEFAULT_TICKET_PRIORITY = "NORMAL";
    private static final String OPEN_TICKET_STATUS = "OPEN";

    private final ObjectMapper objectMapper;
    private final CustomerOrderRepository customerOrderRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final Clock clock;

    @Autowired
    public WorkflowEventConsumer(
            ObjectMapper objectMapper,
            CustomerOrderRepository customerOrderRepository,
            SupportTicketRepository supportTicketRepository
    ) {
        this(objectMapper, customerOrderRepository, supportTicketRepository, Clock.systemDefaultZone());
    }

    WorkflowEventConsumer(
            ObjectMapper objectMapper,
            CustomerOrderRepository customerOrderRepository,
            SupportTicketRepository supportTicketRepository,
            Clock clock
    ) {
        this.objectMapper = objectMapper;
        this.customerOrderRepository = customerOrderRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.clock = clock;
    }

    @JmsListener(destination = "${app.workflow.queue-name}")
    @Transactional
    public void onWorkflowEvent(String json) {
        WorkflowEvent event;
        try {
            event = objectMapper.readValue(json, WorkflowEvent.class);
        } catch (JacksonException e) {
            logger.error("Discarding malformed workflow event JSON: {}", e.getMessage());
            return;
        }
        if (event == null) {
            logger.error("Discarding empty workflow event JSON");
            return;
        }

        logger.info(
                "Received workflow event eventType={} eventId={} orderId={} conversationId={}",
                event.eventType(),
                event.eventId(),
                event.orderId(),
                event.conversationId()
        );

        switch (event.eventType()) {
            case WorkflowEvent.RETURN_REQUESTED -> handleReturnRequested(event);
            case WorkflowEvent.SUPPORT_TICKET_REQUESTED -> handleSupportTicketRequested(event);
            case null, default -> logger.error(
                    "Discarding unknown workflow event type eventType={} eventId={}",
                    event.eventType(),
                    event.eventId()
            );
        }
    }

    private void handleReturnRequested(WorkflowEvent event) {
        String orderId = normalizeOrderId(event.orderId());
        if (!StringUtils.hasText(orderId) || !StringUtils.hasText(event.reason())) {
            logger.error("Rejecting return workflow event with missing orderId or reason eventId={}", event.eventId());
            return;
        }

        CustomerOrder order = customerOrderRepository.findById(orderId)
                .orElse(null);
        if (order == null) {
            logger.warn("Rejecting return workflow event for missing order orderId={} eventId={}", orderId, event.eventId());
            return;
        }
        if (order.getStatus() == OrderStatus.PREPARING_RETURN) {
            logger.info("Return workflow already applied for orderId={} eventId={}", orderId, event.eventId());
            return;
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            logger.warn(
                    "Rejecting return workflow for ineligible status orderId={} status={} eventId={}",
                    orderId,
                    order.getStatus(),
                    event.eventId()
            );
            return;
        }
        if (ChronoUnit.DAYS.between(order.getPurchaseDate(), LocalDate.now(clock)) > RETURN_WINDOW_DAYS) {
            logger.warn("Rejecting return workflow outside return window orderId={} eventId={}", orderId, event.eventId());
            return;
        }

        order.markPreparingReturn();
        customerOrderRepository.save(order);
        logger.info("Return workflow updated order state orderId={} status={}", orderId, order.getStatus());
    }

    private void handleSupportTicketRequested(WorkflowEvent event) {
        String orderId = normalizeOrderId(event.orderId());
        if (!StringUtils.hasText(orderId) || !StringUtils.hasText(event.issue())) {
            logger.error("Rejecting support ticket workflow event with missing orderId or issue eventId={}", event.eventId());
            return;
        }
        if (!customerOrderRepository.existsById(orderId)) {
            logger.warn("Rejecting support ticket workflow for missing order orderId={} eventId={}", orderId, event.eventId());
            return;
        }

        String priority = normalizePriority(event.priority());
        SupportTicket ticket = new SupportTicket(
                orderId,
                event.issue().trim(),
                priority,
                OPEN_TICKET_STATUS,
                LocalDateTime.now(clock)
        );
        SupportTicket savedTicket = supportTicketRepository.save(ticket);
        logger.info(
                "Support ticket workflow created ticket ticketId={} orderId={} priority={}",
                savedTicket == null ? null : savedTicket.getTicketId(),
                orderId,
                priority
        );
    }

    private String normalizeOrderId(String orderId) {
        return StringUtils.hasText(orderId) ? orderId.trim().toUpperCase(Locale.ROOT) : "";
    }

    private String normalizePriority(String priority) {
        if (!StringUtils.hasText(priority)) {
            return DEFAULT_TICKET_PRIORITY;
        }

        String normalizedPriority = priority.trim().toUpperCase(Locale.ROOT);
        return switch (normalizedPriority) {
            case "LOW", "NORMAL", "HIGH", "URGENT" -> normalizedPriority;
            default -> DEFAULT_TICKET_PRIORITY;
        };
    }
}
