package com.example.shopassist.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThat;

class StartupSummaryLoggerTest {

    @Test
    void runLogsExpectedStartupConfigurationSummary() throws Exception {
        StartupSummaryLogger startupSummaryLogger = new StartupSummaryLogger(
                "shopassist",
                new RagProperties(3),
                new MemoryProperties(100),
                "gpt-4o-mini",
                "text-embedding-3-small",
                "start-only",
                "COSINE",
                "NONE"
        );

        Logger logger = (Logger) LoggerFactory.getLogger(StartupSummaryLogger.class);
        Level originalLevel = logger.getLevel();
        boolean originalAdditive = logger.isAdditive();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.INFO);
        logger.setAdditive(false);

        try {
            startupSummaryLogger.run(new DefaultApplicationArguments(new String[0]));
        }
        finally {
            logger.detachAppender(appender);
            logger.setLevel(originalLevel);
            logger.setAdditive(originalAdditive);
        }

        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getFormattedMessage()).contains("appName=shopassist");
            assertThat(event.getFormattedMessage()).contains("mode=stateful-rag");
            assertThat(event.getFormattedMessage()).contains("chatModel=gpt-4o-mini");
            assertThat(event.getFormattedMessage()).contains("embeddingModel=text-embedding-3-small");
            assertThat(event.getFormattedMessage()).contains("ragTopK=3");
            assertThat(event.getFormattedMessage()).contains("memoryMaxMessages=100");
            assertThat(event.getFormattedMessage()).contains("vectorStore=oracle");
            assertThat(event.getFormattedMessage()).contains("vectorIndexType=NONE");
            assertThat(event.getFormattedMessage()).contains("vectorDistanceType=COSINE");
            assertThat(event.getFormattedMessage()).contains("composeLifecycleManagement=start-only");
        });
    }
}
