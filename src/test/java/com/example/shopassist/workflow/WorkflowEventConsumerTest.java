package com.example.shopassist.workflow;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.model.SupportTicket;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WorkflowEventConsumerTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-05-13T12:00:00Z"),
            ZoneOffset.UTC
    );

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
    private final CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
    private final SupportTicketRepository supportTicketRepository = mock(SupportTicketRepository.class);
    private final WorkflowEventConsumer consumer = new WorkflowEventConsumer(
            objectMapper,
            customerOrderRepository,
            supportTicketRepository,
            FIXED_CLOCK
    );

    @Test
    void returnEventSuccessUpdatesOrderStatus() throws Exception {
        CustomerOrder order = order("ORD-1001", OrderStatus.DELIVERED, LocalDate.of(2026, 5, 3));
        when(customerOrderRepository.findById("ORD-1001")).thenReturn(Optional.of(order));

        consumer.onWorkflowEvent(json(new WorkflowEvent(
                WorkflowEvent.RETURN_REQUESTED,
                UUID.randomUUID(),
                Instant.parse("2026-05-13T12:00:00Z"),
                "demo-1",
                "ORD-1001",
                "defective",
                null,
                null
        )));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING_RETURN);
        verify(customerOrderRepository).save(order);
        verifyNoInteractions(supportTicketRepository);
    }

    @Test
    void oldReturnEventRejectsWithoutSaving() throws Exception {
        CustomerOrder order = order("ORD-1003", OrderStatus.DELIVERED, LocalDate.of(2026, 3, 29));
        when(customerOrderRepository.findById("ORD-1003")).thenReturn(Optional.of(order));

        consumer.onWorkflowEvent(json(new WorkflowEvent(
                WorkflowEvent.RETURN_REQUESTED,
                UUID.randomUUID(),
                Instant.parse("2026-05-13T12:00:00Z"),
                "demo-1",
                "ORD-1003",
                "defective",
                null,
                null
        )));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verify(customerOrderRepository, never()).save(any(CustomerOrder.class));
        verifyNoInteractions(supportTicketRepository);
    }

    @Test
    void supportTicketEventCreatesOpenTicketWithNormalizedPriority() throws Exception {
        when(customerOrderRepository.existsById("ORD-1002")).thenReturn(true);
        when(supportTicketRepository.save(any(SupportTicket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        consumer.onWorkflowEvent(json(new WorkflowEvent(
                WorkflowEvent.SUPPORT_TICKET_REQUESTED,
                UUID.randomUUID(),
                Instant.parse("2026-05-13T12:00:00Z"),
                "demo-1",
                "ord-1002",
                null,
                "shipping is stuck",
                "high"
        )));

        ArgumentCaptor<SupportTicket> ticketCaptor = ArgumentCaptor.forClass(SupportTicket.class);
        verify(supportTicketRepository).save(ticketCaptor.capture());
        assertThat(ticketCaptor.getValue().getOrderId()).isEqualTo("ORD-1002");
        assertThat(ticketCaptor.getValue().getIssue()).isEqualTo("shipping is stuck");
        assertThat(ticketCaptor.getValue().getPriority()).isEqualTo("HIGH");
        assertThat(ticketCaptor.getValue().getStatus()).isEqualTo("OPEN");
        assertThat(ticketCaptor.getValue().getCreatedAt()).isEqualTo(LocalDateTime.parse("2026-05-13T12:00"));
    }

    @Test
    void unknownEventTypeReturnsWithoutTouchingRepositories() throws Exception {
        String json = json(new WorkflowEvent(
                "BOGUS_EVENT",
                UUID.randomUUID(),
                Instant.parse("2026-05-13T12:00:00Z"),
                "demo-1",
                "ORD-1001",
                null,
                null,
                null
        ));

        assertThatCode(() -> consumer.onWorkflowEvent(json)).doesNotThrowAnyException();

        verifyNoInteractions(customerOrderRepository, supportTicketRepository);
    }

    @Test
    void malformedEventJsonReturnsWithoutTouchingRepositories() {
        assertThatCode(() -> consumer.onWorkflowEvent("{not json")).doesNotThrowAnyException();

        verifyNoInteractions(customerOrderRepository, supportTicketRepository);
    }

    private String json(WorkflowEvent event) throws Exception {
        return objectMapper.writeValueAsString(event);
    }

    private CustomerOrder order(String orderId, OrderStatus status, LocalDate purchaseDate) {
        return new CustomerOrder(
                orderId,
                "Demo Product",
                1,
                new BigDecimal("99.99"),
                status,
                purchaseDate,
                "123 Demo Street"
        );
    }
}
