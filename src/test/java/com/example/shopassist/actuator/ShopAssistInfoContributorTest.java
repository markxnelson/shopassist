package com.example.shopassist.actuator;

import com.example.shopassist.config.MemoryProperties;
import com.example.shopassist.config.RagProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.info.Info;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ShopAssistInfoContributorTest {

    @Test
    void contributeAddsDemoConfigurationDetails() {
        ShopAssistInfoContributor contributor = new ShopAssistInfoContributor(
                new RagProperties(3),
                new MemoryProperties(100),
                "gpt-4o-mini",
                "text-embedding-3-small",
                "NONE",
                "COSINE"
        );

        Info.Builder builder = new Info.Builder();
        contributor.contribute(builder);

        Info info = builder.build();
        assertThat(info.get("shopassist", Map.class)).containsEntry("demo", true)
                .containsEntry("mode", "stateful-rag")
                .containsEntry("chatProvider", "openai")
                .containsEntry("chatModel", "gpt-4o-mini")
                .containsEntry("embeddingModel", "text-embedding-3-small")
                .containsEntry("vectorStore", "oracle")
                .containsEntry("vectorIndexType", "NONE")
                .containsEntry("vectorDistanceType", "COSINE")
                .containsEntry("ragTopK", 3)
                .containsEntry("memoryMaxMessages", 100);
    }
}
