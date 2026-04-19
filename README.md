# ShopAssist

`shopassist` is a backend-only demo application for a short video series. This first installment is a stateless RAG customer-support assistant built with Spring Boot, Spring AI, Oracle Vector Store, and OpenAI.

It demonstrates:

- Oracle relational storage for seeded orders
- Oracle Vector Store similarity search for policy knowledge
- a stateless chat endpoint grounded by retrieved policy documents
- Spring Boot Docker Compose support for local Oracle startup
- actuator health and demo metadata endpoints for quick verification

## Demo scope

This version is intentionally narrow:

- no chat memory
- no conversation IDs
- no tool calling
- no frontend
- no hybrid search

The single default `application.yml` combines local Docker Compose settings and deterministic demo-oriented vector-store settings on purpose for this first video installment.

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
Because policy documents are embedded during startup, the application requires a valid OpenAI API key to finish booting successfully.
If `OPENAI_API_KEY` is missing, startup fails fast before the app finishes booting.
If the key is present but invalid, the app may still reach Oracle successfully and then fail later when generating embeddings for the seeded policy documents.

## Running tests

The default test phase is offline and does not require a live OpenAI API call or a running Oracle container:

```bash
./mvnw clean test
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
In this demo it includes fields such as `demo`, `mode`, `chatProvider`, `chatModel`, `embeddingModel`, `vectorStore`, `vectorIndexType`, `vectorDistanceType`, and `ragTopK`.

Orders:

```bash
curl http://localhost:8080/api/v1/orders
```

Debug vector search:

```bash
curl "http://localhost:8080/api/v1/debug/policies/search?q=refunds"
```

This endpoint is useful for validating Oracle vector-store retrieval separately from the chat model response.

Chat:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"How long do refunds take?"}'
```

The chat response shape is:

```json
{
  "answer": "Refunds are typically processed within 5 to 7 business days after the returned item is received and passes inspection.",
  "mode": "stateless-rag"
}
```

Additional acceptance-style chat examples:

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"What does POL-DAMAGE-01 say?"}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"What can I do if my order is delayed?"}'
```

If the AI provider rejects the request, the API returns a clean JSON error response:

- `502 Bad Gateway` for non-transient upstream failures such as an invalid API key
- `503 Service Unavailable` for transient upstream failures such as rate limiting or temporary provider issues

## Statelessness demo

This version does not remember prior requests.

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"My name is Maya."}'

curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"What'\''s my name?"}'
```

The assistant should not behave as if memory exists yet.

## Verification notes

The automated test suite includes:

- isolated Spring Boot context smoke coverage without Oracle or OpenAI
- Boot web smoke coverage for actuator health, actuator info, seeded orders, debug policy search, acceptance-style chat questions, and statelessness
- controller and service tests with mocks or stubs

Suggested manual verification once Docker and a valid `OPENAI_API_KEY` are available:

- start the app with `./mvnw spring-boot:run`
- confirm `GET /actuator/health` returns `UP`
- confirm `GET /api/v1/orders` returns the four seeded orders
- confirm `GET /api/v1/debug/policies/search?q=refund` returns refund-related policy documents
- ask `How long do refunds take?`
- ask `What does POL-DAMAGE-01 say?`
- ask `What can I do if my order is delayed?`
- run the statelessness demo with `My name is Maya.` followed by `What's my name?`
