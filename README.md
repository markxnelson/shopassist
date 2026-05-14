# ShopAssist

`shopassist` is a backend-only demo application for a short video series. This fourth installment is a stateful RAG customer-support assistant that can call backend tools which start Oracle TxEventQ-backed workflows for controlled business actions. It is built with Spring Boot, Spring AI, Oracle Vector Store, Spring AI JDBC chat memory, Oracle relational persistence, Oracle TxEventQ through Spring JMS/AQ JMS, and OpenAI.

It demonstrates:

- Oracle relational storage for seeded orders
- Oracle Vector Store similarity search for policy knowledge
- a stateful chat endpoint grounded by retrieved policy documents
- persistent chat memory scoped by `X-Conversation-Id`
- Spring AI tool calling for order lookup and workflow initiation
- Oracle TxEventQ-backed asynchronous workflows for return initiation and support ticket creation
- Spring Boot Docker Compose support for local Oracle startup
- actuator health and demo metadata endpoints for quick verification

## Demo scope

This version is intentionally narrow:

- no frontend
- no hybrid search
- no auth or user accounts
- no chat-history summarization
- no payment changes, approvals, external APIs, separate workflow engine, or multi-service split

The single default `application.yml` combines local Docker Compose settings and deterministic demo-oriented vector-store settings on purpose for this video installment.

## Prerequisites

- Java 25
- Maven or the Maven Wrapper
- a container environment such as Docker Desktop, Rancher Desktop, etc., with Docker Compose available
- an OpenAI API key

## Local Oracle setup

The application uses Spring Boot Docker Compose support with:

- Docker Compose service: `oracle`
- image: `gvenzl/oracle-free:23.26.1-slim`
- Oracle service name: `FREEPDB1`
- application user: `shopassist`
- business tables: `CUSTOMER_ORDER`, `SUPPORT_TICKET`
- chat memory table: `SPRING_AI_CHAT_MEMORY`
- workflow queue: `SHOPASSIST_WORKFLOW_TEQ`
- one-time init hook: `compose/oracle/init`
- every-start hook: `compose/oracle/start`

For direct SQL access outside Spring Boot, inspect the mapped host port with:

```bash
docker compose port oracle 1521
```

## Running the app

Set your OpenAI API key and start the application:

```bash
export OPENAI_API_KEY=your-key-here
./mvnw spring-boot:run
```

On startup, Spring Boot should automatically start the local Oracle container through Docker Compose.
The first Oracle startup can take a few minutes while the database initializes.
Because policy documents are embedded during startup, the application requires a valid OpenAI API key to finish booting successfully.
If `OPENAI_API_KEY` is missing, startup fails fast before the app finishes booting.
If the key is present but invalid, the app may still reach Oracle successfully and then fail later when generating embeddings for the seeded policy documents.

TxEventQ grants, queue setup, and persisted demo schema repairs are kept in the every-start hook so existing Oracle volumes are repaired automatically when the container starts. The hook also replaces the older generated `CUSTOMER_ORDER.STATUS` check constraint that rejected the `PREPARING_RETURN` workflow state with `CK_CUSTOMER_ORDER_STATUS`.

If the Oracle container is already running from an older Compose definition and startup fails with `PLS-00201: identifier 'DBMS_AQIN' must be declared`, a missing workflow queue, or `ORA-02290` when the return workflow sets `PREPARING_RETURN`, recreate just the container so Docker Compose picks up the new `compose/oracle/start` mount:

```bash
docker compose up -d --force-recreate oracle
```

You can also run the repair script manually against an already-running container:

```bash
docker compose exec -T oracle sqlplus -s / as sysdba < compose/oracle/start/01-ensure-txeventq.sql
```

## Running tests

The default test phase is offline and does not require a live OpenAI API call or a running Oracle container:

```bash
./mvnw clean test
```

## Manual smoke test

After the application starts, these commands exercise the main Episode 4 flow.

Health:

```bash
curl http://localhost:8080/actuator/health
```

Seeded relational data:

```bash
curl http://localhost:8080/api/v1/orders
```

Vector search without the chat model:

```bash
curl "http://localhost:8080/api/v1/debug/policies/search?q=refund"
```

Stateful memory in one conversation:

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

Conversation isolation:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-2" \
  -d '{"message":"What'\''s my name?"}'
```

Stored memory inspection:

```bash
curl "http://localhost:8080/api/v1/debug/memory?conversationId=demo-1"
```

## Example requests

Health:

```bash
curl http://localhost:8080/actuator/health
```

Info:

```bash
curl http://localhost:8080/actuator/info
```

The `info` payload includes demo metadata plus the configured OpenAI models and Oracle vector-store settings.
In this demo it includes fields such as `demo`, `mode`, `chatProvider`, `chatModel`, `embeddingModel`, `vectorStore`, `vectorIndexType`, `vectorDistanceType`, `ragTopK`, and `memoryMaxMessages`.

Orders:

```bash
curl http://localhost:8080/api/v1/orders
```

Debug vector search:

```bash
curl "http://localhost:8080/api/v1/debug/policies/search?q=refunds"
```

This endpoint is useful for validating Oracle vector-store retrieval separately from the chat model response.

Debug memory:

```bash
curl "http://localhost:8080/api/v1/debug/memory?conversationId=demo-1"
```

This endpoint is useful for showing that chat memory is stored data scoped by conversation ID.

Chat:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"How long do refunds take?"}'
```

The chat response shape is:

```json
{
  "answer": "Refunds are typically processed within 5 to 7 business days after the returned item is received and passes inspection.",
  "mode": "stateful-rag"
}
```

Additional acceptance-style chat examples:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What does POL-DAMAGE-01 say?"}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What can I do if my order is delayed?"}'
```

Episode 4 tool-calling and workflow examples:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What is the status of order ORD-1002?"}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1001 because the product was defective."}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1003 because the product was defective."}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"Create a high-priority support ticket for ORD-1002 because shipping is stuck."}'
```

The action responses should say the return or support-ticket workflow was started. The actual order update or ticket insert is completed asynchronously by the TxEventQ consumer; watch application logs or inspect Oracle afterward to see the workflow consume the event and apply the state change.

If the AI provider rejects the request, the API returns a clean JSON error response:

- `502 Bad Gateway` for non-transient upstream failures such as an invalid API key
- `503 Service Unavailable` for transient upstream failures such as rate limiting or temporary provider issues

## Memory demo

This version remembers prior messages within the same conversation ID.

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

The assistant should answer with `Maya`.

Memory is isolated by conversation ID:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-2" \
  -d '{"message":"What'\''s my name?"}'
```

The assistant should not know the name from `demo-1`.

## Verification notes

The automated test suite includes:

- isolated Spring Boot context smoke coverage without Oracle or OpenAI
- Boot web smoke coverage for actuator health, actuator info, seeded orders, debug policy search, debug memory, acceptance-style chat questions, memory, and conversation isolation
- tool tests for order lookup and workflow event publication
- workflow publisher/consumer tests for TxEventQ message serialization, return state updates, support ticket creation, and malformed event discard behavior
- controller and service tests with mocks or stubs

Suggested manual verification once Docker and a valid `OPENAI_API_KEY` are available:

- start the app with `./mvnw spring-boot:run`
- confirm `GET /actuator/health` returns `UP`
- confirm `GET /api/v1/orders` returns the four seeded orders
- confirm `GET /api/v1/debug/policies/search?q=refund` returns refund-related policy documents
- ask `How long do refunds take?`
- ask `What does POL-DAMAGE-01 say?`
- ask `What can I do if my order is delayed?`
- run the memory demo with `My name is Maya.` followed by `What's my name?`
- confirm a different `X-Conversation-Id` does not know the name
- ask for the status of `ORD-1002`
- initiate a return for `ORD-1001`, confirm the workflow-started response, and then confirm the order status changes to `PREPARING_RETURN`
- try to return `ORD-1003`, confirm the workflow-started response, and then confirm the consumer rejects it while leaving the order unchanged
- create a high-priority support ticket for `ORD-1002` and confirm the workflow creates a ticket
- optionally inspect `CUSTOMER_ORDER` and `SUPPORT_TICKET` directly in Oracle
