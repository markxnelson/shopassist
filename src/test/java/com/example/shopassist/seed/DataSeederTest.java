package com.example.shopassist.seed;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jms.core.JmsTemplate;
import jakarta.jms.Message;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataSeederTest {

    @Test
    void runSeedsOrdersAndPolicies() throws Exception {
        CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
        VectorStore vectorStore = mock(VectorStore.class);
        JmsTemplate jmsTemplate = mock(JmsTemplate.class);
        when(jmsTemplate.receive("SHOPASSIST_WORKFLOW_TEQ")).thenReturn(null);

        DataSeeder dataSeeder = new DataSeeder(
                customerOrderRepository,
                vectorStore,
                jmsTemplate,
                "SHOPASSIST_WORKFLOW_TEQ"
        );

        dataSeeder.run(new DefaultApplicationArguments(new String[0]));

        verify(jmsTemplate, atLeastOnce()).receive("SHOPASSIST_WORKFLOW_TEQ");
        ArgumentCaptor<CustomerOrder> orderCaptor = ArgumentCaptor.forClass(CustomerOrder.class);
        verify(customerOrderRepository, times(4)).save(orderCaptor.capture());
        assertThat(orderCaptor.getAllValues())
                .extracting(CustomerOrder::getOrderId)
                .containsExactly("ORD-1001", "ORD-1002", "ORD-1003", "ORD-1004");

        CustomerOrder returnEligibleOrder = orderCaptor.getAllValues().getFirst();
        CustomerOrder oldOrder = orderCaptor.getAllValues().get(2);
        assertThat(returnEligibleOrder.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(returnEligibleOrder.getPurchaseDate()).isAfterOrEqualTo(java.time.LocalDate.now().minusDays(30));
        assertThat(oldOrder.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(oldOrder.getPurchaseDate()).isBefore(java.time.LocalDate.now().minusDays(30));

        ArgumentCaptor<List<Document>> documentsCaptor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(documentsCaptor.capture());

        List<Document> seededDocuments = documentsCaptor.getValue();
        assertThat(seededDocuments).hasSize(4);
        assertThat(seededDocuments)
                .extracting(document -> document.getMetadata().get("type"))
                .containsOnly("policy");
        assertThat(seededDocuments)
                .extracting(document -> document.getMetadata().get("code"))
                .containsExactly("POL-RETURN-30", "POL-DAMAGE-01", "POL-SHIP-DELAY", "POL-REFUND-ETA");
    }

    @Test
    void runResetsDemoOrdersAndStillSeedsPolicies() throws Exception {
        CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
        VectorStore vectorStore = mock(VectorStore.class);
        JmsTemplate jmsTemplate = mock(JmsTemplate.class);
        Message staleMessage = mock(Message.class);
        when(jmsTemplate.receive("SHOPASSIST_WORKFLOW_TEQ")).thenReturn(staleMessage).thenReturn(null);
        Map<String, CustomerOrder> storedOrders = new LinkedHashMap<>();
        storedOrders.put("ORD-1001", new CustomerOrder(
                "ORD-1001",
                "Wireless Earbuds",
                1,
                new BigDecimal("129.99"),
                OrderStatus.PREPARING_RETURN,
                LocalDate.now().minusDays(10),
                "123 Demo Street"
        ));
        org.mockito.Mockito.when(customerOrderRepository.save(org.mockito.ArgumentMatchers.any(CustomerOrder.class)))
                .thenAnswer(invocation -> {
                    CustomerOrder order = invocation.getArgument(0);
                    storedOrders.put(order.getOrderId(), order);
                    return order;
                });

        DataSeeder dataSeeder = new DataSeeder(
                customerOrderRepository,
                vectorStore,
                jmsTemplate,
                "SHOPASSIST_WORKFLOW_TEQ"
        );

        dataSeeder.run(new DefaultApplicationArguments(new String[0]));

        verify(jmsTemplate, times(2)).receive("SHOPASSIST_WORKFLOW_TEQ");
        verify(customerOrderRepository, times(4)).save(org.mockito.ArgumentMatchers.any(CustomerOrder.class));
        assertThat(storedOrders.get("ORD-1001").getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(storedOrders).containsKeys("ORD-1001", "ORD-1002", "ORD-1003", "ORD-1004");

        ArgumentCaptor<List<Document>> documentsCaptor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(documentsCaptor.capture());
        assertThat(documentsCaptor.getValue())
                .extracting(document -> document.getMetadata().get("code"))
                .containsExactlyInAnyOrderElementsOf(Set.of(
                        "POL-RETURN-30",
                        "POL-DAMAGE-01",
                        "POL-SHIP-DELAY",
                        "POL-REFUND-ETA"
                ));
    }
}
