package com.example.shopassist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = {ShopAssistApplication.class, TestSupportConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.ai.openai.api-key=test-key",
                "spring.main.allow-bean-definition-overriding=true",
                "spring.autoconfigure.exclude=" +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration," +
                        "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration," +
                        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration," +
                        "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration," +
                        "org.springframework.boot.jms.autoconfigure.JmsAutoConfiguration," +
                        "org.springframework.boot.jms.autoconfigure.JndiConnectionFactoryAutoConfiguration," +
                        "com.oracle.spring.aqjms.AqJmsAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiImageAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioTranscriptionAutoConfiguration," +
                        "org.springframework.ai.model.openai.autoconfigure.OpenAiModerationAutoConfiguration," +
                        "org.springframework.ai.vectorstore.oracle.autoconfigure.OracleVectorStoreAutoConfiguration," +
                        "org.springframework.ai.model.chat.memory.repository.jdbc.autoconfigure.JdbcChatMemoryRepositoryAutoConfiguration"
        }
)
class ShopAssistApplicationWebSmokeTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    void actuatorHealthIsAvailable() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void actuatorInfoExposesDemoMetadata() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopassist.demo").value(true))
                .andExpect(jsonPath("$.shopassist.mode").value("stateful-rag"))
                .andExpect(jsonPath("$.shopassist.chatProvider").value("openai"))
                .andExpect(jsonPath("$.shopassist.chatModel").value("gpt-4o-mini"))
                .andExpect(jsonPath("$.shopassist.embeddingModel").value("text-embedding-3-small"))
                .andExpect(jsonPath("$.shopassist.vectorStore").value("oracle"))
                .andExpect(jsonPath("$.shopassist.vectorIndexType").value("NONE"))
                .andExpect(jsonPath("$.shopassist.vectorDistanceType").value("COSINE"))
                .andExpect(jsonPath("$.shopassist.ragTopK").value(3))
                .andExpect(jsonPath("$.shopassist.memoryMaxMessages").value(100));
    }

    @Test
    void seededOrdersEndpointReturnsBootstrappedOrders() throws Exception {
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].orderId").value("ORD-1001"));
    }

    @Test
    void debugSearchReturnsSeededPolicyDocuments() throws Exception {
        mockMvc.perform(get("/api/v1/debug/policies/search").param("q", "refund"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].code").value("POL-RETURN-30"))
                .andExpect(jsonPath("$[0].type").value("policy"));
    }

    @Test
    void chatEndpointReturnsRefundPolicyAnswer() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "policy-refund")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How long do refunds take?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Refunds are typically processed within 5 to 7 business days after the returned item is received and inspected."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void chatEndpointReturnsDamagePolicyAnswer() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "policy-damage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"What does POL-DAMAGE-01 say?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("POL-DAMAGE-01 says damage should be reported within 7 calendar days of delivery, and verified shipping damage is eligible for a replacement or refund."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void chatEndpointReturnsDelayPolicyAnswer() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "policy-delay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"What can I do if my order is delayed?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("If the order is delayed past the latest estimated delivery date, the customer should contact support for a delivery-status review and possible carrier investigation."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void chatEndpointRemembersWithinSameConversation() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "memory-same")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"My name is Maya."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("stateful-rag"));

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "memory-same")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"What's my name?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Your name is Maya."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void chatEndpointIsolatesMemoryAcrossConversations() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "memory-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"My name is Maya."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("stateful-rag"));

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "memory-b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"What's my name?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("I do not know your name from the current conversation."))
                .andExpect(jsonPath("$.mode").value("stateful-rag"));
    }

    @Test
    void debugMemoryReturnsStoredConversationMessages() throws Exception {
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("X-Conversation-Id", "debug-memory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"My name is Maya."}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/debug/memory").param("conversationId", "debug-memory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("USER"))
                .andExpect(jsonPath("$[0].text").value("My name is Maya."))
                .andExpect(jsonPath("$[1].role").value("ASSISTANT"));
    }
}
