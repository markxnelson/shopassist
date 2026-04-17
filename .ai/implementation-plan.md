# ShopAssist Implementation Plan

## Goal

Implement the first video-series version of `shopassist`: a backend-only, stateless RAG support assistant built with Spring Boot, Spring AI, Oracle Vector Store, Oracle Free in Docker Compose, and OpenAI.

This plan follows the current `REQUIREMENTS.md` and assumes we are building a demo-oriented application with:

- one default `application.yml`
- OpenAI only
- Spring Boot Docker Compose support for local Oracle lifecycle
- deterministic local seeding
- no chat memory, tools, streaming, frontend, or hybrid search

## Execution order

Build in this order:

1. Project scaffold and dependency management
2. Local Oracle compose/bootstrap assets
3. Base Spring configuration
4. Domain model and relational repository
5. Vector-store seeding and search service
6. Chat client and assistant service
7. REST controllers and error handling
8. Tests
9. README and final verification

This order reduces thrash because each later step depends on the previous layer being stable.

## Phase 1: Project scaffold

### Deliverables

- Maven project using Spring Boot parent `4.0.5`
- Java release `25`
- Maven wrapper
- required dependencies from the requirements doc
- package root `com.example.shopassist`
- main application class `ShopAssistApplication`

### Tasks

- create `pom.xml`
- import Spring AI BOM `2.0.0-M4`
- add Boot starters: web, data-jpa, actuator, validation, test
- add `spring-boot-docker-compose` as optional Maven dependency
- add Oracle JDBC runtime dependency
- add `org.springframework.ai:spring-ai-starter-model-openai`
- add `org.springframework.ai:spring-ai-starter-vector-store-oracle`
- add `org.springframework.ai:spring-ai-advisors-vector-store`
- confirm no Lombok is used

### Verification

- `./mvnw -q -DskipTests compile` succeeds
- dependency versions resolve cleanly

## Phase 2: Local Oracle infrastructure

### Deliverables

- root `compose.yaml`
- Oracle init directory under `compose/oracle/init`
- `compose/oracle/init/01-bootstrap.sql`

### Tasks

- configure Compose service `oracle`
- use image `gvenzl/oracle-free:23.26.1-slim`
- set `ORACLE_PASSWORD`, `APP_USER`, and `APP_USER_PASSWORD`
- mount init scripts to `/container-entrypoint-initdb.d`
- use a named volume for database persistence
- include a health check using `healthcheck.sh`
- prefer ephemeral host port mapping for `1521`
- keep init SQL minimal; do not recreate the app user
- align Compose health-check timing with the `spring.docker.compose.readiness.timeout=5m` application setting because first-run Oracle startup can be slow

### Verification

- `docker compose config` renders successfully
- Spring Boot can later discover the Oracle service connection

## Phase 3: Application configuration

### Deliverables

- `src/main/resources/application.yml`

### Tasks

- configure app name
- expose `health` and `info`
- set `spring.jpa.hibernate.ddl-auto=update`
- set `spring.docker.compose.lifecycle-management=start-only`
- set `spring.docker.compose.readiness.timeout=5m`
- set datasource username/password defaults for `shopassist`
- set `spring.ai.model.chat=openai`
- set `spring.ai.model.embedding=openai`
- set `spring.ai.openai.api-key=${OPENAI_API_KEY}`
- set `spring.ai.openai.chat.options.model=${OPENAI_CHAT_MODEL:gpt-4o-mini}`
- set `spring.ai.openai.chat.options.temperature=0.2`
- set `spring.ai.openai.embedding.options.model=${OPENAI_EMBEDDING_MODEL:text-embedding-3-small}`
- set `spring.ai.vectorstore.oracle.dimensions=1536`
- set `spring.ai.vectorstore.oracle.initialize-schema=true`
- set `spring.ai.vectorstore.oracle.remove-existing-vector-store-table=true`
- set `spring.ai.vectorstore.oracle.index-type=NONE`
- set `spring.ai.vectorstore.oracle.distance-type=COSINE`
- add app-specific namespaces such as `app.assistant.system-prompt` and `app.rag.top-k`
- set `app.rag.top-k=3`
- keep the single `application.yml` explicitly framed as a demo-only convenience
- note that `spring.docker.compose.lifecycle-management=start-only` is intentional so local Oracle is not stopped on every app shutdown during development iteration

### Verification

- application properties bind cleanly
- startup does not require hardcoded JDBC URL

## Phase 4: Domain and relational data

### Deliverables

- `model/CustomerOrder.java`
- `model/OrderStatus.java`
- `repository/CustomerOrderRepository.java`
- `dto/OrderResponse.java`

### Tasks

- model `CUSTOMER_ORDER` as a JPA entity
- use explicit field mappings where helpful
- keep entity simple and readable
- add repository for basic reads

### Verification

- context loads with JPA mappings
- seeded orders can be saved and read back

## Phase 5: Seed data and vector-store search

### Deliverables

- `seed/DataSeeder.java`
- `service/PolicySearchService.java`
- `dto/DebugSearchResult.java`

### Tasks

- implement the seeder as a `CommandLineRunner` or `ApplicationRunner`
- seed four orders if missing
- reseed the four realistic policy documents into `VectorStore` on each local startup
- attach metadata including `type=policy` and `code`
- log seeding summary
- implement direct similarity search service using `SearchRequest`
- map vector documents to a small debug DTO
- keep order seeding idempotent
- rely on `remove-existing-vector-store-table=true` for deterministic vector reseeding instead of adding extra idempotency checks to the vector path

### Verification

- seeded orders exist after startup
- similarity search returns refund-related policy content for refund queries

## Phase 6: Chat and RAG wiring

### Deliverables

- `config/ChatClientConfig.java`
- `service/AssistantService.java`

### Tasks

- create a single `ChatClient` bean
- inject `ChatClient.Builder` and `VectorStore`
- configure default system prompt from application properties
- register `QuestionAnswerAdvisor`
- set advisor `topK=3`
- keep assistant service thin and orchestration-focused
- ensure the prompt explicitly tells the model not to invent policy details
- ensure the prompt explicitly tells the model not to invent order details
- ensure the prompt explicitly tells the model to admit when the answer is not in retrieved context
- ensure the prompt explicitly tells the model this version does not remember previous conversation history
- ensure the prompt keeps responses concise and practical

### Verification

- chat path uses retrieved context
- stateless behavior is preserved across requests

## Phase 7: API layer and error handling

### Deliverables

- `controller/AgentController.java`
- `controller/OrderController.java`
- `controller/DebugSearchController.java`
- `dto/ChatRequest.java`
- `dto/ChatResponse.java`
- global error handler

### Tasks

- implement `POST /api/v1/agent/chat`
- validate incoming request body
- return simple JSON response with `answer` and `mode`
- implement `GET /api/v1/orders`
- implement `GET /api/v1/debug/policies/search`
- cap `topK` defensively
- add `@ControllerAdvice` for clean 400/500 responses
- use the simple error JSON shape `{ "error": "Validation failed" }` for validation failures

### Verification

- invalid chat input returns 400 JSON
- no stack traces leak in responses
- each endpoint responds with the required shape

## Phase 8: Tests

### Deliverables

- context-load smoke test
- service/controller tests with mocks or stubs

### Tasks

- ensure `./mvnw clean test` runs without real OpenAI access
- mock or stub AI interactions
- avoid requiring Oracle container startup in test phase
- add a simple `@SpringBootTest` context-load smoke test only if OpenAI- and datasource-dependent beans are stubbed or disabled
- prefer controller validation tests that isolate MVC behavior
- add a service-level test for the debug search flow with mocks
- add an assistant orchestration test with mocked chat/vector collaborators
- cover:
  - context load
  - validation behavior
  - debug search mapping behavior
  - assistant orchestration behavior

### Verification

- `./mvnw clean test` passes locally
- tests are deterministic and do not call external services

## Phase 9: README and final validation

### Deliverables

- `README.md`

### Tasks

- describe the app and demo scope
- list prerequisites
- explain local Oracle via Docker Compose
- include startup command
- include sample curl commands
- mention statelessness behavior explicitly
- if included, document the optional actuator `info` contribution for OpenAI model configuration

### Verification

- README matches actual implementation
- sample commands line up with exposed endpoints

## Acceptance checklist

- project builds with Maven wrapper
- Boot app starts and manages Oracle Compose lifecycle locally
- `GET /actuator/health` is healthy
- `GET /api/v1/orders` returns four seeded orders
- `GET /api/v1/debug/policies/search?q=refund` returns refund-related policy matches
- `POST /api/v1/agent/chat` returns grounded answers for the three sample questions
- chatbot does not pretend to remember previous messages
- no chat memory, tool calling, or hybrid search has been added

## Recommended implementation slices

If implementing incrementally, use these slices:

### Slice 1

- scaffold project
- add compose assets
- add `application.yml`
- verify app starts

### Slice 2

- add JPA entity/repository
- add seeder for orders
- verify relational path

### Slice 3

- add vector seeding and debug search service/controller
- verify similarity search directly

### Slice 4

- add chat config and assistant service
- add chat controller
- verify RAG flow end to end

### Slice 5

- add tests
- add README
- do final cleanup

## Risks to watch

- Spring AI `2.0.0-M4` milestone APIs may differ slightly from older examples
- Oracle startup time can be slow on first run; readiness settings matter
- vector-store initialization and table reset settings are intentionally destructive for demo repeatability
- service-connection-based JDBC discovery depends on the Compose service being recognized correctly
- tests must avoid accidental OpenAI or Docker dependencies
- the single-file configuration is intentionally demo-oriented and should not silently turn into a production-style assumption

## Definition of done

Implementation is done when the application can be started locally for the demo, answers grounded policy questions using Oracle Vector Store, exposes the required endpoints, remains stateless, and passes `./mvnw clean test` without external dependencies.
