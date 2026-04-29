package com.example.shopassist.actuator;

import com.example.shopassist.config.MemoryProperties;
import com.example.shopassist.config.RagProperties;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ShopAssistInfoContributor implements InfoContributor {

    private final RagProperties ragProperties;
    private final MemoryProperties memoryProperties;
    private final String chatModel;
    private final String embeddingModel;
    private final String vectorIndexType;
    private final String vectorDistanceType;

    public ShopAssistInfoContributor(
            RagProperties ragProperties,
            MemoryProperties memoryProperties,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.openai.chat.options.model}") String chatModel,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.openai.embedding.options.model}") String embeddingModel,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.vectorstore.oracle.index-type}") String vectorIndexType,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.vectorstore.oracle.distance-type}") String vectorDistanceType
    ) {
        this.ragProperties = ragProperties;
        this.memoryProperties = memoryProperties;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.vectorIndexType = vectorIndexType;
        this.vectorDistanceType = vectorDistanceType;
    }

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("shopassist", Map.of(
                "demo", true,
                "mode", "stateful-rag",
                "chatProvider", "openai",
                "chatModel", chatModel,
                "embeddingModel", embeddingModel,
                "vectorStore", "oracle",
                "vectorIndexType", vectorIndexType,
                "vectorDistanceType", vectorDistanceType,
                "ragTopK", ragProperties.topK(),
                "memoryMaxMessages", memoryProperties.maxMessages()
        ));
    }
}
