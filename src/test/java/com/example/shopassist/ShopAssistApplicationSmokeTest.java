package com.example.shopassist;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = {ShopAssistApplication.class, ShopAssistApplicationSmokeTest.TestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.autoconfigure.exclude=" +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration," +
                        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration," +
                        "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiImageAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioTranscriptionAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiModerationAutoConfiguration," +
                        "org.springframework.ai.vectorstore.oracle.autoconfigure.OracleVectorStoreAutoConfiguration"
        }
)
class ShopAssistApplicationSmokeTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void contextLoads() {
        assertThat(applicationContext).isNotNull();
        assertThat(applicationContext.getBean("agentController")).isNotNull();
        assertThat(applicationContext.getBean("assistantService")).isNotNull();
        assertThat(applicationContext.getBean("shopAssistInfoContributor")).isNotNull();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestConfig {

        @Bean
        ChatClient.Builder chatClientBuilder() {
            ChatModel chatModel = new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    return new ChatResponse(List.of(new Generation(new AssistantMessage("Smoke test response"))));
                }
            };
            return ChatClient.builder(chatModel);
        }

        @Bean
        VectorStore vectorStore() {
            return new InMemoryVectorStore();
        }

        @Bean
        CustomerOrderRepository customerOrderRepository() {
            Map<String, CustomerOrder> orders = new LinkedHashMap<>();
            return (CustomerOrderRepository) Proxy.newProxyInstance(
                    CustomerOrderRepository.class.getClassLoader(),
                    new Class<?>[]{CustomerOrderRepository.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "save" -> {
                            CustomerOrder order = (CustomerOrder) args[0];
                            orders.put(order.getOrderId(), order);
                            yield order;
                        }
                        case "existsById" -> orders.containsKey(args[0]);
                        case "findById" -> Optional.ofNullable(orders.get(args[0]));
                        case "findAll" -> new ArrayList<>(orders.values()).stream()
                                .sorted(Comparator.comparing(CustomerOrder::getOrderId))
                                .toList();
                        case "count" -> (long) orders.size();
                        case "deleteAll" -> {
                            orders.clear();
                            yield null;
                        }
                        case "toString" -> "SmokeTestCustomerOrderRepository";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> defaultValue(method.getReturnType());
                    }
            );
        }

        private Object defaultValue(Class<?> returnType) throws BeansException {
            if (returnType.equals(boolean.class)) {
                return false;
            }
            if (returnType.equals(long.class)) {
                return 0L;
            }
            if (returnType.equals(int.class)) {
                return 0;
            }
            if (returnType.equals(void.class)) {
                return null;
            }
            if (List.class.isAssignableFrom(returnType)) {
                return List.of();
            }
            if (Optional.class.isAssignableFrom(returnType)) {
                return Optional.empty();
            }
            return null;
        }
    }

    static class InMemoryVectorStore implements VectorStore {

        private final List<Document> documents = new ArrayList<>();

        @Override
        public void add(List<Document> documents) {
            this.documents.addAll(documents);
        }

        @Override
        public void delete(List<String> idList) {
        }

        @Override
        public void delete(org.springframework.ai.vectorstore.filter.Filter.Expression filterExpression) {
        }

        @Override
        public List<Document> similaritySearch(SearchRequest request) {
            return documents.stream()
                    .limit(request.getTopK())
                    .toList();
        }
    }
}
