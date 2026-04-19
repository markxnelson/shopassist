package com.example.shopassist.service;

import com.example.shopassist.dto.DebugSearchResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PolicySearchServiceTest {

    @Test
    void searchMapsSimilarityResultsToDebugDto() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(Document.builder()
                        .text("POL-REFUND-ETA: Refunds are typically processed within 5 to 7 business days after inspection is complete and payment routing finishes.")
                        .metadata(Map.of("code", "POL-REFUND-ETA", "type", "policy"))
                        .build()));

        PolicySearchService policySearchService = new PolicySearchService(vectorStore);

        List<DebugSearchResult> results = policySearchService.search("refund", 3);

        ArgumentCaptor<SearchRequest> requestCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(requestCaptor.capture());

        assertThat(requestCaptor.getValue().getQuery()).isEqualTo("refund");
        assertThat(requestCaptor.getValue().getTopK()).isEqualTo(3);
        assertThat(results).singleElement().satisfies(result -> {
            assertThat(result.code()).isEqualTo("POL-REFUND-ETA");
            assertThat(result.type()).isEqualTo("policy");
            assertThat(result.excerpt()).startsWith("POL-REFUND-ETA:");
        });
    }

    @Test
    void searchTruncatesLongDocumentsAndToleratesMissingMetadata() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(Document.builder()
                        .text("X".repeat(200))
                        .metadata(Map.of())
                        .build()));

        PolicySearchService policySearchService = new PolicySearchService(vectorStore);

        List<DebugSearchResult> results = policySearchService.search("policy", 2);

        assertThat(results).singleElement().satisfies(result -> {
            assertThat(result.code()).isNull();
            assertThat(result.type()).isNull();
            assertThat(result.excerpt()).hasSize(160);
            assertThat(result.excerpt()).endsWith("...");
        });
    }

    @Test
    void searchReturnsEmptyListWhenVectorStoreReturnsNull() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(null);

        PolicySearchService policySearchService = new PolicySearchService(vectorStore);

        assertThat(policySearchService.search("policy", 2)).isEmpty();
    }

    @Test
    void searchUnwrapsQuotedMetadataValuesFromVectorStore() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(Document.builder()
                        .text("POL-REFUND-ETA: Refunds are typically processed within 5 to 7 business days.")
                        .metadata(Map.of("code", "\"POL-REFUND-ETA\"", "type", "\"policy\""))
                        .build()));

        PolicySearchService policySearchService = new PolicySearchService(vectorStore);

        List<DebugSearchResult> results = policySearchService.search("refund", 3);

        assertThat(results).singleElement().satisfies(result -> {
            assertThat(result.code()).isEqualTo("POL-REFUND-ETA");
            assertThat(result.type()).isEqualTo("policy");
        });
    }
}
