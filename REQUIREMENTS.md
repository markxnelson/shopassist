# REQUIREMENTS.md

## Project goal

Build a backend-only Spring Boot application named `shopassist` for the first installment of a short video series.

This first installment should be a **stateless RAG chatbot**:
- it should answer policy/support questions using **Oracle Vector Store support in Spring AI**
- it should use **similarity search** behind the chatbot
- it should use **OpenAI GPT chat + OpenAI embeddings**
- it should **not** implement chat memory yet
- it should **not** implement tool calling yet
- it should **not** implement hybrid search yet

The result should be a simple, clean baseline app for later episodes.

---

## High-level behavior

The app is a demo customer-support assistant for a fictional electronics store called **ShopAssist**.

It should:
1. store normal business data (orders) in Oracle as relational tables
2. store policy knowledge in Oracle via Spring AI Oracle Vector Store
3. run a similarity search against the Oracle vector store for each chat request
4. use the retrieved policy context to ground the model response
5. remain stateless between requests

Important: this app should **not remember previous user messages**.  
That missing feature is intentional and will be added in a later episode.

---

## Non-goals

Do **not** add any of the following:
- chat memory
- conversation IDs
- tool calling
- return workflow mutations
- support ticket mutations
- authentication
- frontend UI
- streaming responses
- hybrid vector search / `DBMS_HYBRID_VECTOR.SEARCH`
- custom Oracle native vector SQL unless strictly necessary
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
- `spring-boot-docker-compose` for local development
- Maven wrapper files (`mvnw`, `mvnw.cmd`)

### Required dependencies

Include these dependencies:

- `org.springframework.boot:spring-boot-starter-web`
- `org.springframework.boot:spring-boot-starter-data-jpa`
- `org.springframework.boot:spring-boot-starter-actuator`
- `org.springframework.boot:spring-boot-starter-validation`
- `org.springframework.boot:spring-boot-starter-test` (test scope)
- `org.springframework.boot:spring-boot-docker-compose` (optional or development-only)
- `com.oracle.database.jdbc:ojdbc11` (runtime scope)

Spring AI dependencies:
- `org.springframework.ai:spring-ai-starter-vector-store-oracle`
- `org.springframework.ai:spring-ai-advisors-vector-store`
- `org.springframework.ai:spring-ai-starter-model-openai`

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
- use Oracle's official 26ai Free image: `container-registry.oracle.com/database/free:latest`
- let Spring Boot discover the compose file automatically
- do not use a directory named `docker`
- keep Oracle init scripts under `compose/oracle/init`
- mount `compose/oracle/init` to `/opt/oracle/scripts/startup`
- because this is a custom image name for Spring Boot Docker Compose service connections, add the compose label `org.springframework.boot.service-connection: gvenzl/oracle-free`
- use a named volume so Oracle data survives container recreation
- allow enough startup/readiness time for first-run database initialization

Oracle container defaults:
- service name: `oracle`
- image tag: `container-registry.oracle.com/database/free:latest`
- admin password env var: `ORACLE_PWD`
- app user: `shopassist`
- app password: `ShopAssist123`
- service name inside Oracle: `FREEPDB1`

Init SQL requirements:
- create `compose/oracle/init/01-bootstrap.sql`
- use the init SQL to switch into `FREEPDB1`, create the `shopassist` application user, grant the privileges needed for local JPA and vector-store schema creation, and assign quota on `USERS`
- keep init SQL focused on schema/bootstrap only in this first pass
- do not seed orders or vector documents through SQL
- keep application data seeding in Spring Boot startup code

---

## Configuration layout

Use an OpenAI-only setup.

Do **not** require separate `local` and `openai` Spring profiles for this first pass.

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

Do **not** hardcode the local JDBC URL when Docker Compose support is active.
Let the Docker Compose JDBC service connection supply the host, mapped port, and datasource URL.
Because the official Oracle image does not auto-create the application user for this setup, the datasource credentials must match the user created by `compose/oracle/init/01-bootstrap.sql`.

Configure Oracle vector store for local deterministic demos:
- `spring.ai.vectorstore.oracle.initialize-schema=true`
- `spring.ai.vectorstore.oracle.remove-existing-vector-store-table=true`
- `spring.ai.vectorstore.oracle.index-type=NONE`
- `spring.ai.vectorstore.oracle.distance-type=COSINE`

Do not add IVF or HNSW in this first installment.

Suggested application namespace:
- `app.assistant.*`
- `app.rag.*`

---

## Package structure

Use package name:

`com.example.shopassist`

Create this structure:

```text
src/main/java/com/example/shopassist/
  ShopAssistApplication.java

  config/
    ChatClientConfig.java

  controller/
    AgentController.java
    OrderController.java
    DebugSearchController.java

  service/
    AssistantService.java
    PolicySearchService.java

  dto/
    ChatRequest.java
    ChatResponse.java
    OrderResponse.java
    DebugSearchResult.java

  model/
    CustomerOrder.java
    OrderStatus.java

  repository/
    CustomerOrderRepository.java

  seed/
    DataSeeder.java
````

Use `record` types for DTOs where appropriate.

---

## Domain model requirements

### Relational entity: `CustomerOrder`

Create a JPA entity backed by a table named `CUSTOMER_ORDER`.

Fields:

* `orderId` (String, primary key)
* `productName` (String, required)
* `quantity` (Integer, required)
* `totalAmount` (BigDecimal, required)
* `status` (Enum, required)
* `purchaseDate` (LocalDate, required)
* `shippingAddress` (String, required)

### Enum: `OrderStatus`

At minimum include:

* `PROCESSING`
* `SHIPPED`
* `DELIVERED`

Optional future-proof statuses are okay, but keep the initial code simple.

---

## Seed data requirements

Seed both relational data and vector-store knowledge on startup.

### Seed 4 orders into Oracle relational storage

Use these example rows:

1. `ORD-1001`

   * productName: `Wireless Earbuds`
   * quantity: `1`
   * totalAmount: `129.99`
   * status: `DELIVERED`
   * purchaseDate: a recent date
   * shippingAddress: some realistic address

2. `ORD-1002`

   * productName: `Mechanical Keyboard`
   * quantity: `1`
   * totalAmount: `149.99`
   * status: `SHIPPED`

3. `ORD-1003`

   * productName: `USB-C Dock`
   * quantity: `1`
   * totalAmount: `89.99`
   * status: `DELIVERED`

4. `ORD-1004`

   * productName: `4K Monitor`
   * quantity: `1`
   * totalAmount: `399.99`
   * status: `PROCESSING`

### Seed 4 policy documents into the Oracle vector store

Seed them as Spring AI `Document` objects via the `VectorStore` bean, not via JPA.

Each document must contain:

* full policy text
* realistic support-policy wording, not just a single placeholder sentence
* metadata map with at least:

  * `type=policy`
  * `code=<policy code>`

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

* seed orders if they do not already exist
* seed policy documents into the vector store on startup
* log what was seeded
* keep startup deterministic for local development

Because local config drops the vector-store table on startup, it is okay for vector documents to be reseeded every run in local mode.

---

## RAG requirements

### Required chat architecture

Use Spring AI `ChatClient` plus `QuestionAnswerAdvisor`.

Do not build custom hybrid search logic.

Expected flow:

1. user sends a message to `/api/v1/agent/chat`
2. `QuestionAnswerAdvisor` performs a similarity search against the Oracle vector store
3. retrieved policy documents are appended as context
4. model generates the answer
5. response is returned as JSON

### `ChatClient` bean requirements

Create a `ChatClient` bean in `ChatClientConfig`.

It should:

* use the autoconfigured `ChatClient.Builder`
* use a default system prompt
* register a default `QuestionAnswerAdvisor`
* configure the advisor with `topK=3`

Suggested implementation approach:

* inject `ChatClient.Builder`
* inject `VectorStore`
* build one `ChatClient` bean
* configure:

  * default system prompt
  * `QuestionAnswerAdvisor.builder(vectorStore)`
  * `SearchRequest.builder().topK(3).build()`

### System prompt requirements

Use a strong system prompt that makes the behavior honest and predictable.

The prompt should instruct the model to:

* act as ShopAssist, a helpful support assistant for a demo electronics store
* answer policy/support questions using retrieved context when available
* not invent policy details
* not invent order details
* be concise and practical
* explicitly admit when the answer is not present in the retrieved context
* explicitly state that this version of the application does not remember previous conversation history

Suggested intent, not exact text:

* “Use retrieved policy context when relevant.”
* “If the answer is not grounded in retrieved context, say you do not know.”
* “Do not pretend to remember prior user messages.”

---

## Statelessness requirement

The application must remain stateless across requests.

Do **not** add:

* `ChatMemory`
* conversation persistence
* conversation ID headers
* in-memory session maps

Expected behavior:

* if the user sends `"My name is Maya."`
* and then sends `"What's my name?"` in a later request
* the assistant should say it does not retain prior conversation context yet

This behavior is intentional and part of the acceptance criteria.

---

## API requirements

### 1) Chat endpoint

Create:

`POST /api/v1/agent/chat`

Request body:

```json
{
  "message": "How long do refunds take?"
}
```

Response body:

```json
{
  "answer": "Refunds are usually processed within 5 to 7 business days after the return is received.",
  "mode": "stateless-rag"
}
```

Requirements:

* JSON request/response
* validate that message is present and non-blank
* return 400 for invalid input
* keep response shape simple
* do not expose stack traces

### 2) Orders endpoint

Create:

`GET /api/v1/orders`

Return seeded orders as JSON.

Purpose:

* prove Oracle relational data is working
* useful in demo/recording

### 3) Debug similarity-search endpoint

Create:

`GET /api/v1/debug/policies/search?q=<query>&topK=<optional>`

Purpose:

* allow direct validation of Oracle Vector Store similarity search independent of the LLM

Behavior:

* call `vectorStore.similaritySearch(...)` directly
* return top matching documents
* return:

  * policy code
  * type
  * content excerpt
* `topK` defaults to 3
* cap `topK` at a small safe number like 10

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

---

## Service requirements

### `AssistantService`

Responsibilities:

* accept user message
* call the configured `ChatClient`
* return assistant response text
* no business logic beyond orchestrating chat call

### `PolicySearchService`

Responsibilities:

* expose a method for direct similarity search used by the debug endpoint
* wrap `VectorStore.similaritySearch(SearchRequest)`
* map documents to a clean debug DTO

### Logging

Add useful, minimal logs:

* startup seeding summary
* startup configuration summary
* debug search query
* maybe number of retrieved docs for chat requests

Do not log secrets or full API keys.

---

## Error handling requirements

Add a minimal `@ControllerAdvice` or equivalent error handling so that:

* validation errors return 400 with a clean JSON error shape
* unexpected errors return 500 with a clean JSON error shape
* no stack traces are returned to the client

Simple error response shape is fine:

```json
{
  "error": "Validation failed"
}
```

---

## README requirements

Generate a `README.md` that explains:

### What the app is

A stateless RAG support bot using:

* Spring Boot
* Spring AI
* Oracle Vector Store
* OpenAI

### Prerequisites

* Java 25
* Maven or Maven Wrapper
* a container environment such as Docker Desktop, Rancher Desktop, etc., with Docker Compose available
* Oracle Container Registry access for `container-registry.oracle.com/database/free`
* OpenAI API key

### Example Oracle assumptions

* Docker Compose service: `oracle`
* image: `container-registry.oracle.com/database/free:latest`
* service: `FREEPDB1`
* app user: `shopassist`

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

Chat:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"How long do refunds take?"}'
```

Statelessness demo:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"My name is Maya."}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"What'\''s my name?"}'
```

---

## Acceptance criteria

The implementation is complete when all of the following are true:

1. The project is Maven-based and builds with:

```bash
./mvnw clean test
```

2. The app starts with the default configuration and automatically starts the Oracle Docker Compose service when Docker is available.

3. `GET /actuator/health` returns healthy.

4. `GET /api/v1/orders` returns the 4 seeded orders.

5. `GET /api/v1/debug/policies/search?q=refund` returns policy docs that include refund-related content.

6. `POST /api/v1/agent/chat` answers these well:

* `What does POL-DAMAGE-01 say?`
* `How long do refunds take?`
* `What can I do if my order is delayed?`

7. The chatbot answer is clearly grounded in seeded policy knowledge rather than a generic hallucinated answer.

8. The app remains stateless:

* sending `My name is Maya.`
* then `What's my name?`
* should not behave as if memory exists

9. No chat memory, tool calling, or hybrid search is implemented.

10. The code is clean and easy to extend in later installments.

---

## Implementation preferences

Prefer:

* small, readable classes
* records for DTOs
* constructor injection
* explicit names
* comments only where they add clarity
* simple design over abstraction-heavy design

Avoid:

* premature interfaces everywhere
* unnecessary generics
* over-engineered config
* speculative features for future episodes

---

## Nice-to-have but optional

If easy, also include:

* a small `info` actuator value describing the OpenAI model configuration
* a simple smoke test that verifies the Spring context loads
* a service-level test with mocks for the debug search endpoint flow

Do not spend a lot of time on testcontainers or complex integration tests for this first pass.

---

## Final directive

Generate the full codebase for this project, not just skeleton files.

The code should be ready to run locally with:

* Oracle + OpenAI

Keep it tight, practical, and focused on this first video installment.
This spec is aligned to the current Spring AI setup as of 2026-04-16: Spring AI `2.0.0-M4` is the newest available Spring AI release line, Spring AI `2.x` aligns with Spring Boot `4.x`, and Spring Boot `4.0.5` supports Java `17` through `26`, which keeps Java `25` in the supported range. For local infrastructure, Spring Boot `4.0.5` Docker Compose support auto-discovers `compose.yaml`, can manage the local container lifecycle, and supports custom image names through the `org.springframework.boot.service-connection` label. The Oracle vector-store starter remains `spring-ai-starter-vector-store-oracle`, `QuestionAnswerAdvisor` remains in the vector-store advisor module, and the current provider-selection and property names for this OpenAI-only setup use `spring.ai.model.chat=openai`, `spring.ai.model.embedding=openai`, and the `spring.ai.openai.*` namespace. Oracle’s vector-store config also continues to expose `initialize-schema`, `index-type`, `distance-type`, `dimensions`, and `remove-existing-vector-store-table`.

The local Oracle setup also matches Oracle's current container guidance: Oracle Container Registry currently publishes Oracle AI Database 26ai Free under `container-registry.oracle.com/database/free`, with `:latest` as the current full-image tag. Oracle's official image uses `ORACLE_PWD`, exposes the `FREEPDB1` pluggable database by default, and runs SQL startup scripts from `/opt/oracle/scripts/startup`. The model defaults in the spec also match current docs: Spring AI’s OpenAI chat docs list `gpt-4o-mini` among supported chat model options, OpenAI’s embedding API still exposes `text-embedding-3-small` and `text-embedding-3-large`, Spring AI’s OpenAI embedding config supports `text-embedding-3-small`, and `text-embedding-3-small` defaults to 1536 dimensions.

Oracle’s current docs and product pages support the overall design choice here as well: Oracle AI Vector Search is meant for semantic similarity search, and Oracle AI Database Free/Autonomous AI Database Free currently exposes AI Vector Search so you can keep embeddings and business data in the same Oracle database. 
