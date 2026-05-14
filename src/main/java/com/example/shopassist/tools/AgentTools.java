package com.example.shopassist.tools;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import com.example.shopassist.workflow.WorkflowEvent;
import com.example.shopassist.workflow.WorkflowEventPublisher;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Component
public class AgentTools {

    private static final String DEFAULT_TICKET_PRIORITY = "NORMAL";
    private static final String UNKNOWN_CONVERSATION_ID = "unknown";

    private final CustomerOrderRepository customerOrderRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final WorkflowEventPublisher workflowEventPublisher;
    private final Clock clock;

    @Autowired
    public AgentTools(
            CustomerOrderRepository customerOrderRepository,
            SupportTicketRepository supportTicketRepository,
            WorkflowEventPublisher workflowEventPublisher
    ) {
        this(customerOrderRepository, supportTicketRepository, workflowEventPublisher, Clock.systemDefaultZone());
    }

    AgentTools(
            CustomerOrderRepository customerOrderRepository,
            SupportTicketRepository supportTicketRepository,
            WorkflowEventPublisher workflowEventPublisher,
            Clock clock
    ) {
        this.customerOrderRepository = customerOrderRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.workflowEventPublisher = workflowEventPublisher;
        this.clock = clock;
    }

    @Tool(description = "Look up the current status and basic details for a ShopAssist order.")
    @Transactional(readOnly = true)
    public String lookupOrderStatus(
            @ToolParam(description = "The ShopAssist order ID, for example ORD-1002.") String orderId
    ) {
        String normalizedOrderId = normalizeOrderId(orderId);
        if (!StringUtils.hasText(normalizedOrderId)) {
            return "Order ID is required.";
        }

        return customerOrderRepository.findById(normalizedOrderId)
                .map(order -> "Order %s for %s is currently %s."
                        .formatted(order.getOrderId(), order.getProductName(), order.getStatus()))
                .orElse("Order %s was not found.".formatted(normalizedOrderId));
    }

    @Tool(description = "Initiate a return for an eligible delivered ShopAssist order after backend validation.")
    @Transactional(readOnly = true)
    public String initiateReturn(
            @ToolParam(description = "The ShopAssist order ID, for example ORD-1001.") String orderId,
            @ToolParam(description = "The customer's reason for the return.") String reason,
            ToolContext toolContext
    ) {
        String normalizedOrderId = normalizeOrderId(orderId);
        if (!StringUtils.hasText(normalizedOrderId)) {
            return "Order ID is required.";
        }
        if (!StringUtils.hasText(reason)) {
            return "A return reason is required.";
        }

        if (customerOrderRepository.findById(normalizedOrderId).isEmpty()) {
            return "Order %s was not found, so a return workflow could not be started.".formatted(normalizedOrderId);
        }

        workflowEventPublisher.publish(new WorkflowEvent(
                WorkflowEvent.RETURN_REQUESTED,
                UUID.randomUUID(),
                Instant.now(clock),
                conversationId(toolContext),
                normalizedOrderId,
                reason.trim(),
                null,
                null
        ));

        return "Return workflow started for order %s.".formatted(normalizedOrderId);
    }

    @Tool(description = "Create a support ticket for an existing ShopAssist order.")
    @Transactional(readOnly = true)
    public String createSupportTicket(
            @ToolParam(description = "The ShopAssist order ID, for example ORD-1002.") String orderId,
            @ToolParam(description = "A short description of the customer issue.") String issue,
            @ToolParam(description = "Ticket priority such as LOW, NORMAL, HIGH, or URGENT.", required = false) String priority,
            ToolContext toolContext
    ) {
        String normalizedOrderId = normalizeOrderId(orderId);
        if (!StringUtils.hasText(normalizedOrderId)) {
            return "Order ID is required.";
        }
        if (!StringUtils.hasText(issue)) {
            return "A support issue is required.";
        }
        if (!customerOrderRepository.existsById(normalizedOrderId)) {
            return "Order %s was not found, so a support ticket workflow could not be started.".formatted(normalizedOrderId);
        }

        String normalizedPriority = normalizePriority(priority);
        workflowEventPublisher.publish(new WorkflowEvent(
                WorkflowEvent.SUPPORT_TICKET_REQUESTED,
                UUID.randomUUID(),
                Instant.now(clock),
                conversationId(toolContext),
                normalizedOrderId,
                null,
                issue.trim(),
                normalizedPriority
        ));

        return "Support ticket workflow started for order %s.".formatted(normalizedOrderId);
    }

    private String conversationId(ToolContext toolContext) {
        Map<String, Object> context = toolContext == null ? Map.of() : toolContext.getContext();
        Object conversationId = context.get("conversationId");
        return conversationId instanceof String value && StringUtils.hasText(value)
                ? value
                : UNKNOWN_CONVERSATION_ID;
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
