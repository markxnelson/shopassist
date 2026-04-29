package com.example.shopassist.controller;

import com.example.shopassist.service.AssistantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AgentControllerTest {

    private MockMvc mockMvc;
    private AssistantService assistantService;

    @BeforeEach
    void setUp() {
        assistantService = mock(AssistantService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AgentController(assistantService))
                .setControllerAdvice(new ApiExceptionHandler())
                .setValidator(validator())
                .build();
    }

    @Test
    void chatReturnsAnswerPayload() throws Exception {
        when(assistantService.answer("demo-1", "How long do refunds take?"))
                .thenReturn("Refunds are typically processed within 5 to 7 business days.");

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.answer").value("Refunds are typically processed within 5 to 7 business days."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void chatTrimsMessageAndConversationIdBeforeCallingAssistantService() throws Exception {
        when(assistantService.answer("demo-1", "How long do refunds take?"))
                .thenReturn("Refunds are typically processed within 5 to 7 business days.");

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "  demo-1  ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"  How long do refunds take?  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Refunds are typically processed within 5 to 7 business days."));

        verify(assistantService).answer("demo-1", "How long do refunds take?");
    }

    @Test
    void chatRejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatRejectsMissingMessage() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatRejectsNullMessage() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatRejectsMissingConversationId() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatRejectsBlankConversationId() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    void chatReturnsBadGatewayForNonTransientAiFailures() throws Exception {
        when(assistantService.answer("demo-1", "How long do refunds take?"))
                .thenThrow(new NonTransientAiException("bad key"));

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("AI provider request failed"));
    }

    @Test
    void chatReturnsServiceUnavailableForTransientAiFailures() throws Exception {
        when(assistantService.answer("demo-1", "How long do refunds take?"))
                .thenThrow(new TransientAiException("rate limited"));

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "demo-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("AI provider temporarily unavailable"));
    }

    private LocalValidatorFactoryBean validator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }
}
