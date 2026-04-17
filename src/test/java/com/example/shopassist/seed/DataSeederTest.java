package com.example.shopassist.seed;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataSeederTest {

    @Test
    void runSeedsOrdersAndPolicies() throws Exception {
        CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
        VectorStore vectorStore = mock(VectorStore.class);
        when(customerOrderRepository.existsById(anyString())).thenReturn(false);

        DataSeeder dataSeeder = new DataSeeder(customerOrderRepository, vectorStore);

        dataSeeder.run(new DefaultApplicationArguments(new String[0]));

        verify(customerOrderRepository, times(4)).save(org.mockito.ArgumentMatchers.any(CustomerOrder.class));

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
}
