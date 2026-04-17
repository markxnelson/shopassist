package com.example.shopassist.service;

import com.example.shopassist.dto.DebugSearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PolicySearchService {

    private static final Logger logger = LoggerFactory.getLogger(PolicySearchService.class);
    private static final int EXCERPT_LENGTH = 160;

    private final VectorStore vectorStore;

    public PolicySearchService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public List<DebugSearchResult> search(String query, int topK) {
        logger.info("Running policy similarity search for query='{}' with topK={}", query, topK);

        List<DebugSearchResult> results = vectorStore.similaritySearch(
                        SearchRequest.builder()
                                .query(query)
                                .topK(topK)
                                .build()
                )
                .stream()
                .map(this::mapDocument)
                .toList();

        logger.info("Policy similarity search returned {} documents", results.size());
        return results;
    }

    private DebugSearchResult mapDocument(Document document) {
        return new DebugSearchResult(
                asString(document.getMetadata().get("code")),
                asString(document.getMetadata().get("type")),
                excerpt(document.getText())
        );
    }

    private String excerpt(String text) {
        if (text == null || text.length() <= EXCERPT_LENGTH) {
            return text;
        }

        return text.substring(0, EXCERPT_LENGTH - 3) + "...";
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
