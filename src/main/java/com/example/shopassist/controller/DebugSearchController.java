package com.example.shopassist.controller;

import com.example.shopassist.dto.DebugSearchResult;
import com.example.shopassist.service.PolicySearchService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/debug/policies")
public class DebugSearchController {

    private static final int DEFAULT_TOP_K = 3;
    private static final int MAX_TOP_K = 10;

    private final PolicySearchService policySearchService;

    public DebugSearchController(PolicySearchService policySearchService) {
        this.policySearchService = policySearchService;
    }

    @GetMapping("/search")
    public List<DebugSearchResult> search(
            @RequestParam("q") @NotBlank String query,
            @RequestParam(name = "topK", required = false) Integer requestedTopK
    ) {
        return policySearchService.search(sanitizeQuery(query), sanitizeTopK(requestedTopK));
    }

    private int sanitizeTopK(Integer requestedTopK) {
        if (requestedTopK == null) {
            return DEFAULT_TOP_K;
        }
        if (requestedTopK < 1) {
            return 1;
        }
        return Math.min(requestedTopK, MAX_TOP_K);
    }

    private String sanitizeQuery(String query) {
        if (query == null) {
            throw new InvalidRequestException("Query must not be blank");
        }

        String sanitizedQuery = query.trim();
        if (sanitizedQuery.isEmpty()) {
            throw new InvalidRequestException("Query must not be blank");
        }

        return sanitizedQuery;
    }
}
