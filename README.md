# ShopAssist

`shopassist` is a backend-only demo application for a short video series. This first installment is a stateless RAG customer-support assistant built with Spring Boot, Spring AI, Oracle Vector Store, and OpenAI.

It demonstrates:

- Oracle relational storage for seeded orders
- Oracle Vector Store similarity search for policy knowledge
- a stateless chat endpoint grounded by retrieved policy documents
- Spring Boot Docker Compose support for local Oracle startup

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

## Running tests

The default test phase is offline and does not require a live OpenAI API call or a running Oracle container:

```bash
./mvnw clean test
```

## Example requests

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
