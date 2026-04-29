package com.example.shopassist.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatMemoryDebugServiceTest {

    @Test
    void messagesMapsChatMemoryMessagesToDebugDto() {
        ChatMemory chatMemory = mock(ChatMemory.class);
        when(chatMemory.get("demo-1")).thenReturn(List.of(
                new UserMessage("My name is Maya."),
                new AssistantMessage("Nice to meet you, Maya.")
        ));

        ChatMemoryDebugService service = new ChatMemoryDebugService(chatMemory);

        assertThat(service.messages("demo-1")).containsExactly(
                new com.example.shopassist.dto.DebugMemoryMessage("USER", "My name is Maya."),
                new com.example.shopassist.dto.DebugMemoryMessage("ASSISTANT", "Nice to meet you, Maya.")
        );
    }

    @Test
    void messagesReturnsEmptyListForUnknownConversation() {
        ChatMemory chatMemory = mock(ChatMemory.class);
        when(chatMemory.get("unknown")).thenReturn(null);

        ChatMemoryDebugService service = new ChatMemoryDebugService(chatMemory);

        assertThat(service.messages("unknown")).isEmpty();
    }
}
