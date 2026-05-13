package com.example.shopassist.tools;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.model.SupportTicket;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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

    private final CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
    private final SupportTicketRepository supportTicketRepository = mock(SupportTicketRepository.class);
    private final AgentTools agentTools = new AgentTools(
            customerOrderRepository,
            supportTicketRepository,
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
    }

    @Test
    void lookupOrderStatusReturnsNotFoundForUnknownOrder() {
        when(customerOrderRepository.findById("ORD-9999")).thenReturn(Optional.empty());

        assertThat(agentTools.lookupOrderStatus("ORD-9999"))
                .isEqualTo("Order ORD-9999 was not found.");
    }

    @Test
    void initiateReturnUpdatesEligibleOrder() {
        CustomerOrder order = order("ORD-1001", "Wireless Earbuds", OrderStatus.DELIVERED, LocalDate.of(2026, 5, 3));
        when(customerOrderRepository.findById("ORD-1001")).thenReturn(Optional.of(order));
        when(customerOrderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(agentTools.initiateReturn("ORD-1001", "defective"))
                .isEqualTo("Return initiated for order ORD-1001. The order status is now PREPARING_RETURN.");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING_RETURN);
        verify(customerOrderRepository).save(order);
    }

    @Test
    void initiateReturnRejectsMissingOrder() {
        when(customerOrderRepository.findById("ORD-9999")).thenReturn(Optional.empty());

        assertThat(agentTools.initiateReturn("ORD-9999", "defective"))
                .isEqualTo("Order ORD-9999 was not found, so a return could not be initiated.");
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void initiateReturnRejectsOrderThatIsNotDelivered() {
        CustomerOrder order = order("ORD-1004", "4K Monitor", OrderStatus.PROCESSING, LocalDate.of(2026, 5, 11));
        when(customerOrderRepository.findById("ORD-1004")).thenReturn(Optional.of(order));

        assertThat(agentTools.initiateReturn("ORD-1004", "defective"))
                .isEqualTo("Order ORD-1004 is currently PROCESSING and is not eligible for return until it has been delivered.");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PROCESSING);
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void initiateReturnRejectsOldOrder() {
        CustomerOrder order = order("ORD-1003", "USB-C Dock", OrderStatus.DELIVERED, LocalDate.of(2026, 3, 29));
        when(customerOrderRepository.findById("ORD-1003")).thenReturn(Optional.of(order));

        assertThat(agentTools.initiateReturn("ORD-1003", "defective"))
                .isEqualTo("Order ORD-1003 is outside the 30-day return window.");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void initiateReturnRejectsAlreadyInitiatedReturn() {
        CustomerOrder order = order("ORD-1001", "Wireless Earbuds", OrderStatus.PREPARING_RETURN, LocalDate.of(2026, 5, 3));
        when(customerOrderRepository.findById("ORD-1001")).thenReturn(Optional.of(order));

        assertThat(agentTools.initiateReturn("ORD-1001", "defective"))
                .isEqualTo("A return has already been initiated for order ORD-1001.");
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
    }

    @Test
    void createSupportTicketCreatesTicketForExistingOrder() {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);
        when(supportTicketRepository.save(any(SupportTicket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(agentTools.createSupportTicket("ord-1002", "shipping is stuck", "high"))
                .isEqualTo("A high-priority support ticket has been created for order ORD-1002.");

        ArgumentCaptor<SupportTicket> ticketCaptor = ArgumentCaptor.forClass(SupportTicket.class);
        verify(supportTicketRepository).save(ticketCaptor.capture());
        assertThat(ticketCaptor.getValue().getOrderId()).isEqualTo("ORD-1002");
        assertThat(ticketCaptor.getValue().getIssue()).isEqualTo("shipping is stuck");
        assertThat(ticketCaptor.getValue().getPriority()).isEqualTo("HIGH");
        assertThat(ticketCaptor.getValue().getStatus()).isEqualTo("OPEN");
        assertThat(ticketCaptor.getValue().getCreatedAt()).isEqualTo(LocalDateTime.parse("2026-05-13T12:00"));
    }

    @Test
    void createSupportTicketDefaultsUnknownPriorityToNormal() {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);
        when(supportTicketRepository.save(any(SupportTicket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(agentTools.createSupportTicket("ORD-1002", "shipping is stuck", "immediate-ish"))
                .isEqualTo("A normal-priority support ticket has been created for order ORD-1002.");

        ArgumentCaptor<SupportTicket> ticketCaptor = ArgumentCaptor.forClass(SupportTicket.class);
        verify(supportTicketRepository).save(ticketCaptor.capture());
        assertThat(ticketCaptor.getValue().getPriority()).isEqualTo("NORMAL");
    }

    @Test
    void createSupportTicketRejectsMissingOrder() {
        when(customerOrderRepository.existsById("ORD-9999")).thenReturn(false);

        assertThat(agentTools.createSupportTicket("ORD-9999", "shipping is stuck", "HIGH"))
                .isEqualTo("Order ORD-9999 was not found, so a support ticket was not created.");
        verify(supportTicketRepository, never()).save(any(SupportTicket.class));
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
