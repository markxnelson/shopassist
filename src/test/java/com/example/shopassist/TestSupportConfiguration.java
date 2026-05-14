package com.example.shopassist;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.SupportTicket;
import com.example.shopassist.repository.CustomerOrderRepository;
import com.example.shopassist.repository.SupportTicketRepository;
import com.example.shopassist.workflow.InMemoryWorkflowEventPublisher;
import com.example.shopassist.workflow.WorkflowEventPublisher;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.util.StringUtils;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@TestConfiguration(proxyBeanMethods = false)
class TestSupportConfiguration {

    @Bean
    ChatClient.Builder chatClientBuilder() {
        ChatModel chatModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation(new AssistantMessage(answerFor(prompt)))));
            }
        };
        return ChatClient.builder(chatModel);
    }

    @Bean
    VectorStore vectorStore() {
        return new InMemoryVectorStore();
    }

    @Bean
    ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(100)
                .build();
    }

    @Bean
    @Primary
    WorkflowEventPublisher workflowEventPublisher() {
        return new InMemoryWorkflowEventPublisher();
    }

    @Bean
    JmsTemplate jmsTemplate() {
        return org.mockito.Mockito.mock(JmsTemplate.class);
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

    @Bean
    SupportTicketRepository supportTicketRepository() {
        AtomicLong nextTicketId = new AtomicLong(1);
        Map<Long, SupportTicket> tickets = new LinkedHashMap<>();
        return (SupportTicketRepository) Proxy.newProxyInstance(
                SupportTicketRepository.class.getClassLoader(),
                new Class<?>[]{SupportTicketRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save" -> {
                        SupportTicket ticket = (SupportTicket) args[0];
                        Long ticketId = ticket.getTicketId() == null ? nextTicketId.getAndIncrement() : ticket.getTicketId();
                        tickets.put(ticketId, ticket);
                        yield ticket;
                    }
                    case "findAll" -> new ArrayList<>(tickets.values());
                    case "count" -> (long) tickets.size();
                    case "deleteAll" -> {
                        tickets.clear();
                        yield null;
                    }
                    case "toString" -> "SmokeTestSupportTicketRepository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private Object defaultValue(Class<?> returnType) {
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

    private String answerFor(Prompt prompt) {
        String userMessage = prompt.getUserMessage() == null ? "" : prompt.getUserMessage().getText();
        if (!StringUtils.hasText(userMessage)) {
            return "I do not have enough policy context to answer that.";
        }

        String normalizedMessage = originalQuestion(userMessage).toLowerCase();
        if (normalizedMessage.contains("what's my name") || normalizedMessage.contains("what is my name")) {
            if (prompt.getContents().toLowerCase().contains("my name is maya")) {
                return "Your name is Maya.";
            }
            return "I do not know your name from the current conversation.";
        }
        if (normalizedMessage.contains("refund")) {
            return "Refunds are typically processed within 5 to 7 business days after the returned item is received and inspected.";
        }
        if (normalizedMessage.contains("delayed")) {
            return "If the order is delayed past the latest estimated delivery date, the customer should contact support for a delivery-status review and possible carrier investigation.";
        }
        if (normalizedMessage.contains("pol-damage-01")) {
            return "POL-DAMAGE-01 says damage should be reported within 7 calendar days of delivery, and verified shipping damage is eligible for a replacement or refund.";
        }

        return "I do not have enough policy context to answer that.";
    }

    private String originalQuestion(String userMessage) {
        String question = userMessage;
        int contextIndex = question.indexOf("\n\nContext information is below");
        if (contextIndex >= 0) {
            question = question.substring(0, contextIndex);
        }
        return question.trim();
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
