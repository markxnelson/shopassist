package com.example.shopassist.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiApiKeyValidatorTest {

    @Test
    void runRejectsBlankApiKey() {
        OpenAiApiKeyValidator validator = new OpenAiApiKeyValidator("   ");

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OPENAI_API_KEY must be set");
    }

    @Test
    void runAllowsConfiguredApiKey() {
        OpenAiApiKeyValidator validator = new OpenAiApiKeyValidator("test-key");

        assertThatCode(() -> validator.run(new DefaultApplicationArguments(new String[0])))
                .doesNotThrowAnyException();
    }
}
