# REQUIREMENTS.md

## Project goal

Build a backend-only Spring Boot application named `shopassist` for the second installment of a short video series.

This second installment extends the Episode 1 RAG chatbot into a **persistent, multi-turn RAG chatbot**:

- it should answer policy/support questions using **Oracle Vector Store support in Spring AI**
- it should use **similarity search** behind the chatbot
- it should use **OpenAI GPT chat + OpenAI embeddings**
- it should use **Spring AI JDBC chat memory** persisted in Oracle
- it should scope memory by a caller-supplied conversation ID
- it should preserve the existing RAG behavior from Episode 1
- it should **not** implement tool calling yet
- it should **not** implement hybrid search yet

The result should be a simple, clean demo app that shows memory as persisted data alongside RAG context.

---

## High-level behavior

The app is a demo customer-support assistant for a fictional electronics store called **ShopAssist**.

It should:

1. store normal business data (orders) in Oracle as relational tables
2. store policy knowledge in Oracle via Spring AI Oracle Vector Store
3. persist chat history in Oracle via Spring AI JDBC chat memory
4. scope chat history by `X-Conversation-Id`
5. replay recent messages for the same conversation ID during each chat request
6. run a similarity search against the Oracle vector store for each chat request
7. use both conversation memory and retrieved policy context to ground the model response

Expected Episode 2 flow:

```text
User -> ChatClient
        -> ChatMemory (Oracle JDBC table)
        -> VectorStore (RAG)
        -> Model
        -> Response
```

Important: memory must be isolated by conversation ID. A fact shared in one conversation must not appear in a different conversation.

---

## Non-goals

Do **not** add any of the following:

- tool calling
- return workflow mutations
- support ticket mutations
- authentication
- frontend UI
- streaming responses
- hybrid vector search / `DBMS_HYBRID_VECTOR.SEARCH`
- custom Oracle native vector SQL unless strictly necessary
- summarization of chat history
- token-window management beyond a simple `maxMessages` limit
- multi-user auth or user accounts
- frontend session handling
- distributed caching
- Gradle or Groovy

Use **Maven only**.

---

## Tech stack requirements

Use:

- Java 25
- Maven
- Spring Boot 4.0.x
- Spring AI 2.0.0-M4 BOM
- Oracle Database Free / Oracle AI Database Free reachable over JDBC
- Oracle Vector Store starter from Spring AI
- Spring AI vector-store advisor support
- Spring AI JDBC chat memory repository support
- OpenAI for chat and embeddings
- Spring Data JPA for the relational order table
- Actuator for health check

Use plain Java only:

- no Lombok
- constructor injection only
- no field injection

---

## Maven requirements

Create a Maven project with:

- `spring-boot-starter-parent`
- Java release 25
- Spring AI BOM imported via `<dependencyManagement>`
- Spring Boot Maven plugin
- `spring-boot-docker-compose` for local development, declared as an optional Maven dependency
- Maven wrapper files (`mvnw`, `mvnw.cmd`)

### Required dependencies

Include these dependencies:

- `org.springframework.boot:spring-boot-starter-web`
- `org.springframework.boot:spring-boot-starter-data-jpa`
- `org.springframework.boot:spring-boot-starter-actuator`
- `org.springframework.boot:spring-boot-starter-validation`
- `org.springframework.boot:spring-boot-starter-test` (test scope)
- `org.springframework.boot:spring-boot-docker-compose` with `<optional>true</optional>`
- `com.oracle.database.jdbc:ojdbc11` (runtime scope)

Spring AI dependencies:

- `org.springframework.ai:spring-ai-starter-vector-store-oracle`
- `org.springframework.ai:spring-ai-advisors-vector-store`
- `org.springframework.ai:spring-ai-starter-model-openai`
- `org.springframework.ai:spring-ai-starter-model-chat-memory-repository-jdbc`

### Version guidance

Use:

- Spring Boot parent: `4.0.5`
- Spring AI BOM: `2.0.0-M4`

Do not hardcode dependency versions for Spring AI modules outside the BOM.

### Compatibility note

This requirements set intentionally uses the newest Spring AI line currently available:

- Spring AI `2.0.0-M4`
- Spring Boot `4.0.x`
- Java `25`

Spring AI `2.x` is the Spring Boot `4.x` line, so do not mix this spec with the older Spring AI `1.1.x` / Spring Boot `3.5.x` combination.

---

## Local Oracle via Docker Compose

Run the local Oracle database through Spring Boot's Docker Compose support.

Requirements:

- add a root `compose.yaml`
- use `gvenzl/oracle-free:23.26.1-slim`
- let Spring Boot discover the compose file automatically
- do not use a directory named `docker`
- keep Oracle init scripts under `compose/oracle/init`
- mount `compose/oracle/init` to `/container-entrypoint-initdb.d`
- prefer an ephemeral host port mapping for `1521` and let Spring Boot discover it through the service connection
- use a named volume so Oracle data survives container recreation
- include a health check using `healthcheck.sh` so Spring Boot can wait for Oracle readiness
- allow enough startup/readiness time for first-run database initialization

Oracle container defaults:

- service name: `oracle`
- image tag: `gvenzl/oracle-free:23.26.1-slim`
- admin password env var: `ORACLE_PASSWORD`
- app user: `shopassist`
- app password: `ShopAssist123`
- service name inside Oracle: `FREEPDB1`

Init SQL requirements:

- create `compose/oracle/init/01-bootstrap.sql`
- use `APP_USER=shopassist` and `APP_USER_PASSWORD=ShopAssist123` in Docker Compose for application-user bootstrap
- do **not** recreate the `shopassist` user in init SQL
- keep init SQL minimal and use it only for supplemental database bootstrap that is still needed after the image creates the app user
- do not seed orders, vector documents, or chat memory through SQL
- keep application data seeding in Spring Boot startup code
- let Spring AI create its own chat-memory table

---

## Configuration layout

Use an OpenAI-only setup.

Do **not** require separate `local` and `openai` Spring profiles for this demo.
This is an intentional demo-application simplification for the video series, not a recommendation for a broader multi-environment production layout.

Create this config file:

- `src/main/resources/application.yml`

Configure Spring AI explicitly for OpenAI in the default application configuration:

- `spring.ai.model.chat=openai`
- `spring.ai.model.embedding=openai`

---

## Configuration requirements

### `application.yml`

Put the full default application configuration here:

- app name
- actuator exposure for `health` and `info`
- JPA `ddl-auto=update`
- assistant prompt config
- RAG topK config
- memory max message config
- logging config if helpful
- Spring Boot Docker Compose settings for local Oracle startup
- `spring.docker.compose.lifecycle-management=start-only`
- `spring.docker.compose.readiness.timeout=5m`
- datasource username from env var with default `shopassist`
- datasource password from env var with default `ShopAssist123`
- `spring.ai.model.chat=openai`
- `spring.ai.model.embedding=openai`
- `spring.ai.openai.api-key=${OPENAI_API_KEY}`
- `spring.ai.openai.chat.options.model=${OPENAI_CHAT_MODEL:gpt-4o-mini}`
- `spring.ai.openai.chat.options.temperature=0.2`
- `spring.ai.openai.embedding.options.model=${OPENAI_EMBEDDING_MODEL:text-embedding-3-small}`
- `spring.ai.vectorstore.oracle.dimensions=1536`
- `spring.ai.chat.memory.repository.jdbc.initialize-schema=always`
- `app.assistant.system-prompt=<configured prompt text>`
- `app.rag.top-k=3`
- `app.memory.max-messages=100`

Because this is a demo application, it is acceptable for the single default `application.yml` to include local-development Docker Compose settings and local deterministic vector-store settings together.
Call that out clearly in the implementation and README so the combined config is understood as a demo-oriented convenience.

Use Spring Boot Docker Compose support for container lifecycle management in local development.
Use Spring Boot Docker Compose JDBC service-connection matching for the Oracle datasource.
Do **not** hardcode the local JDBC URL when Docker Compose support is active.
Let Spring Boot discover the mapped host port and datasource URL from the `gvenzl/oracle-free` service connection.
The datasource credentials must match the application user created through `APP_USER` and `APP_USER_PASSWORD`.

Configure Oracle vector store for local deterministic demos:

- `spring.ai.vectorstore.oracle.initialize-schema=true`
- `spring.ai.vectorstore.oracle.remove-existing-vector-store-table=true`
- `spring.ai.vectorstore.oracle.index-type=NONE`
- `spring.ai.vectorstore.oracle.distance-type=COSINE`

Do not add IVF or HNSW in this installment.

Suggested application namespace:

- `app.assistant.*`
- `app.rag.*`
- `app.memory.*`

---

## Package structure

Use package name:

`com.example.shopassist`

Create or maintain this structure:

```text
src/main/java/com/example/shopassist/
  ShopAssistApplication.java

  config/
    ChatClientConfig.java
    ChatMemoryConfig.java

  controller/
    AgentController.java
    OrderController.java
    DebugSearchController.java
    DebugMemoryController.java

  service/
    AssistantService.java
    PolicySearchService.java
    ChatMemoryDebugService.java

  dto/
    ChatRequest.java
    ChatResponse.java
    OrderResponse.java
    DebugSearchResult.java
    DebugMemoryMessage.java

  model/
    CustomerOrder.java
    OrderStatus.java

  repository/
    CustomerOrderRepository.java

  seed/
    DataSeeder.java
```

Use `record` types for DTOs where appropriate.

---

## Domain model requirements

### Relational entity: `CustomerOrder`

Create a JPA entity backed by a table named `CUSTOMER_ORDER`.

Fields:

- `orderId` (String, primary key)
- `productName` (String, required)
- `quantity` (Integer, required)
- `totalAmount` (BigDecimal, required)
- `status` (Enum, required)
- `purchaseDate` (LocalDate, required)
- `shippingAddress` (String, required)

### Enum: `OrderStatus`

At minimum include:

- `PROCESSING`
- `SHIPPED`
- `DELIVERED`

Optional future-proof statuses are okay, but keep the initial code simple.

---

## Seed data requirements

Seed both relational data and vector-store knowledge on startup.

### Seed 4 orders into Oracle relational storage

Use these example rows:

1. `ORD-1001`
   - productName: `Wireless Earbuds`
   - quantity: `1`
   - totalAmount: `129.99`
   - status: `DELIVERED`
   - purchaseDate: a recent date
   - shippingAddress: some realistic address

2. `ORD-1002`
   - productName: `Mechanical Keyboard`
   - quantity: `1`
   - totalAmount: `149.99`
   - status: `SHIPPED`

3. `ORD-1003`
   - productName: `USB-C Dock`
   - quantity: `1`
   - totalAmount: `89.99`
   - status: `DELIVERED`

4. `ORD-1004`
   - productName: `4K Monitor`
   - quantity: `1`
   - totalAmount: `399.99`
   - status: `PROCESSING`

### Seed 4 policy documents into the Oracle vector store

Seed them as Spring AI `Document` objects via the `VectorStore` bean, not via JPA.

Each document must contain:

- full policy text
- realistic support-policy wording, not just a single placeholder sentence
- metadata map with at least:
  - `type=policy`
  - `code=<policy code>`

Use these policy documents:

1. code: `POL-RETURN-30`
   content: `POL-RETURN-30: Standard returns are accepted within 30 calendar days of the recorded delivery date. Items must be returned in the original packaging with all major accessories, cables, and manuals whenever possible. Returns may be refused if the product shows clear signs of misuse, accidental damage, or missing core components. Once the return is received and inspected, the customer will be notified whether the return has been approved.`

2. code: `POL-DAMAGE-01`
   content: `POL-DAMAGE-01: Items that arrive damaged should be reported within 7 calendar days of delivery. Customers should include the order number, a short description of the damage, and photos of the product and packaging when available. Verified shipping damage is eligible for a replacement or refund at no additional cost to the customer. If stock is unavailable, support should offer a refund instead of delaying resolution.`

3. code: `POL-SHIP-DELAY`
   content: `POL-SHIP-DELAY: If an order is still in transit after the latest estimated delivery date, the customer may contact support for a delivery-status review. Support should first confirm the carrier tracking status and shipping address before opening a lost-package or carrier-delay case. Orders that are marked delivered by the carrier but not received by the customer should be escalated for manual review. Replacements or refunds should not be promised until the carrier review is complete.`

4. code: `POL-REFUND-ETA`
   content: `POL-REFUND-ETA: Refunds are typically processed within 5 to 7 business days after the returned item is received and passes inspection. The refund is issued back to the original payment method used for the order. Banking and card-provider posting times can add several additional business days before the customer sees the funds. If more than 10 business days have passed since refund approval, support should review the refund status and payment reference details.`

### Seeder behavior

Implement the seeder as a `CommandLineRunner` or `ApplicationRunner`.

Requirements:

- seed orders if they do not already exist
- seed policy documents into the vector store on startup
- log what was seeded
- keep startup deterministic for local development
- use `CommandLineRunner` or `ApplicationRunner`
- orders should be seeded idempotently
- vector policy documents should be reseeded on each startup in local mode because the vector-store table is recreated
- do not seed chat memory

Because local config drops the vector-store table on startup, it is okay for vector documents to be reseeded every run in local mode.

---

## Chat memory requirements

### Required memory architecture

Use Spring AI `ChatMemory` with the JDBC chat-memory repository.

Create a `ChatMemory` bean in `ChatMemoryConfig`.

It should:

- use `MessageWindowChatMemory`
- use `JdbcChatMemoryRepository`
- inject the application `DataSource`
- set `maxMessages` to `100`, preferably from `app.memory.max-messages`
- rely on Spring AI JDBC memory schema initialization

Expected configuration intent:

```java
@Configuration
public class ChatMemoryConfig {
    @Bean
    public ChatMemory chatMemory(DataSource dataSource) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(
                        JdbcChatMemoryRepository.builder()
                                .dataSource(dataSource)
                                .build()
                )
                .maxMessages(100)
                .build();
    }
}
```

The exact import/package names may follow the Spring AI version used by the project.

### Memory table

Spring AI should auto-create the chat-memory table when the application starts:

- expected table: `SPRING_AI_CHAT_MEMORY`
- expected behavior: stores messages by conversation ID
- expected persistence: conversation history survives application restart when the Oracle data volume is reused

Do not hand-write a custom memory table unless Spring AI requires a compatibility workaround.

---

## Testing requirements

The automated test suite must be deterministic and must not require external services.

Requirements:

- `./mvnw clean test` must pass without a real OpenAI API key
- tests must not make live OpenAI API calls
- tests must not require a running Oracle container
- tests must not require Docker Compose startup
- use mocks or stubs for AI interactions in tests
- use mocks or stubs for chat memory interactions in tests where needed
- prefer unit tests, slice tests, and a simple context-load smoke test
- if a Spring context-load test is used, stub or disable OpenAI-, datasource-, vector-store-, and memory-dependent beans/properties as needed so the test remains self-contained

Do not require Docker Compose or Oracle startup as part of the default Maven test phase.

---

## RAG requirements

### Required chat architecture

Use Spring AI `ChatClient` plus both:

- `MessageChatMemoryAdvisor`
- `QuestionAnswerAdvisor`

Do not build custom hybrid search logic.

Expected flow:

1. user sends a message to `/api/v1/agent/chat` with `X-Conversation-Id`
2. `MessageChatMemoryAdvisor` loads recent messages for that conversation ID
3. `QuestionAnswerAdvisor` performs a similarity search against the Oracle vector store
4. retrieved policy documents are appended as context
5. model generates the answer using memory plus retrieved policy context
6. memory is updated for the conversation ID
7. response is returned as JSON

### `ChatClient` bean requirements

Create a `ChatClient` bean in `ChatClientConfig`.

It should:

- use the autoconfigured `ChatClient.Builder`
- use a default system prompt
- register a default `MessageChatMemoryAdvisor`
- register a default `QuestionAnswerAdvisor`
- configure the vector-store advisor with `topK=3`

Advisor order matters:

1. memory advisor
2. vector-store question-answer advisor

Suggested implementation approach:

- inject `ChatClient.Builder`
- inject `ChatMemory`
- inject `VectorStore`
- build one `ChatClient` bean
- configure:
  - default system prompt
  - `MessageChatMemoryAdvisor.builder(chatMemory).build()`
  - `QuestionAnswerAdvisor.builder(vectorStore)`
  - `SearchRequest.builder().topK(3).build()`

### System prompt requirements

Use a strong system prompt that makes the behavior honest and predictable.

The prompt should instruct the model to:

- act as ShopAssist, a helpful support assistant for a demo electronics store
- answer policy/support questions using retrieved context when available
- use prior messages only when they are available through the current conversation ID
- not invent policy details
- not invent order details
- be concise and practical
- explicitly admit when the answer is not present in retrieved context or conversation memory
- not claim to know information from a different conversation

Suggested intent, not exact text:

- "Use retrieved policy context when relevant."
- "Use conversation history only for the active conversation ID."
- "If the answer is not grounded in retrieved context or current conversation history, say you do not know."
- "Do not share memory across conversation IDs."

---

## Conversation behavior requirements

The application must support stateful behavior within a conversation ID.

Expected behavior:

- if the user sends `"My name is Maya."` with `X-Conversation-Id: demo-1`
- and then sends `"What's my name?"` with `X-Conversation-Id: demo-1`
- the assistant should answer that the user's name is Maya

Memory isolation is required:

- if the user sends `"My name is Maya."` with `X-Conversation-Id: demo-1`
- and then sends `"What's my name?"` with `X-Conversation-Id: demo-2`
- the assistant should not know the name from `demo-1`

Persistence is required:

- after application restart, reusing the same `X-Conversation-Id` should allow the assistant to use previously stored messages, as long as the Oracle data volume has not been removed

Do **not** use:

- in-memory session maps as the source of truth
- browser sessions
- custom conversation persistence tables
- auth-derived user IDs

---

## API requirements

### 1) Chat endpoint

Create:

`POST /api/v1/agent/chat`

Required header:

`X-Conversation-Id: <string>`

Request body:

```json
{
  "message": "How long do refunds take?"
}
```

Response body:

```json
{
  "answer": "Refunds are typically processed within 5 to 7 business days after the returned item is received and passes inspection.",
  "mode": "stateful-rag"
}
```

Requirements:

- JSON request/response
- validate that `message` is present and non-blank
- validate that `X-Conversation-Id` is present and non-blank
- return 400 for invalid input
- keep response shape simple
- do not expose stack traces
- pass the conversation ID into the chat call through the Spring AI chat-memory advisor parameter

Suggested controller/chat call intent:

```java
chatClient.prompt()
        .user(message)
        .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
        .call()
        .content();
```

### 2) Orders endpoint

Create:

`GET /api/v1/orders`

Return seeded orders as JSON.

Purpose:

- prove Oracle relational data is working
- useful in demo/recording

### 3) Debug similarity-search endpoint

Create:

`GET /api/v1/debug/policies/search?q=<query>&topK=<optional>`

Purpose:

- allow direct validation of Oracle Vector Store similarity search independent of the LLM

Behavior:

- call `vectorStore.similaritySearch(...)` directly
- return top matching documents
- return:
  - policy code
  - type
  - content excerpt
- `topK` defaults to 3
- cap `topK` at a small safe number like 10

Example response:

```json
[
  {
    "code": "POL-REFUND-ETA",
    "type": "policy",
    "excerpt": "POL-REFUND-ETA: Refunds are typically processed within 5 to 7 business days..."
  }
]
```

### 4) Debug memory endpoint

Create:

`GET /api/v1/debug/memory?conversationId=<conversation-id>`

Purpose:

- show that memory is stored data
- help demo and validate message persistence
- allow manual inspection of conversation isolation

Behavior:

- validate that `conversationId` is present and non-blank
- read messages from `ChatMemory` for that conversation ID
- return a clean JSON shape
- do not expose raw framework internals if they produce noisy or unstable JSON
- return an empty list for an unknown conversation ID

Example response shape:

```json
[
  {
    "role": "USER",
    "text": "My name is Maya."
  },
  {
    "role": "ASSISTANT",
    "text": "Nice to meet you, Maya."
  }
]
```

---

## Service requirements

### `AssistantService`

Responsibilities:

- accept conversation ID and user message
- call the configured `ChatClient`
- pass the conversation ID to the memory advisor
- return assistant response text
- no business logic beyond orchestrating chat call

### `PolicySearchService`

Responsibilities:

- expose a method for direct similarity search used by the debug endpoint
- wrap `VectorStore.similaritySearch(SearchRequest)`
- map documents to a clean debug DTO

### `ChatMemoryDebugService`

Responsibilities:

- expose a method for reading memory by conversation ID
- wrap `ChatMemory` access
- map chat messages to a stable debug DTO

### Logging

Add useful, minimal logs:

- startup seeding summary
- startup configuration summary
- debug search query
- debug memory query
- chat request conversation ID
- maybe number of retrieved memory messages if easy
- maybe number of retrieved docs for chat requests if easy

Do not log secrets, full API keys, or full conversation transcripts by default.

---

## Error handling requirements

Add a minimal `@ControllerAdvice` or equivalent error handling so that:

- validation errors return 400 with a clean JSON error shape
- missing or blank `X-Conversation-Id` returns 400 with a clean JSON error shape
- unexpected errors return 500 with a clean JSON error shape
- no stack traces are returned to the client

Simple error response shape is fine:

```json
{
  "error": "Validation failed"
}
```

---

## README requirements

Generate or update a `README.md` that explains:

### What the app is

A stateful RAG support bot using:

- Spring Boot
- Spring AI
- Oracle Vector Store
- Spring AI JDBC chat memory
- OpenAI

### Prerequisites

- Java 25
- Maven or Maven Wrapper
- a container environment such as Docker Desktop, Rancher Desktop, etc., with Docker Compose available
- OpenAI API key

### Example Oracle assumptions

- Docker Compose service: `oracle`
- image: `gvenzl/oracle-free:23.26.1-slim`
- service: `FREEPDB1`
- app user: `shopassist`
- chat memory table: `SPRING_AI_CHAT_MEMORY`

For direct SQL access outside Spring Boot, inspect the mapped port with:

```bash
docker compose port oracle 1521
```

### Example startup commands

OpenAI:

```bash
./mvnw spring-boot:run
```

The app startup should automatically start Oracle through Spring Boot Docker Compose support.

### Example curl commands

Orders:

```bash
curl http://localhost:8080/api/v1/orders
```

Debug vector search:

```bash
curl "http://localhost:8080/api/v1/debug/policies/search?q=refunds"
```

Debug memory:

```bash
curl "http://localhost:8080/api/v1/debug/memory?conversationId=demo-1"
```

Chat:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"How long do refunds take?"}'
```

Memory demo:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"My name is Maya."}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What'\''s my name?"}'
```

Isolation demo:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-2" \
  -d '{"message":"What'\''s my name?"}'
```

---

## Acceptance criteria

The implementation is complete when all of the following are true:

1. The project is Maven-based and builds with:

```bash
./mvnw clean test
```

The default test phase must not require a real OpenAI API key, live OpenAI calls, Docker Compose, or a running Oracle container.

2. The app starts with the default configuration and automatically starts the Oracle Docker Compose service when Docker is available.

3. `GET /actuator/health` returns healthy.

4. `GET /api/v1/orders` returns the 4 seeded orders.

5. `GET /api/v1/debug/policies/search?q=refund` returns policy docs that include refund-related content.

6. `POST /api/v1/agent/chat` requires `X-Conversation-Id` and returns responses with `"mode": "stateful-rag"`.

7. `POST /api/v1/agent/chat` returns answers grounded in the seeded policy documents. Positive examples:

- for `What does POL-DAMAGE-01 say?`, the answer should mention reporting damage within 7 calendar days and eligibility for replacement or refund
- for `How long do refunds take?`, the answer should mention 5 to 7 business days after the returned item is received and inspected
- for `What can I do if my order is delayed?`, the answer should mention contacting support after the latest estimated delivery date and a carrier or delivery-status review

8. The chatbot answer is clearly grounded in seeded policy knowledge rather than a generic hallucinated answer.

9. The app supports memory within a conversation:

- send `My name is Maya.` with `X-Conversation-Id: demo-1`
- then send `What's my name?` with `X-Conversation-Id: demo-1`
- the assistant should answer with `Maya`

10. The app isolates memory across conversations:

- send `My name is Maya.` with `X-Conversation-Id: demo-1`
- then send `What's my name?` with `X-Conversation-Id: demo-2`
- the assistant should not know the name from `demo-1`

11. Memory persists across application restart when the Oracle data volume is reused.

12. `GET /api/v1/debug/memory?conversationId=demo-1` returns the stored messages for that conversation ID.

13. The `SPRING_AI_CHAT_MEMORY` table is created automatically by Spring AI JDBC memory configuration.

14. No tool calling, hybrid search, streaming responses, auth, frontend UI, or custom chat-memory persistence is implemented.

15. The code is clean and easy to extend in later installments.

---

## Test plan

Automated tests should cover:

- chat request validation rejects blank message
- chat request validation rejects missing or blank `X-Conversation-Id`
- chat response mode is `stateful-rag`
- `AssistantService` passes the conversation ID into the chat-memory advisor parameter
- `ChatClientConfig` wires memory and vector-store advisors
- debug memory endpoint returns messages for a conversation ID
- debug memory endpoint returns an empty list for unknown conversation ID
- debug memory endpoint rejects blank conversation ID
- debug vector search endpoint still maps policy search results correctly
- orders endpoint still returns seeded order DTOs
- context-load smoke tests remain self-contained with stubbed external dependencies

Manual tests should cover:

- same-conversation memory
- cross-conversation isolation
- restart persistence
- RAG answers still grounded in policy documents
- debug memory endpoint shows stored messages

---

## Implementation preferences

Prefer:

- small, readable classes
- records for DTOs
- constructor injection
- explicit names
- comments only where they add clarity
- simple design over abstraction-heavy design

Avoid:

- premature interfaces everywhere
- unnecessary generics
- over-engineered config
- speculative features for future episodes
- custom persistence code where Spring AI provides the needed capability

---

## Nice-to-have but optional

If easy, also include:

- a small `info` actuator value describing the OpenAI model configuration
- the current application mode: `stateful-rag`
- a memory configuration summary such as `maxMessages`
- a simple smoke test that verifies the Spring context loads
- service-level tests with mocks for debug search and debug memory flows

Do not spend a lot of time on testcontainers or complex integration tests for this installment.

---

## Final directive

Generate the full codebase updates for Episode 2, not just skeleton files.

The code should be ready to run locally with:

- Oracle + OpenAI
- persistent JDBC chat memory
- conversation-scoped multi-turn chat

Keep it tight, practical, and focused on this video installment.

---

## Reference notes

These notes explain the rationale behind the requirements above and are not additional implementation requirements.

This spec is aligned to the Spring AI setup used by this project: Spring AI `2.0.0-M4`, Spring Boot `4.0.5`, and Java `25`. Spring AI `2.x` aligns with Spring Boot `4.x`; do not mix this spec with the older Spring AI `1.1.x` / Spring Boot `3.5.x` combination. The Oracle vector-store starter remains `spring-ai-starter-vector-store-oracle`, `QuestionAnswerAdvisor` remains in the vector-store advisor module, and the provider-selection properties use `spring.ai.model.chat=openai`, `spring.ai.model.embedding=openai`, and the `spring.ai.openai.*` namespace.

The Episode 2 memory feature is intentionally simple: it stores and replays messages from Oracle through Spring AI JDBC chat memory. It is not intended to demonstrate summarization, long-term user profiles, auth, or advanced session management.
