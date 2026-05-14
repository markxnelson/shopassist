# Episode 4 Plan Review

Reviewed against: `ep4-requirements.md`, `episode-4-implementation-plan.md`, the existing EP3 codebase, and Maven Central metadata for the Oracle Spring Boot starters.

---

## Summary

The plan is well-scoped and correctly identifies the key moving parts. The overall approach — one queue, one publisher gateway, one consumer, minimal changes to `AgentTools` — is right for a demo episode. However, there are two high-priority technical blockers that will cause startup or runtime failures if left unaddressed, and several medium-priority gaps that will produce unexpected behaviour during development or the demo.

---

## Version Confirmation

The plan specifies `oracle-spring-boot-starter-aqjms:26.1.1`. This is confirmed correct. Maven Central shows `26.1.1` is the latest release, and its parent POM declares `spring-boot-starter-parent:4.0.5`, which exactly matches this project. No version change is needed.

---

## High Priority Issues

### 1. Switching to UCP requires explicit datasource configuration — Docker Compose auto-wiring will break

The AQ JMS starter pulls in `oracle-spring-boot-starter-ucp` which replaces HikariCP. This is the right decision — UCP is the correct pool for Oracle AQ/JMS, and it will also serve JPA and JDBC. However, the plan does not address the concrete consequence: Spring Boot's Docker Compose datasource auto-wiring is HikariCP-specific. When UCP is on the classpath, Spring Boot switches to UCP auto-configuration, which does not pick up the Docker Compose-discovered JDBC URL automatically.

The developer will hit a startup failure on first boot unless the datasource is also explicitly configured for UCP.

**Required additions to `application.yml`:**

```yaml
spring:
  datasource:
    type: oracle.ucp.jdbc.PoolDataSource
    driver-class-name: oracle.jdbc.OracleDriver
    # URL is still discovered from Docker Compose service connection,
    # but UCP needs explicit pool properties
    oracleucp:
      initial-pool-size: 2
      min-pool-size: 2
      max-pool-size: 10
      connection-factory-class-name: oracle.jdbc.pool.OracleDataSource
```

Note: Spring Boot 4.x with `oracle-spring-boot-starter-ucp:26.1.1` will attempt to auto-configure UCP. The Docker Compose datasource connection may still be discovered (Spring Boot's `OracleContainerConnectionDetailsFactory` populates `spring.datasource.url`), but the pool type must be explicit. Verify at first boot that the UCP datasource starts correctly before moving on to the JMS layer.

The JMS `ConnectionFactory` is then wired automatically by the AQ JMS starter against the UCP datasource. No separate `ConnectionFactory` bean is needed.

The plan's language — "add only the minimum config needed for a JMS ConnectionFactory; do not rewrite the app datasource layer" — is too vague. The developer needs to know that the datasource layer does change (HikariCP → UCP) and what the minimum required configuration looks like. The plan should include the `application.yml` additions above explicitly.

---

### 2. Oracle AQ privileges are missing from the bootstrap SQL

The `01-bootstrap.sql` currently contains only print statements. The plan says to create `SHOPASSIST_WORKFLOW_TEQ` in that file, but the `shopassist` user does not have the privileges required to call `DBMS_AQADM`. 

The init scripts in `compose/oracle/init` run as the container's privileged Oracle user (not as `shopassist`), so the bootstrap can and should handle queue creation and privilege grants there — but the plan does not specify what those grants are.

Minimum required in `01-bootstrap.sql` (run as DBA):

```sql
-- Grant AQ privileges to the app user
GRANT EXECUTE ON DBMS_AQADM TO shopassist;
GRANT AQ_USER_ROLE TO shopassist;

-- Create and start the queue as DBA (or have shopassist do it after granting CREATE QUEUE)
-- Option: do it here as DBA in the shopassist schema
BEGIN
    DBMS_AQADM.CREATE_TRANSACTIONAL_EVENT_QUEUE(
        queue_name         => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        multiple_consumers => FALSE
    );
    DBMS_AQADM.START_QUEUE(
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ'
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE = -24006 THEN NULL; -- ORA-24006: queue already exists
        ELSE RAISE;
        END IF;
END;
/

-- Grant the app user enqueue and dequeue rights
BEGIN
    DBMS_AQADM.GRANT_QUEUE_PRIVILEGE(
        privilege  => 'ENQUEUE',
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        grantee    => 'shopassist'
    );
    DBMS_AQADM.GRANT_QUEUE_PRIVILEGE(
        privilege  => 'DEQUEUE',
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        grantee    => 'shopassist'
    );
END;
/
```

Without this, the app will fail on startup with an ORA error when it tries to produce or consume from the queue. The plan must include the complete bootstrap SQL or at least specify each privilege required.

---

## Medium Priority Issues

### 3. JSON event envelope structure is unspecified

The plan says "use a single queue plus an event envelope field such as `eventType`" but does not define the actual JSON shape. The publisher and consumer must agree on this format exactly, and it affects how Jackson is configured (record types, field naming, etc.).

A concrete recommended structure:

```json
{
  "eventType": "RETURN_REQUESTED",
  "eventId": "uuid",
  "occurredAt": "2026-05-13T10:01:00Z",
  "conversationId": "demo-1",
  "orderId": "ORD-1001",
  "reason": "product was defective"
}
```

And for support tickets:

```json
{
  "eventType": "SUPPORT_TICKET_REQUESTED",
  "eventId": "uuid",
  "occurredAt": "2026-05-13T10:01:00Z",
  "conversationId": "demo-1",
  "orderId": "ORD-1002",
  "issue": "shipping is stuck",
  "priority": "HIGH"
}
```

Specify: should these be two separate record types that share a common interface, or one flat envelope with nullable fields? For the demo, a flat envelope record is simpler. But the consumer dispatch logic needs to branch on `eventType`, so the plan should commit to one approach. Recommended: a sealed interface `WorkflowEvent` with two record implementations, serialized with Jackson using `@JsonTypeInfo` on `eventType`. Then the consumer deserializes the outer envelope to get `eventType` and then fully deserializes to the right record.

### 4. Consumer transaction strategy is not specified

When the `@JmsListener` consumer receives an event and the subsequent `customerOrderRepository.save()` fails, the outcome depends entirely on the transaction configuration:

- **`SESSION_TRANSACTED` (recommended):** The JMS message is only acknowledged after the `save()` commits. If the save fails, the JMS session rolls back and the message is redelivered. This is the safe choice for a demo showing durable workflows.
- **Auto-ack (default):** The JMS message is acknowledged as soon as it is received. If the save then fails, the message is lost.

The plan says "transacted listener container" for the `@EnableJms` config but does not specify whether that covers the database side too. For `SESSION_TRANSACTED` to protect the JPA write, the listener method should also be `@Transactional`. The plan should explicitly state: use `SESSION_TRANSACTED` on the JMS listener container factory, and annotate the consumer handler methods with `@Transactional`.

Note: full XA (two-phase commit between JMS and JPA) is not needed for this demo and would significantly increase complexity. `SESSION_TRANSACTED` on JMS plus `@Transactional` on JPA is "at-least-once" delivery, which is sufficient.

### 5. ToolContext API should be specified precisely for Spring AI 2.0.0-M4

The plan says "pass `conversationId` to tools via Spring AI tool context from `AssistantService`" but does not show the exact API. In Spring AI 2.0.0-M4, the call site in `AssistantService` should be:

```java
chatClient.prompt()
    .user(message)
    .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
    .toolContext(Map.of("conversationId", conversationId))
    .call()
    .chatClientResponse();
```

And the tool method signature should be:

```java
@Tool(description = "...")
public String initiateReturn(String orderId, String reason, ToolContext toolContext) {
    String conversationId = (String) toolContext.getContext().get("conversationId");
    ...
}
```

`ToolContext` must appear as the last parameter and must not be annotated with `@ToolParam` — Spring AI injects it automatically and does not expose it to the model. The plan should include this specific signature change, because it is non-obvious and easy to get wrong.

### 6. System prompt needs updating

The current system prompt says "Treat tool results as the source of truth for business actions and explain validation failures clearly." This is correct for EP3 where the tool completed the action inline. For EP4, the tool returns "workflow started" messages, so the system prompt should reinforce that these workflow acknowledgements are also authoritative and that the model should relay them directly rather than elaborating on what "workflow started" means.

Suggested addition to the system prompt:

```
When a tool returns a workflow-started message, relay it directly to the user.
Do not imply the action has already completed. Do not invent a workflow status.
```

---

## Low Priority / Nice to Have

### 7. Test strategy for JMS needs more specificity

The plan says "mock/no-op `WorkflowEventPublisher`". The cleaner approach, consistent with how EP3 handles in-test repositories, is a `TestConfiguration` that provides an `InMemoryWorkflowEventPublisher` implementing the same `WorkflowEventPublisher` interface — one that stores published events in a list for assertion. This makes `AgentToolsTest` assertions straightforward:

```java
assertThat(testPublisher.publishedReturnEvents())
    .extracting(ReturnRequestedEvent::orderId)
    .containsExactly("ORD-1001");
```

This is more testable than a Mockito mock and avoids any JMS infrastructure in the default test phase.

### 8. `@EnableJms` may not be needed

Spring Boot 4.x with `spring-boot-starter-jms` (pulled transitively by the AQ JMS starter) provides JMS auto-configuration including listener container setup. `@EnableJms` is only required if auto-configuration is explicitly disabled or if the app does not use Spring Boot. The plan should note: try without `@EnableJms` first; add it only if the listener is not discovered.

### 9. Stale events from previous demo runs

On app restart, the seeder resets ORD-1001 back to `DELIVERED`. If a `ReturnRequestedEvent` from a prior run is still sitting in the TxEventQ (e.g., from a crashed consumer), the consumer will process it after the seeder reset and flip ORD-1001 back to `PREPARING_RETURN`. This makes the "repeated recording" scenario non-deterministic. The plan should note this risk and suggest either purging the queue on startup (simple for a demo) or logging a warning when the consumer processes an event whose conversation ID is stale.

### 10. Queue creation idempotency

The plan says "keep the queue bootstrap idempotent by checking Oracle metadata or handling 'already exists' errors". The concrete mechanism is handling `ORA-24006` in the exception block, as shown in issue #2 above. The plan should spell this out since the `WHEN OTHERS THEN IF SQLCODE = -24006` pattern is not obvious to developers unfamiliar with Oracle AQ.

---

## What the Plan Gets Right

- Correct version (`26.1.1` targets Spring Boot 4.0.5 exactly).
- Correct choice of a single queue with an `eventType` envelope — avoids over-engineering.
- Correct that `lookupOrderStatus` stays synchronous — keeps the demo focused.
- Correct that the consumer re-validates business rules rather than trusting the event — this is the key message of the episode.
- Correct that `conversationId` goes via tool context, not as a model-visible parameter.
- Correct scope: no microservices, no saga framework, no dead-letter queue deep dive.
- Good logging requirements — listing start/publish/receive/success/rejection makes the async nature visible in the demo.
- Good test scope: publisher, consumer, and non-regression paths are all named.

---

## Recommended Changes to the Plan

1. **State explicitly that the datasource switches from HikariCP to UCP**, and include the required `application.yml` additions (`spring.datasource.type`, `driver-class-name`, `oracleucp.*`). Remove the vague "add only minimum config needed" wording.
2. **Add the complete `01-bootstrap.sql` additions** including privilege grants, queue creation, and the `ORA-24006` idempotency guard.
3. **Specify the JSON event envelope structure** — flat fields, field names, `eventType` values.
4. **Specify `SESSION_TRANSACTED` + `@Transactional` as the consumer transaction strategy.**
5. **Include the exact `ToolContext` parameter in the `AgentTools` method signatures.**
6. **Add a system prompt update** for "workflow started" language.
7. **Describe the in-memory test publisher** in the test section rather than just "mock/no-op".
