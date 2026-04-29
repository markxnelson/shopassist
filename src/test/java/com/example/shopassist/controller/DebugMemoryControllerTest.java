package com.example.shopassist.controller;

import com.example.shopassist.dto.DebugMemoryMessage;
import com.example.shopassist.service.ChatMemoryDebugService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebugMemoryControllerTest {

    private ChatMemoryDebugService chatMemoryDebugService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        chatMemoryDebugService = mock(ChatMemoryDebugService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new DebugMemoryController(chatMemoryDebugService))
                .setControllerAdvice(new ApiExceptionHandler())
                .setValidator(validator())
                .build();
    }

    @Test
    void memoryReturnsMessagesForConversation() throws Exception {
        when(chatMemoryDebugService.messages("demo-1")).thenReturn(List.of(
                new DebugMemoryMessage("USER", "My name is Maya."),
                new DebugMemoryMessage("ASSISTANT", "Nice to meet you, Maya.")
        ));

        mockMvc.perform(get("/api/v1/debug/memory").param("conversationId", " demo-1 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("USER"))
                .andExpect(jsonPath("$[0].text").value("My name is Maya."))
                .andExpect(jsonPath("$[1].role").value("ASSISTANT"))
                .andExpect(jsonPath("$[1].text").value("Nice to meet you, Maya."));

        verify(chatMemoryDebugService).messages("demo-1");
    }

    @Test
    void memoryReturnsEmptyListForUnknownConversation() throws Exception {
        when(chatMemoryDebugService.messages("unknown")).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/debug/memory").param("conversationId", "unknown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void memoryRejectsBlankConversationId() throws Exception {
        mockMvc.perform(get("/api/v1/debug/memory").param("conversationId", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    private LocalValidatorFactoryBean validator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }
}
