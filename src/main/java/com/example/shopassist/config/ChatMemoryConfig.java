package com.example.shopassist.config;

import javax.sql.DataSource;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(MemoryProperties.class)
public class ChatMemoryConfig {

    @Bean
    // Allows tests to substitute an in-memory ChatMemory without requiring a datasource.
    @ConditionalOnMissingBean(ChatMemory.class)
    public ChatMemory chatMemory(DataSource dataSource, MemoryProperties memoryProperties) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(JdbcChatMemoryRepository.builder()
                        .dataSource(dataSource)
                        .build())
                .maxMessages(memoryProperties.maxMessages())
                .build();
    }
}
