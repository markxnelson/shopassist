package com.example.shopassist.tools;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.model.SupportTicket;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Component
public class AgentTools {

    private static final int RETURN_WINDOW_DAYS = 30;
    private static final String DEFAULT_TICKET_PRIORITY = "NORMAL";
    private static final String OPEN_TICKET_STATUS = "OPEN";

    private final CustomerOrderRepository customerOrderRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final Clock clock;

    @Autowired
    public AgentTools(CustomerOrderRepository customerOrderRepository, SupportTicketRepository supportTicketRepository) {
        this(customerOrderRepository, supportTicketRepository, Clock.systemDefaultZone());
    }

    AgentTools(
            CustomerOrderRepository customerOrderRepository,
            SupportTicketRepository supportTicketRepository,
            Clock clock
    ) {
        this.customerOrderRepository = customerOrderRepository;
        this.supportTicketRepository = supportTicketRepository;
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
    @Transactional
    public String initiateReturn(
            @ToolParam(description = "The ShopAssist order ID, for example ORD-1001.") String orderId,
            @ToolParam(description = "The customer's reason for the return.") String reason
    ) {
        String normalizedOrderId = normalizeOrderId(orderId);
        if (!StringUtils.hasText(normalizedOrderId)) {
            return "Order ID is required.";
        }
        if (!StringUtils.hasText(reason)) {
            return "A return reason is required.";
        }

        // The demo validates the reason but intentionally keeps return state on the order only.
        return customerOrderRepository.findById(normalizedOrderId)
                .map(this::initiateReturnForOrder)
                .orElse("Order %s was not found, so a return could not be initiated.".formatted(normalizedOrderId));
    }

    @Tool(description = "Create a support ticket for an existing ShopAssist order.")
    @Transactional
    public String createSupportTicket(
            @ToolParam(description = "The ShopAssist order ID, for example ORD-1002.") String orderId,
            @ToolParam(description = "A short description of the customer issue.") String issue,
            @ToolParam(description = "Ticket priority such as LOW, NORMAL, HIGH, or URGENT.", required = false) String priority
    ) {
        String normalizedOrderId = normalizeOrderId(orderId);
        if (!StringUtils.hasText(normalizedOrderId)) {
            return "Order ID is required.";
        }
        if (!StringUtils.hasText(issue)) {
            return "A support issue is required.";
        }
        if (!customerOrderRepository.existsById(normalizedOrderId)) {
            return "Order %s was not found, so a support ticket was not created.".formatted(normalizedOrderId);
        }

        String normalizedPriority = normalizePriority(priority);
        supportTicketRepository.save(new SupportTicket(
                normalizedOrderId,
                issue.trim(),
                normalizedPriority,
                OPEN_TICKET_STATUS,
                LocalDateTime.now(clock)
        ));

        return "A %s-priority support ticket has been created for order %s."
                .formatted(normalizedPriority.toLowerCase(Locale.ROOT), normalizedOrderId);
    }

    private String initiateReturnForOrder(CustomerOrder order) {
        if (order.getStatus() == OrderStatus.PREPARING_RETURN) {
            return "A return has already been initiated for order %s.".formatted(order.getOrderId());
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            return "Order %s is currently %s and is not eligible for return until it has been delivered."
                    .formatted(order.getOrderId(), order.getStatus());
        }
        if (daysSincePurchase(order) > RETURN_WINDOW_DAYS) {
            return "Order %s is outside the %d-day return window."
                    .formatted(order.getOrderId(), RETURN_WINDOW_DAYS);
        }

        order.markPreparingReturn();
        customerOrderRepository.save(order);
        return "Return initiated for order %s. The order status is now %s."
                .formatted(order.getOrderId(), order.getStatus());
    }

    private long daysSincePurchase(CustomerOrder order) {
        return ChronoUnit.DAYS.between(order.getPurchaseDate(), LocalDate.now(clock));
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
