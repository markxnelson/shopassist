package com.example.shopassist.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupSummaryLogger implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(StartupSummaryLogger.class);

    private final String applicationName;
    private final RagProperties ragProperties;
    private final MemoryProperties memoryProperties;
    private final String chatModel;
    private final String embeddingModel;
    private final String composeLifecycleManagement;
    private final String vectorDistanceType;
    private final String vectorIndexType;

    public StartupSummaryLogger(
            @Value("${spring.application.name}") String applicationName,
            RagProperties ragProperties,
            MemoryProperties memoryProperties,
            @Value("${spring.ai.openai.chat.options.model}") String chatModel,
            @Value("${spring.ai.openai.embedding.options.model}") String embeddingModel,
            @Value("${spring.docker.compose.lifecycle-management}") String composeLifecycleManagement,
            @Value("${spring.ai.vectorstore.oracle.distance-type}") String vectorDistanceType,
            @Value("${spring.ai.vectorstore.oracle.index-type}") String vectorIndexType
    ) {
        this.applicationName = applicationName;
        this.ragProperties = ragProperties;
        this.memoryProperties = memoryProperties;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.composeLifecycleManagement = composeLifecycleManagement;
        this.vectorDistanceType = vectorDistanceType;
        this.vectorIndexType = vectorIndexType;
    }

    @Override
    public void run(ApplicationArguments args) {
        logger.info(
                "Startup config: appName={}, mode=stateful-rag, chatModel={}, embeddingModel={}, ragTopK={}, memoryMaxMessages={}, vectorStore=oracle, vectorIndexType={}, vectorDistanceType={}, composeLifecycleManagement={}",
                applicationName,
                chatModel,
                embeddingModel,
                ragProperties.topK(),
                memoryProperties.maxMessages(),
                vectorIndexType,
                vectorDistanceType,
                composeLifecycleManagement
        );
    }
}
