package com.example.shopassist.controller;

import com.example.shopassist.dto.ChatRequest;
import com.example.shopassist.dto.ChatResponse;
import com.example.shopassist.service.AssistantService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agent")
public class AgentController {

    private final AssistantService assistantService;

    public AgentController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return new ChatResponse(assistantService.answer(sanitizeMessage(request.message())), "stateless-rag");
    }

    private String sanitizeMessage(String message) {
        if (message == null) {
            throw new InvalidRequestException("Message must not be blank");
        }

        String sanitizedMessage = message.trim();
        if (sanitizedMessage.isEmpty()) {
            throw new InvalidRequestException("Message must not be blank");
        }

        return sanitizedMessage;
    }
}
