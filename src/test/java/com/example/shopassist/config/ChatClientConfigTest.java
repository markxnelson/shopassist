package com.example.shopassist.config;

import com.example.shopassist.tools.AgentTools;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatClientConfigTest {

    @Test
    void chatClientUsesConfiguredSystemPromptAndRagTopK() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatMemory chatMemory = mock(ChatMemory.class);
        VectorStore vectorStore = mock(VectorStore.class);
        AgentTools agentTools = mock(AgentTools.class);

        when(builder.defaultSystem("Stay grounded in retrieved policy context.")).thenReturn(builder);
        doReturn(builder).when(builder).defaultAdvisors(org.mockito.ArgumentMatchers.any(Advisor[].class));
        when(builder.defaultTools(agentTools)).thenReturn(builder);
        when(builder.build()).thenReturn(chatClient);

        ChatClientConfig config = new ChatClientConfig();

        ChatClient result = config.chatClient(
                builder,
                chatMemory,
                vectorStore,
                new AssistantProperties("Stay grounded in retrieved policy context."),
                new RagProperties(3),
                agentTools
        );

        assertThat(result).isSameAs(chatClient);
        verify(builder).defaultSystem("Stay grounded in retrieved policy context.");
        verify(builder).defaultTools(agentTools);

        ArgumentCaptor<Advisor[]> advisorsCaptor = ArgumentCaptor.forClass(Advisor[].class);
        verify(builder).defaultAdvisors(advisorsCaptor.capture());

        assertThat(advisorsCaptor.getValue()).hasSize(2);
        assertThat(advisorsCaptor.getValue()[0]).isInstanceOf(MessageChatMemoryAdvisor.class);
        assertThat(advisorsCaptor.getValue()[1]).isInstanceOf(QuestionAnswerAdvisor.class);

        MessageChatMemoryAdvisor memoryAdvisor = (MessageChatMemoryAdvisor) advisorsCaptor.getValue()[0];
        assertThat(ReflectionTestUtils.getField(memoryAdvisor, "chatMemory")).isSameAs(chatMemory);

        QuestionAnswerAdvisor advisor = (QuestionAnswerAdvisor) advisorsCaptor.getValue()[1];
        assertThat(ReflectionTestUtils.getField(advisor, "vectorStore")).isSameAs(vectorStore);

        SearchRequest searchRequest = (SearchRequest) ReflectionTestUtils.getField(advisor, "searchRequest");
        assertThat(searchRequest).isNotNull();
        assertThat(searchRequest.getTopK()).isEqualTo(3);
    }
}
