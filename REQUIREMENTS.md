# ShopAssist Episode 4 Requirements

## Project Goal

Build a backend-only Spring Boot application named `shopassist` for the fourth installment of a short video series.

Episode 4 extends the Episode 3 stateful RAG chatbot with **Oracle TxEventQ-backed workflow initiation**:

- answer policy/support questions using Oracle Vector Store support in Spring AI
- persist chat memory in Oracle through Spring AI JDBC chat memory
- scope memory by a caller-supplied `X-Conversation-Id`
- keep the same `POST /api/v1/agent/chat` endpoint
- allow the assistant to call backend tools for order lookup, return workflow initiation, and support ticket workflow initiation
- publish action events to Oracle TxEventQ through Spring JMS/AQ JMS
- consume those events asynchronously and enforce business rules in backend code, not in the model

The result should be a simple, clean demo app that shows an assistant which knows things, remembers conversations, and can now safely start narrow database-backed workflows.

---

## High-Level Behavior

The app is a demo customer-support assistant for a fictional electronics store called **ShopAssist**.

It should:

1. store normal business data in Oracle relational tables
2. store policy knowledge in Oracle via Spring AI Oracle Vector Store
3. persist chat history in Oracle via Spring AI JDBC chat memory
4. scope chat history by `X-Conversation-Id`
5. run similarity search against the Oracle vector store for each chat request
6. use conversation memory and retrieved policy context to ground model responses
7. let the model call narrow application tools for supported business actions
8. publish action events to Oracle TxEventQ
9. rely on backend consumer validation before mutating business state

Expected Episode 4 flow:

```text
User -> ChatClient
        -> ChatMemory (Oracle JDBC table)
        -> VectorStore (RAG)
        -> Model
        -> Tool request when needed
        -> Backend tool publishes TxEventQ event
        -> JMS consumer + repository validation
        -> Model response
```

Important: tool calling is orchestration, not autonomy. The backend owns business policy.

---

## Non-Goals

Do **not** add any of the following:

- frontend UI
- streaming responses
- authentication or user accounts
- payment changes
- approvals
- external APIs
- email notifications
- external workflow orchestration engines
- separate worker services
- hybrid vector search / `DBMS_HYBRID_VECTOR.SEARCH`
- custom Oracle native vector SQL unless strictly necessary
- chat-history summarization
- token-window management beyond a simple `maxMessages` limit
- Gradle or Groovy

Use **Maven only**.

---

## Tech Stack Requirements

Use:

- Java 25
- Maven
- Spring Boot 4.0.x
- Spring AI 2.0.0-M4 BOM
- Oracle Database Free / Oracle AI Database Free reachable over JDBC
- Oracle Vector Store starter from Spring AI
- Spring AI vector-store advisor support
- Spring AI JDBC chat memory repository support
- Spring AI tool calling
- OpenAI for chat and embeddings
- Spring Data JPA for relational order and support-ticket tables
- Oracle TxEventQ through Spring JMS/AQ JMS
- Actuator for health check

Use plain Java only:

- no Lombok
- constructor injection only
- no field injection

---

## Configuration Requirements

Use one default `src/main/resources/application.yml` for this demo.

Configure:

- app name
- actuator exposure for `health` and `info`
- JPA `ddl-auto=update`
- assistant prompt config
- RAG topK config
- memory max message config
- Spring Boot Docker Compose settings for local Oracle startup
- `spring.docker.compose.lifecycle-management=start-only`
- `spring.docker.compose.readiness.timeout=5m`
- datasource username/password defaults for `shopassist` / `ShopAssist123`
- `spring.ai.model.chat=openai`
- `spring.ai.model.embedding=openai`
- `spring.ai.openai.api-key=${OPENAI_API_KEY}`
- `spring.ai.openai.chat.options.model=${OPENAI_CHAT_MODEL:gpt-4o-mini}`
- `spring.ai.openai.chat.options.temperature=0.2`
- `spring.ai.openai.embedding.options.model=${OPENAI_EMBEDDING_MODEL:text-embedding-3-small}`
- `spring.ai.vectorstore.oracle.dimensions=1536`
- `spring.ai.vectorstore.oracle.initialize-schema=true`
- `spring.ai.vectorstore.oracle.remove-existing-vector-store-table=true`
- `spring.ai.vectorstore.oracle.index-type=NONE`
- `spring.ai.vectorstore.oracle.distance-type=COSINE`
- `spring.ai.chat.memory.repository.jdbc.initialize-schema=always`
- `spring.datasource.type=oracle.ucp.jdbc.PoolDataSource`
- `spring.jms.pub-sub-domain=false`
- `spring.jms.template.receive-timeout=-1`
- `spring.jms.listener.session.transacted=true`
- `spring.jackson.datatype.datetime.write-dates-as-timestamps=false`
- `app.workflow.queue-name=SHOPASSIST_WORKFLOW_TEQ`
- `app.assistant.system-prompt`
- `app.rag.top-k=3`
- `app.memory.max-messages=100`

Because this is a demo application, it is acceptable for the single default `application.yml` to include local-development Docker Compose settings and local deterministic vector-store settings together. Call this out clearly in the README.

---

## Local Oracle Requirements

Run the local Oracle database through Spring Boot Docker Compose support.

Requirements:

- root `compose.yaml`
- Docker Compose service named `oracle`
- image `gvenzl/oracle-free:23.26.1-slim`
- service name inside Oracle: `FREEPDB1`
- app user: `shopassist`
- app password: `ShopAssist123`
- named volume for database persistence
- health check using `healthcheck.sh`
- init scripts under `compose/oracle/init`
- every-start scripts under `compose/oracle/start`
- minimal `compose/oracle/init/01-bootstrap.sql`
- idempotent TxEventQ repair script `compose/oracle/start/01-ensure-txeventq.sql`
- TxEventQ queue `shopassist.SHOPASSIST_WORKFLOW_TEQ` created during bootstrap
- queue-level `ENQUEUE` and `DEQUEUE` privileges for `shopassist`
- direct `EXECUTE` privilege on `DBMS_AQIN` for the AQ/JMS runtime connection path
- idempotent repair of stale `CUSTOMER_ORDER.STATUS` check constraints so reused volumes allow `PREPARING_RETURN`
- no SQL seeding of orders, vector documents, tickets, or chat memory

Spring Boot should discover the Oracle service connection. Do not hardcode the local JDBC URL when Docker Compose support is active.

Expected application-created tables include:

- `CUSTOMER_ORDER`
- `SUPPORT_TICKET`
- `SPRING_AI_CHAT_MEMORY`
- Spring AI Oracle vector-store table or tables

---

## Package Structure

Use package name:

`com.example.shopassist`

Maintain this structure:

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
    SupportTicket.java

  repository/
    CustomerOrderRepository.java
    SupportTicketRepository.java

  seed/
    DataSeeder.java

  tools/
    AgentTools.java

  workflow/
    WorkflowEvent.java
    WorkflowEventPublisher.java
    JmsWorkflowEventPublisher.java
    WorkflowEventConsumer.java
```

Use `record` types for DTOs where appropriate.

---

## Domain Model Requirements

### `CustomerOrder`

JPA entity backed by `CUSTOMER_ORDER`.

Fields:

- `orderId` (String, primary key)
- `productName` (String, required)
- `quantity` (Integer, required)
- `totalAmount` (BigDecimal, required)
- `status` (Enum, required)
- `purchaseDate` (LocalDate, required)
- `shippingAddress` (String, required)

### `OrderStatus`

Include:

- `PROCESSING`
- `SHIPPED`
- `DELIVERED`
- `PREPARING_RETURN`

### `SupportTicket`

JPA entity backed by `SUPPORT_TICKET`.

Fields:

- `ticketId` (generated primary key)
- `orderId`
- `issue`
- `priority`
- `status`
- `createdAt`

Keep the entity simple. Do not add relationships unless the demo requires them.

---

## Seed Data Requirements

Seed relational data and vector-store knowledge on startup.

### Orders

Seed these four deterministic demo orders into Oracle relational storage:

1. `ORD-1001`
   - product: `Wireless Earbuds`
   - status: `DELIVERED`
   - recent enough to be return eligible

2. `ORD-1002`
   - product: `Mechanical Keyboard`
   - status: `SHIPPED`
   - suitable for status lookup and support-ticket creation

3. `ORD-1003`
   - product: `USB-C Dock`
   - status: `DELIVERED`
   - outside the return window

4. `ORD-1004`
   - product: `4K Monitor`
   - status: `PROCESSING`
   - not returnable yet

The demo orders should be reset/upserted on startup so repeated recordings behave the same way.

### Policy Documents

Seed four realistic support-policy documents into the Oracle vector store as Spring AI `Document` objects:

- `POL-RETURN-30`
- `POL-DAMAGE-01`
- `POL-SHIP-DELAY`
- `POL-REFUND-ETA`

Each document must include metadata with at least:

- `type=policy`
- `code=<policy code>`

Because local config drops the vector-store table on startup, vector documents should be reseeded every run in local mode.

Do not seed chat memory.

---

## Chat, RAG, And Memory Requirements

Use Spring AI `ChatClient` plus:

- `MessageChatMemoryAdvisor`
- `QuestionAnswerAdvisor`
- registered application tools

Advisor order:

1. memory advisor
2. vector-store question-answer advisor

The `ChatClient` bean should:

- use the autoconfigured `ChatClient.Builder`
- use a default system prompt
- register the memory advisor
- register the vector-store advisor with `topK=3`
- register `AgentTools` with `defaultTools(...)`

The chat endpoint must pass the conversation ID into the chat call through the Spring AI chat-memory advisor parameter.
It must also pass the conversation ID to tool calls through Spring AI `ToolContext` so workflow events can carry the originating conversation ID without exposing it to the model.

Memory must be isolated by conversation ID. A fact shared in one conversation must not appear in a different conversation.

---

## System Prompt Requirements

The prompt should instruct the model to:

- act as ShopAssist, a concise support assistant for a demo electronics store
- answer policy/support questions using retrieved context when available
- use prior messages only when available through the active conversation ID
- use tools for order lookup, return initiation, and support ticket creation
- treat tool results as the source of truth for business actions
- relay workflow-started tool responses directly
- explain backend validation failures clearly
- not invent policy details
- not invent order details
- not invent action outcomes
- say it does not know when the answer is not grounded in retrieved context, conversation history, or tool results
- not share memory across conversation IDs

Keep the prompt short and practical.

---

## Tool Calling Requirements

Add one tool class named `AgentTools` or `ShopAssistTools`.

Required tools:

- `lookupOrderStatus(orderId)`
- `initiateReturn(orderId, reason)`
- `createSupportTicket(orderId, issue, priority)`

Tool methods must be narrow and deterministic:

- no generic database access
- no arbitrary SQL execution
- no payment changes
- no destructive operations
- no external API calls

### Order Lookup

Behavior:

- read-only
- find the order by ID
- return current status and minimal order details
- return a clear not-found message if missing

### Return Initiation

The tool must validate structural input, verify the order exists for fast feedback, publish a `RETURN_REQUESTED` event, and return a workflow-started message. It must not update the order inline.

The consumer must validate that:

- the order exists
- the order status is `DELIVERED`
- the order is within the 30-day return window
- the return has not already been initiated

On success:

- update status to `PREPARING_RETURN`
- persist the change

On failure:

- do not update the database
- log a clear rejection reason and discard the consumed event normally

Use `purchaseDate` as the demo return-window anchor unless a delivery-date field is added later.

### Support Ticket Creation

Behavior:

- the tool verifies the order exists for fast feedback
- default blank or unknown priority to `NORMAL`
- publish a `SUPPORT_TICKET_REQUESTED` event
- return a workflow-started message
- the consumer verifies the order exists
- default ticket status to `OPEN`
- insert a `SUPPORT_TICKET` row

Unknown or malformed workflow events must be logged and discarded without throwing from the transacted JMS listener, so bad messages do not redeliver forever.

---

## API Requirements

### Chat Endpoint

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
- keep `mode` as `stateful-rag`
- do not expose stack traces
- do not add new public endpoints for business actions

### Orders Endpoint

Create:

`GET /api/v1/orders`

Purpose:

- prove Oracle relational data is working
- show seeded demo orders

### Debug Similarity-Search Endpoint

Create:

`GET /api/v1/debug/policies/search?q=<query>&topK=<optional>`

Purpose:

- validate Oracle Vector Store similarity search independently from the LLM

Behavior:

- call `vectorStore.similaritySearch(...)`
- return policy code, type, and content excerpt
- default `topK` to 3
- cap `topK` at a small safe number like 10

### Debug Memory Endpoint

Create:

`GET /api/v1/debug/memory?conversationId=<conversation-id>`

Purpose:

- show that memory is stored data
- help demo conversation isolation

Behavior:

- validate that `conversationId` is present and non-blank
- read messages from `ChatMemory`
- return stable JSON with `role` and `text`
- return an empty list for an unknown conversation ID

---

## Demo Scenarios

The following prompts should work through `POST /api/v1/agent/chat`:

1. Memory callback:
   - `My name is Maya.`
   - `What's my name?`
   - same `X-Conversation-Id` should remember `Maya`

2. Order lookup:
   - `What is the status of order ORD-1002?`
   - should answer from Oracle-backed order data

3. Successful return:
   - `I want to return order ORD-1001 because the product was defective.`
   - should start a return workflow, then asynchronously update status to `PREPARING_RETURN`

4. Failed return:
   - `I want to return order ORD-1003 because the product was defective.`
   - should start a return workflow, then the consumer should reject it in logs and leave the order unchanged

5. Support ticket:
   - `Create a high-priority support ticket for ORD-1002 because shipping is stuck.`
   - should start a support-ticket workflow, then asynchronously insert a `SUPPORT_TICKET` row

Optional database inspection:

```sql
SELECT * FROM CUSTOMER_ORDER;
SELECT * FROM SUPPORT_TICKET;
```

---

## Error Handling Requirements

Add minimal error handling so that:

- validation errors return 400 with a clean JSON error shape
- missing or blank `X-Conversation-Id` returns 400 with a clean JSON error shape
- upstream AI/provider failures return appropriate clean JSON errors
- unexpected errors return 500 with a clean JSON error shape
- no stack traces are returned to the client

Simple error response shape is fine:

```json
{
  "error": "Validation failed"
}
```

---

## Testing Requirements

The default test phase must be deterministic and self-contained:

```bash
./mvnw clean test
```

Requirements:

- no real OpenAI API key required
- no live OpenAI API calls
- no running Oracle container required
- no Docker Compose startup required
- use mocks or stubs for AI, vector store, chat memory, and repositories as needed

Automated tests should cover:

- chat request validation
- chat response mode is `stateful-rag`
- `AssistantService` passes conversation ID into the memory advisor parameter
- `AssistantService` passes conversation ID into tool context
- `ChatClientConfig` wires memory advisor, vector-store advisor, and tools
- tool behavior for order lookup
- tool behavior for return workflow event publication
- tool behavior for support-ticket workflow event publication and priority defaulting
- workflow publisher JSON and JMS destination usage
- workflow consumer successful and rejected return events
- workflow consumer support ticket creation
- workflow consumer malformed or unknown event discard behavior
- deterministic order seeding
- debug memory endpoint behavior
- debug vector search mapping
- orders endpoint behavior
- self-contained context-load smoke tests

Manual tests should cover:

- same-conversation memory
- cross-conversation isolation
- restart persistence
- RAG answers grounded in policy documents
- order lookup
- return workflow success
- return workflow validation failure in the consumer
- support ticket workflow creation
- optional database inspection of `CUSTOMER_ORDER` and `SUPPORT_TICKET`

---

## README Requirements

`README.md` should explain:

- what the Episode 4 app is
- prerequisites
- local Oracle assumptions
- startup command
- test command
- memory demo
- RAG examples
- tool-calling examples
- workflow verification notes
- manual verification steps

The README and this requirements document should stay aligned on the public behavior and non-goals.

---

## Acceptance Criteria

The implementation is complete when all of the following are true:

1. `./mvnw clean test` passes without OpenAI, Oracle, or Docker.
2. The app starts with the default configuration and automatically starts Oracle through Spring Boot Docker Compose when Docker is available.
3. `GET /actuator/health` returns healthy.
4. `GET /api/v1/orders` returns the four seeded orders.
5. `GET /api/v1/debug/policies/search?q=refund` returns refund-related policy docs.
6. `POST /api/v1/agent/chat` requires `X-Conversation-Id` and returns `"mode": "stateful-rag"`.
7. RAG answers are grounded in seeded policy documents.
8. Memory works within a conversation ID.
9. Memory is isolated across conversation IDs.
10. Memory persists across application restart when the Oracle data volume is reused.
11. `GET /api/v1/debug/memory?conversationId=demo-1` returns stored messages for that conversation ID.
12. `SPRING_AI_CHAT_MEMORY` is created automatically by Spring AI JDBC memory configuration.
13. The assistant can look up order status for `ORD-1002`.
14. The assistant can start a return workflow for eligible `ORD-1001`.
15. The TxEventQ consumer rejects an ineligible return for `ORD-1003` and leaves the order unchanged.
16. The assistant can start a high-priority support ticket workflow for `ORD-1002`.
17. Order and ticket changes are persisted in Oracle.
18. No new public endpoint is required for business actions.
19. No frontend, auth, streaming, hybrid search, payment changes, approvals, external APIs, separate worker service, or workflow engine is implemented.
20. The code remains small, localized, and easy to extend in later installments.

---

## Final Directive

Generate the full codebase updates for Episode 4, not just skeleton files.

The code should be ready to run locally with:

- Oracle + OpenAI
- persistent JDBC chat memory
- Oracle vector-store RAG
- narrow backend tool calling
- Oracle TxEventQ workflow events
- backend-owned consumer validation rules

Keep it tight, practical, and focused on this video installment.
