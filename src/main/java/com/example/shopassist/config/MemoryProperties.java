package com.example.shopassist.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.memory")
public record MemoryProperties(
        @Min(1) @Max(1000) int maxMessages
) {
}
