package com.example.shopassist.controller;

import com.example.shopassist.dto.DebugMemoryMessage;
import com.example.shopassist.service.ChatMemoryDebugService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/debug/memory")
public class DebugMemoryController {

    private static final Logger logger = LoggerFactory.getLogger(DebugMemoryController.class);

    private final ChatMemoryDebugService chatMemoryDebugService;

    public DebugMemoryController(ChatMemoryDebugService chatMemoryDebugService) {
        this.chatMemoryDebugService = chatMemoryDebugService;
    }

    @GetMapping
    public List<DebugMemoryMessage> memory(@RequestParam("conversationId") String conversationId) {
        String sanitizedConversationId = sanitizeConversationId(conversationId);
        logger.info("Reading chat memory for conversationId={}", sanitizedConversationId);
        return chatMemoryDebugService.messages(sanitizedConversationId);
    }

    private String sanitizeConversationId(String conversationId) {
        if (conversationId == null) {
            throw new InvalidRequestException("Conversation ID must not be blank");
        }

        String sanitizedConversationId = conversationId.trim();
        if (sanitizedConversationId.isEmpty()) {
            throw new InvalidRequestException("Conversation ID must not be blank");
        }

        return sanitizedConversationId;
    }
}
