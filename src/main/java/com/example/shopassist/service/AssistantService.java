package com.example.shopassist.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AssistantService {

    private static final Logger logger = LoggerFactory.getLogger(AssistantService.class);

    private final ChatClient chatClient;

    public AssistantService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String answer(String conversationId, String message) {
        ChatClientResponse response = chatClient.prompt()
                .user(message)
                .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                .toolContext(Map.of("conversationId", conversationId))
                .call()
                .chatClientResponse();

        logger.info(
                "Assistant chat completed for conversationId={} with {} retrieved policy documents",
                conversationId,
                retrievedDocumentCount(response)
        );
        return assistantText(response);
    }

    private int retrievedDocumentCount(ChatClientResponse response) {
        Map<String, Object> context = response == null ? null : response.context();
        if (context == null) {
            return 0;
        }

        Object retrievedDocuments = context.get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
        if (retrievedDocuments instanceof List<?> documents) {
            return documents.size();
        }
        return 0;
    }

    private String assistantText(ChatClientResponse response) {
        return Optional.ofNullable(response)
                .map(ChatClientResponse::chatResponse)
                .map(chatResponse -> chatResponse.getResult())
                .map(result -> result.getOutput())
                .map(output -> output.getText())
                .filter(text -> !text.isBlank())
                .orElseThrow(() -> new IllegalStateException("AI provider returned an empty assistant response"));
    }
}
