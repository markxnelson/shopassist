package com.example.shopassist.controller;

import com.example.shopassist.dto.DebugSearchResult;
import com.example.shopassist.service.PolicySearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebugSearchControllerTest {

    private MockMvc mockMvc;
    private PolicySearchService policySearchService;

    @BeforeEach
    void setUp() {
        policySearchService = mock(PolicySearchService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new DebugSearchController(policySearchService))
                .setControllerAdvice(new ApiExceptionHandler())
                .setValidator(validator())
                .build();
    }

    @Test
    void searchUsesDefaultTopKWhenMissing() throws Exception {
        when(policySearchService.search("refund", 3))
                .thenReturn(List.of(new DebugSearchResult("POL-REFUND-ETA", "policy", "Refunds are typically processed...")));

        mockMvc.perform(get("/api/v1/debug/policies/search")
                        .param("q", "refund"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].code").value("POL-REFUND-ETA"))
                .andExpect(jsonPath("$[0].type").value("policy"));

        verify(policySearchService).search("refund", 3);
    }

    @Test
    void searchCapsTopKAtTen() throws Exception {
        when(policySearchService.search(eq("damaged package"), eq(10)))
                .thenReturn(List.of(new DebugSearchResult("POL-DAMAGE-01", "policy", "Items that arrive damaged should be reported...")));

        mockMvc.perform(get("/api/v1/debug/policies/search")
                        .param("q", "damaged package")
                        .param("topK", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("POL-DAMAGE-01"));

        verify(policySearchService).search("damaged package", 10);
    }

    @Test
    void searchRaisesTopKToOneWhenZeroIsRequested() throws Exception {
        when(policySearchService.search(eq("refund"), eq(1)))
                .thenReturn(List.of(new DebugSearchResult("POL-REFUND-ETA", "policy", "Refunds are typically processed...")));

        mockMvc.perform(get("/api/v1/debug/policies/search")
                        .param("q", "refund")
                        .param("topK", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("POL-REFUND-ETA"));

        verify(policySearchService).search("refund", 1);
    }

    @Test
    void searchRejectsBlankQuery() throws Exception {
        mockMvc.perform(get("/api/v1/debug/policies/search")
                        .param("q", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void searchRejectsMissingQuery() throws Exception {
        mockMvc.perform(get("/api/v1/debug/policies/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void searchRejectsNonNumericTopK() throws Exception {
        mockMvc.perform(get("/api/v1/debug/policies/search")
                        .param("q", "refund")
                        .param("topK", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    private LocalValidatorFactoryBean validator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }
}
