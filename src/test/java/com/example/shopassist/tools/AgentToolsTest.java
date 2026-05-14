package com.example.shopassist.tools;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import com.example.shopassist.workflow.InMemoryWorkflowEventPublisher;
import com.example.shopassist.workflow.WorkflowEvent;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AgentToolsTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-05-13T12:00:00Z"),
            ZoneOffset.UTC
    );
    private static final ToolContext TOOL_CONTEXT = new ToolContext(Map.of("conversationId", "demo-1"));

    private final CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
    private final SupportTicketRepository supportTicketRepository = mock(SupportTicketRepository.class);
    private final InMemoryWorkflowEventPublisher workflowEventPublisher = new InMemoryWorkflowEventPublisher();
    private final AgentTools agentTools = new AgentTools(
            customerOrderRepository,
            supportTicketRepository,
            workflowEventPublisher,
            FIXED_CLOCK
    );

    @Test
    void lookupOrderStatusReturnsCurrentOrderDetails() {
        when(customerOrderRepository.findById("ORD-1002")).thenReturn(Optional.of(order(
                "ORD-1002",
                "Mechanical Keyboard",
                OrderStatus.SHIPPED,
                LocalDate.of(2026, 5, 8)
        )));

        assertThat(agentTools.lookupOrderStatus("ord-1002"))
                .isEqualTo("Order ORD-1002 for Mechanical Keyboard is currently SHIPPED.");

        verifyNoInteractions(supportTicketRepository);
        assertThat(workflowEventPublisher.events()).isEmpty();
    }

    @Test
    void lookupOrderStatusReturnsNotFoundForUnknownOrder() {
        when(customerOrderRepository.findById("ORD-9999")).thenReturn(Optional.empty());

        assertThat(agentTools.lookupOrderStatus("ORD-9999"))
                .isEqualTo("Order ORD-9999 was not found.");
    }

    @Test
    void initiateReturnPublishesWorkflowEventWithoutSavingOrder() {
        CustomerOrder order = order("ORD-1001", "Wireless Earbuds", OrderStatus.DELIVERED, LocalDate.of(2026, 5, 3));
        when(customerOrderRepository.findById("ORD-1001")).thenReturn(Optional.of(order));

        assertThat(agentTools.initiateReturn(" ord-1001 ", " defective ", TOOL_CONTEXT))
                .isEqualTo("Return workflow started for order ORD-1001.");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
        assertThat(workflowEventPublisher.events()).singleElement().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(WorkflowEvent.RETURN_REQUESTED);
            assertThat(event.eventId()).isNotNull();
            assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-05-13T12:00:00Z"));
            assertThat(event.conversationId()).isEqualTo("demo-1");
            assertThat(event.orderId()).isEqualTo("ORD-1001");
            assertThat(event.reason()).isEqualTo("defective");
            assertThat(event.issue()).isNull();
            assertThat(event.priority()).isNull();
        });
    }

    @Test
    void initiateReturnRejectsMissingOrderBeforePublishing() {
        when(customerOrderRepository.findById("ORD-9999")).thenReturn(Optional.empty());

        assertThat(agentTools.initiateReturn("ORD-9999", "defective", TOOL_CONTEXT))
                .isEqualTo("Order ORD-9999 was not found, so a return workflow could not be started.");

        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
        assertThat(workflowEventPublisher.events()).isEmpty();
    }

    @Test
    void initiateReturnRejectsBlankInputsBeforePublishing() {
        assertThat(agentTools.initiateReturn(" ", "defective", TOOL_CONTEXT))
                .isEqualTo("Order ID is required.");
        assertThat(agentTools.initiateReturn("ORD-1001", " ", TOOL_CONTEXT))
                .isEqualTo("A return reason is required.");

        assertThat(workflowEventPublisher.events()).isEmpty();
    }

    @Test
    void createSupportTicketPublishesWorkflowEventWithoutSavingTicket() {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);

        assertThat(agentTools.createSupportTicket("ord-1002", " shipping is stuck ", "high", TOOL_CONTEXT))
                .isEqualTo("Support ticket workflow started for order ORD-1002.");

        verifyNoInteractions(supportTicketRepository);
        assertThat(workflowEventPublisher.events()).singleElement().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(WorkflowEvent.SUPPORT_TICKET_REQUESTED);
            assertThat(event.eventId()).isNotNull();
            assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-05-13T12:00:00Z"));
            assertThat(event.conversationId()).isEqualTo("demo-1");
            assertThat(event.orderId()).isEqualTo("ORD-1002");
            assertThat(event.reason()).isNull();
            assertThat(event.issue()).isEqualTo("shipping is stuck");
            assertThat(event.priority()).isEqualTo("HIGH");
        });
    }

    @Test
    void createSupportTicketDefaultsUnknownPriorityToNormal() {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);

        assertThat(agentTools.createSupportTicket("ORD-1002", "shipping is stuck", "immediate-ish", TOOL_CONTEXT))
                .isEqualTo("Support ticket workflow started for order ORD-1002.");

        assertThat(workflowEventPublisher.events()).singleElement()
                .extracting(WorkflowEvent::priority)
                .isEqualTo("NORMAL");
    }

    @Test
    void createSupportTicketRejectsMissingOrderBeforePublishing() {
        when(customerOrderRepository.existsById("ORD-9999")).thenReturn(false);

        assertThat(agentTools.createSupportTicket("ORD-9999", "shipping is stuck", "HIGH", TOOL_CONTEXT))
                .isEqualTo("Order ORD-9999 was not found, so a support ticket workflow could not be started.");

        verifyNoInteractions(supportTicketRepository);
        assertThat(workflowEventPublisher.events()).isEmpty();
    }

    @Test
    void createSupportTicketRejectsBlankInputsBeforePublishing() {
        assertThat(agentTools.createSupportTicket(" ", "shipping is stuck", "HIGH", TOOL_CONTEXT))
                .isEqualTo("Order ID is required.");
        assertThat(agentTools.createSupportTicket("ORD-1002", " ", "HIGH", TOOL_CONTEXT))
                .isEqualTo("A support issue is required.");

        assertThat(workflowEventPublisher.events()).isEmpty();
    }

    @Test
    void workflowEventsUseUnknownConversationIdWhenToolContextIsMissing() {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);

        assertThat(agentTools.createSupportTicket("ORD-1002", "shipping is stuck", null, null))
                .isEqualTo("Support ticket workflow started for order ORD-1002.");

        assertThat(workflowEventPublisher.events()).singleElement()
                .extracting(WorkflowEvent::conversationId)
                .isEqualTo("unknown");
    }

    private CustomerOrder order(String orderId, String productName, OrderStatus status, LocalDate purchaseDate) {
        return new CustomerOrder(
                orderId,
                productName,
                1,
                new BigDecimal("99.99"),
                status,
                purchaseDate,
                "123 Demo Street"
        );
    }
}
