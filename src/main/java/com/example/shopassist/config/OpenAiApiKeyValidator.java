package com.example.shopassist.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OpenAiApiKeyValidator implements ApplicationRunner {

    private final String apiKey;

    public OpenAiApiKeyValidator(@Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY must be set before startup because this demo generates policy embeddings during boot."
            );
        }
    }
}
