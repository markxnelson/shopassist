package com.example.shopassist.seed;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class DataSeederTest {

    @Test
    void runSeedsOrdersAndPolicies() throws Exception {
        CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
        VectorStore vectorStore = mock(VectorStore.class);

        DataSeeder dataSeeder = new DataSeeder(customerOrderRepository, vectorStore);

        dataSeeder.run(new DefaultApplicationArguments(new String[0]));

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

        DataSeeder dataSeeder = new DataSeeder(customerOrderRepository, vectorStore);

        dataSeeder.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<CustomerOrder> orderCaptor = ArgumentCaptor.forClass(CustomerOrder.class);
        verify(customerOrderRepository, times(4)).save(orderCaptor.capture());
        assertThat(orderCaptor.getAllValues())
                .extracting(CustomerOrder::getOrderId)
                .containsExactly("ORD-1001", "ORD-1002", "ORD-1003", "ORD-1004");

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
