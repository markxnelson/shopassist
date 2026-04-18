package com.example.shopassist.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssistantServiceTest {

    @Test
    void answerReturnsAssistantText() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);

        ChatClientResponse response = new ChatClientResponse(
                new ChatResponse(List.of(new Generation(new AssistantMessage(
                        "Refunds are typically processed within 5 to 7 business days."
                )))),
                Map.of(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS, List.of(new Document("Refund policy")))
        );

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("How long do refunds take?")).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.chatClientResponse()).thenReturn(response);

        AssistantService assistantService = new AssistantService(chatClient);

        assertThat(assistantService.answer("How long do refunds take?"))
                .isEqualTo("Refunds are typically processed within 5 to 7 business days.");
    }

    @Test
    void answerReturnsAssistantTextWhenNoDocumentsWereRetrieved() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);

        ChatClientResponse response = new ChatClientResponse(
                new ChatResponse(List.of(new Generation(new AssistantMessage(
                        "I do not have enough policy context to answer that."
                )))),
                Map.of()
        );

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("What is my loyalty tier?")).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.chatClientResponse()).thenReturn(response);

        AssistantService assistantService = new AssistantService(chatClient);

        assertThat(assistantService.answer("What is my loyalty tier?"))
                .isEqualTo("I do not have enough policy context to answer that.");
    }

    @Test
    void answerRejectsEmptyAssistantResponses() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);

        ChatClientResponse response = new ChatClientResponse(null, Map.of());

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("How long do refunds take?")).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.chatClientResponse()).thenReturn(response);

        AssistantService assistantService = new AssistantService(chatClient);

        assertThatThrownBy(() -> assistantService.answer("How long do refunds take?"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("AI provider returned an empty assistant response");
    }
}
