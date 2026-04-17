package com.example.shopassist.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AssistantService {

    private static final Logger logger = LoggerFactory.getLogger(AssistantService.class);

    private final ChatClient chatClient;

    public AssistantService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String answer(String message) {
        ChatClientResponse response = chatClient.prompt()
                .user(message)
                .call()
                .chatClientResponse();

        logger.info("Assistant chat completed with {} retrieved policy documents", retrievedDocumentCount(response));
        return response.chatResponse().getResult().getOutput().getText();
    }

    private int retrievedDocumentCount(ChatClientResponse response) {
        Object retrievedDocuments = response.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
        if (retrievedDocuments instanceof List<?> documents) {
            return documents.size();
        }
        return 0;
    }
}
