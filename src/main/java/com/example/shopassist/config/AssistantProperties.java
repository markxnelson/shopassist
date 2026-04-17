package com.example.shopassist.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.assistant")
public record AssistantProperties(
        @NotBlank String systemPrompt
) {
}
