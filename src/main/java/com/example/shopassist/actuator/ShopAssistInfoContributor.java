package com.example.shopassist.actuator;

import com.example.shopassist.config.RagProperties;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ShopAssistInfoContributor implements InfoContributor {

    private final RagProperties ragProperties;
    private final String chatModel;
    private final String embeddingModel;

    public ShopAssistInfoContributor(
            RagProperties ragProperties,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.openai.chat.options.model}") String chatModel,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.openai.embedding.options.model}") String embeddingModel
    ) {
        this.ragProperties = ragProperties;
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
    }

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("shopassist", Map.of(
                "demo", true,
                "mode", "stateless-rag",
                "chatProvider", "openai",
                "chatModel", chatModel,
                "embeddingModel", embeddingModel,
                "vectorStore", "oracle",
                "ragTopK", ragProperties.topK()
        ));
    }
}
