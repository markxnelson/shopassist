Yes — here is a longer, more narrative draft that stays much closer to the style you were aiming for. I kept the structure looser, leaned harder into prose, and added visual moments where I think the post can breathe a bit and feel more like a proper companion piece rather than a transcript.

You can save this as a markdown draft and then trim or adjust the visuals later.

````md
# RAG is not memory

The chatbot from the last post could already answer questions reasonably well. That part turned out to be easier than I expected once Oracle Vector Store was retrieving the right policy documents before generation. Questions like “How long do refunds take?” stopped producing generic LLM answers and started coming back grounded in the actual policy data stored in Oracle, which immediately made the application feel more trustworthy.

But the illusion broke pretty quickly after that.

You could tell it your name and then immediately ask what your name was, and the assistant had absolutely no idea. Not because the model was bad, and not because retrieval failed, but because the application itself was still stateless. Every request started from zero. The app could retrieve knowledge from Oracle, but it had nowhere to persist conversational context between requests.

_[Visual idea: a simple before/after graphic. On the left, “My name is Maya” followed by a blank assistant response. On the right, the same first message followed by “What’s my name?” and the correct answer. Keep it very minimal — one idea, no clutter.]_

That distinction between retrieval and memory turns out to matter quite a lot. People tend to blur those two ideas together when talking about “AI memory,” but they really are different problems. RAG gives the model access to information it would not otherwise have. Conversational memory gives the system continuity across interactions. One helps the model answer correctly. The other makes the application feel like an actual conversation.

That was the focus of Episode 2.

The interesting part is how little of the architecture actually changed. The app already had Spring Boot, Spring AI, Oracle Database, Oracle Vector Store, and OpenAI chat plus embeddings. Nothing about the retrieval pipeline changed. Oracle Vector Store was still doing similarity search exactly the way it was in the previous version. The only real addition was persistent chat memory layered on top of the existing advisor chain.

And that is what I like about this change. It is not a dramatic rewrite. It is a small shift in the shape of the application, but it changes the behavior in a way that is immediately obvious when you use it.

The first code change was the JDBC-backed chat memory dependency:

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-model-chat-memory-repository-jdbc</artifactId>
</dependency>
````

And then the configuration to initialize the schema automatically:

```yaml
spring:
  ai:
    chat:
      memory:
        repository:
          jdbc:
            initialize-schema: always
```

That creates the `SPRING_AI_CHAT_MEMORY` table inside Oracle.

*[Visual idea: a clean box diagram of Oracle showing three lanes: relational data, vector data, and chat memory. The point is to show that Oracle is now the home for all three kinds of state in the app.]*

At that point the application starts becoming more interesting architecturally, because Oracle is no longer just storing relational business data and vectorized policy knowledge. It is now also storing conversational state. The app suddenly has three different kinds of data living in the same backend: relational records, vector embeddings, and conversation history. That continuity across the stack starts becoming useful surprisingly quickly.

The memory implementation itself ended up being fairly small. The application defines a `ChatMemory` bean backed by `JdbcChatMemoryRepository`:

```java
@Bean
ChatMemory chatMemory(DataSource dataSource) {
    return MessageWindowChatMemory.builder()
        .chatMemoryRepository(
            JdbcChatMemoryRepository.builder()
                .dataSource(dataSource)
                .build()
        )
        .maxMessages(100)
        .build();
}
```

The more interesting part is where it gets attached to the existing advisor chain.

The app already had a `QuestionAnswerAdvisor` configured against Oracle Vector Store for RAG retrieval. Episode 2 simply layers `MessageChatMemoryAdvisor` on top:

```java
.defaultAdvisors(
    MessageChatMemoryAdvisor.builder(chatMemory).build(),
    QuestionAnswerAdvisor.builder(vectorStore)
        .searchRequest(SearchRequest.builder().topK(ragProperties.topK()).build())
        .build()
)
```

That layering model is one of the things I like most about Spring AI so far. Retrieval does not disappear once memory is introduced. Memory just becomes another part of the request context. Every request can now retrieve policy knowledge from Oracle Vector Store and replay previous conversational context from Oracle-backed chat memory before generation happens.

The other important piece here is conversation scoping. Without that, all users would effectively share memory, which would obviously be disastrous. The app now requires an `X-Conversation-Id` header for chat requests:

```java
@PostMapping("/api/v1/agent/chat")
public ChatResponse chat(
    @RequestHeader("X-Conversation-Id") String conversationId,
    @Valid @RequestBody ChatRequest request) {

    String answer = assistantService.chat(conversationId, request.message());

    return new ChatResponse(answer, "stateful-rag");
}
```

That one header completely changes the behavior of the system.

This now works:

```bash
curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"My name is Maya"}' | jq
```

followed by:

```bash
curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What'\''s my name?"}' | jq
```

while this still correctly fails:

```bash
curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-2" \
  -d '{"message":"What'\''s my name?"}' | jq
```

because the memory is scoped to the original conversation.

That turns out to be the point where the assistant stops feeling like “search with personality” and starts feeling conversational. The behavior changes immediately once continuity exists across requests.

*[Visual idea: a very simple terminal screenshot or mockup of the two curl requests, with the second request highlighted in red or gray depending on whether it succeeds. The goal is to show scoped memory, not to show the entire terminal window.]*

One thing I still like showing in demos is the actual table:

```sql
SELECT *
FROM SPRING_AI_CHAT_MEMORY;
```

because it removes the illusion that anything magical happened here. These are just rows: messages, conversation IDs, timestamps. The model did not suddenly become smarter between Episode 1 and Episode 2. The system simply stopped throwing away state.

And that is really the point of the whole post. The first version of the app already proved that retrieval works. The second version proves that the app can remember. Neither of those things is particularly complicated on its own, but together they change the feel of the application in a big way. Once the assistant can retrieve knowledge and maintain conversational continuity, people stop treating it like a search box and start treating it like a conversation.

That sounds subtle, but it matters. A search box can answer a question and be done. A conversation can carry context forward. It can refer back to what was said earlier. It can build a thread. It can feel like it has continuity. That is the part that makes the next steps interesting, because once the application can both know things and remember things, the next question becomes what it should be able to do.

That is where the series is going next.

Right now the assistant can retrieve knowledge and remember conversations. But it still cannot actually do anything with the rest of the backend. It cannot look up an order, initiate a return, or trigger any real business action.

That is the next step.

Repo: [https://github.com/markxnelson/shopassist/tree/EP2](https://github.com/markxnelson/shopassist/tree/EP2)


