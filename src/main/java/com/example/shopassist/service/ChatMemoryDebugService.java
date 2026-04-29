package com.example.shopassist.service;

import com.example.shopassist.dto.DebugMemoryMessage;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ChatMemoryDebugService {

    private final ChatMemory chatMemory;

    public ChatMemoryDebugService(ChatMemory chatMemory) {
        this.chatMemory = chatMemory;
    }

    public List<DebugMemoryMessage> messages(String conversationId) {
        return Optional.ofNullable(chatMemory.get(conversationId))
                .orElseGet(List::of)
                .stream()
                .map(this::mapMessage)
                .toList();
    }

    private DebugMemoryMessage mapMessage(Message message) {
        return new DebugMemoryMessage(
                message.getMessageType().name(),
                message.getText()
        );
    }
}
