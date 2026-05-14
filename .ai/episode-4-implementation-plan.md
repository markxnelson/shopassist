# Episode 4 TxEventQ Workflow Implementation Plan

## Summary

Extend the Episode 3 app so action-oriented tools start Oracle TxEventQ-backed workflows instead of completing database mutations inline. Keep the same `POST /api/v1/agent/chat` endpoint, memory advisor, RAG advisor, order lookup behavior, and single Spring Boot application.

Use Oracle TxEventQ through Spring JMS/AQ JMS. The tool publishes a compact event message to an Oracle database queue, returns a "workflow started" message, and a JMS consumer completes the Oracle state change asynchronously.

## Key Changes

- Add Oracle AQ/JMS support with `com.oracle.database.spring:oracle-spring-boot-starter-aqjms:26.1.1`; keep existing OpenAI, vector-store, JDBC memory, and JPA dependencies unchanged.
- Switch the application datasource pool to Oracle UCP, which the AQ/JMS starter brings in and uses for the JMS `ConnectionFactory`; add explicit `spring.datasource.type`, `driver-class-name`, and `oracleucp.*` pool settings.
- Configure JMS listener transactions through Spring Boot properties; do not add a custom listener factory or `@EnableJms`.
- Create one Oracle TxEventQ queue named `shopassist.SHOPASSIST_WORKFLOW_TEQ` during container bootstrap with `DBMS_AQADM.CREATE_TRANSACTIONAL_EVENT_QUEUE`, including all AQ privileges and an `ORA-24006` idempotency guard.
- Add event records using one flat JSON envelope type with explicit `eventType` values: `RETURN_REQUESTED` and `SUPPORT_TICKET_REQUESTED`.
- Add a `WorkflowEventPublisher` interface plus JMS implementation that serializes events to JSON and sends them to `SHOPASSIST_WORKFLOW_TEQ`.
- Add a `WorkflowEventConsumer` with one transacted JMS listener that deserializes the event envelope and dispatches to return or ticket handlers inside JPA transactions.
- Update `AgentTools`: keep `lookupOrderStatus` synchronous; change `initiateReturn` and `createSupportTicket` to validate structural input, publish workflow events, and return "workflow started" messages.
- Pass `conversationId` to tools via Spring AI `ToolContext` from `AssistantService`; do not expose it to the model or change the public chat request/response shape.
- Update the system prompt so workflow-started tool results are relayed directly and the assistant does not imply asynchronous actions have already completed.

## TxEventQ And Datasource Configuration

- Add Maven dependency:

```xml
<dependency>
    <groupId>com.oracle.database.spring</groupId>
    <artifactId>oracle-spring-boot-starter-aqjms</artifactId>
    <version>26.1.1</version>
</dependency>
```

- Add explicit UCP datasource configuration in `application.yml`:

```yaml
spring:
  jackson:
    datatype:
      datetime:
        write-dates-as-timestamps: false
  datasource:
    type: oracle.ucp.jdbc.PoolDataSource
    driver-class-name: oracle.jdbc.OracleDriver
    oracleucp:
      initial-pool-size: 2
      min-pool-size: 2
      max-pool-size: 10
      connection-factory-class-name: oracle.jdbc.pool.OracleDataSource
  jms:
    pub-sub-domain: false
    template:
      receive-timeout: -1
    listener:
      session:
        transacted: true

app:
  workflow:
    queue-name: SHOPASSIST_WORKFLOW_TEQ
  assistant:
    system-prompt: >
      ...
  rag:
    top-k: 3
  memory:
    max-messages: 100
```

- Keep Spring Boot Docker Compose service-connection discovery for the Oracle JDBC URL, but verify first boot after adding UCP because the pool implementation changes from HikariCP to UCP.
- Let the Oracle AQ/JMS starter auto-create the JMS `ConnectionFactory` from the UCP datasource; do not add a separate `ConnectionFactory` bean unless startup proves it is necessary.
- Let Spring Boot 4 auto-discover `@JmsListener`; do not add `@EnableJms`.
- `spring.jms.listener.session.transacted=true` makes JMS acknowledgement wait for listener completion; `spring.jms.pub-sub-domain=false` makes the destination a point-to-point queue.
- `spring.jms.template.receive-timeout=-1` makes `JmsTemplate.receive(queueName)` return immediately when the queue is empty; without this, the startup drain loop can block forever.
- `spring.jackson.datatype.datetime.write-dates-as-timestamps=false` ensures `Instant occurredAt` serializes as ISO-8601 text in logs/messages instead of a timestamp array.
- Add `app.workflow.queue-name=SHOPASSIST_WORKFLOW_TEQ`; this must be the unqualified JMS destination name because the JMS connection authenticates as `shopassist` and resolves the queue in that schema.

## Oracle Bootstrap SQL

Keep the first-boot init hook thin and run the idempotent every-start TxEventQ repair script from both hook paths. Mount `compose/oracle/start` to `/container-entrypoint-startdb.d` in `compose.yaml`.

`compose/oracle/init/01-bootstrap.sql`:

```sql
PROMPT ShopAssist Oracle bootstrap initialized.
PROMPT Application schema creation is handled through APP_USER and APP_USER_PASSWORD.
PROMPT Reusing the every-start TxEventQ bootstrap so fresh and existing volumes behave the same way.

@/container-entrypoint-startdb.d/01-ensure-txeventq.sql
```

`compose/oracle/start/01-ensure-txeventq.sql`:

```sql
PROMPT Ensuring ShopAssist TxEventQ objects and privileges.

ALTER SESSION SET CONTAINER=FREEPDB1;

GRANT AQ_USER_ROLE TO shopassist;
GRANT EXECUTE ON SYS.DBMS_AQIN TO shopassist;

BEGIN
    DBMS_AQADM.CREATE_TRANSACTIONAL_EVENT_QUEUE(
        queue_name         => 'shopassist.SHOPASSIST_WORKFLOW_TEQ',
        multiple_consumers => FALSE
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE IN (-24001, -24006) THEN
            NULL;
        ELSE
            RAISE;
        END IF;
END;
/

BEGIN
    DBMS_AQADM.START_QUEUE(
        queue_name => 'shopassist.SHOPASSIST_WORKFLOW_TEQ'
    );
EXCEPTION
    WHEN OTHERS THEN
        IF SQLCODE IN (-24210, -24211) THEN
            NULL;
        ELSE
            RAISE;
        END IF;
END;
/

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

- Keep this bootstrap idempotent with `SQLCODE IN (-24001, -24006)` for an existing queue/table and `SQLCODE IN (-24210, -24211)` for an already-started queue.
- `shopassist` does not need direct `DBMS_AQADM` execute grants at runtime because it does not administer queues; it needs `AQ_USER_ROLE`, direct `EXECUTE` on `DBMS_AQIN` for the AQ/JMS connection path, and queue-level `ENQUEUE` and `DEQUEUE`.
- The every-start script should also repair reused-volume schema drift by replacing stale generated `CUSTOMER_ORDER.STATUS` check constraints that do not include `PREPARING_RETURN` with a stable `CK_CUSTOMER_ORDER_STATUS` constraint.
- For deterministic local demos, drain stale workflow messages before `DataSeeder` resets the demo orders.

## Event Envelope

Use one flat event record for transport:

```java
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkflowEvent(
        String eventType,
        UUID eventId,
        Instant occurredAt,
        String conversationId,
        String orderId,
        String reason,
        String issue,
        String priority
) {
}
```

Return event JSON:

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

Support ticket event JSON:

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

- Dispatch only on `eventType`; log and discard unknown, missing, or malformed event types.
- Use Jackson `ObjectMapper` for all serialization and deserialization.
- Use `com.fasterxml.jackson.annotation.JsonInclude`; Spring Boot 4/Jackson 3 still resolves Jackson annotations from the compatibility annotation artifact on this classpath.

Define the publisher contract explicitly so `AgentTools`, the JMS implementation, and the in-memory test implementation all share the same API:

```java
public interface WorkflowEventPublisher {
    void publish(WorkflowEvent event);
}
```

## Workflow Behavior

- Return workflow:
  - Tool validates order ID and reason are present, optionally verifies the order exists for fast user feedback, publishes a `WorkflowEvent` with `eventType=RETURN_REQUESTED`, and returns `Return workflow started for order ORD-1001.`
  - Consumer re-validates business rules: order exists, status is `DELIVERED`, within 30-day return window using `purchaseDate`, and not already `PREPARING_RETURN`.
  - Consumer updates status to `PREPARING_RETURN` only on success; on failure it logs the rejection and leaves the order unchanged.
- Support-ticket workflow:
  - Tool validates order ID and issue are present, defaults priority to `NORMAL`, optionally verifies the order exists, publishes a `WorkflowEvent` with `eventType=SUPPORT_TICKET_REQUESTED`, and returns `Support ticket workflow started for order ORD-1002.`
  - Consumer verifies the order exists, inserts `SUPPORT_TICKET` with `OPEN` status, requested issue, normalized priority, and `createdAt`.
- Order lookup stays read-only and synchronous.
- Keep `ChatResponse.mode` as `stateful-rag`.

## Implementation Notes

- Use `jmsTemplate.send(queueName, session -> session.createTextMessage(json))` in the publisher so the demo code makes the Oracle-backed text message explicit.
- Inject the auto-configured Spring Boot `ObjectMapper` bean into both the JMS `WorkflowEventPublisher` implementation and `WorkflowEventConsumer`; do not create `new ObjectMapper()` because that bypasses `spring.jackson.datatype.datetime.write-dates-as-timestamps=false`.
- Use `@JmsListener(destination = "${app.workflow.queue-name}")` in the consumer, and let the listener receive the JSON text directly:

```java
@JmsListener(destination = "${app.workflow.queue-name}")
public void onWorkflowEvent(String json) {
    ...
}
```

- Configure JMS `SESSION_TRANSACTED` with `spring.jms.listener.session.transacted=true`; annotate consumer handler methods with `@Transactional` for JPA writes.
- Do not introduce XA/two-phase commit for this episode. JMS `SESSION_TRANSACTED` plus JPA `@Transactional` gives at-least-once delivery, which is enough for the demo.
- Add idempotency guards at the consumer level: return handling is naturally idempotent because `PREPARING_RETURN` is rejected/skipped; support tickets may create one row per accepted workflow request, which is acceptable for the demo unless the same event is redelivered after a failure.
- For unknown or malformed event types, log an error at `ERROR` level and return without throwing. Throwing from a `SESSION_TRANSACTED` listener rolls back the JMS session and causes infinite redelivery when no dead-letter queue is configured.
- Log workflow start, event publish, event receive, workflow success, workflow rejection, and state update. Do not log secrets or full chat transcripts.
- Drain stale workflow events before resetting seeded demo orders in `DataSeeder.run()`:

```java
private final JmsTemplate jmsTemplate;
private final String queueName;

public DataSeeder(
        CustomerOrderRepository customerOrderRepository,
        VectorStore vectorStore,
        JmsTemplate jmsTemplate,
        @Value("${app.workflow.queue-name}") String queueName
) {
    ...
}

Message message;
while ((message = jmsTemplate.receive(queueName)) != null) {
    logger.info("Drained stale workflow event from {} on startup", queueName);
}
```

- Run the drain before saving seeded orders so a stale return event cannot race the demo reset and flip `ORD-1001` back to `PREPARING_RETURN`.
- Keep `queueName` unqualified (`SHOPASSIST_WORKFLOW_TEQ`) in application code and configuration; only the bootstrap SQL should use the schema-qualified `shopassist.SHOPASSIST_WORKFLOW_TEQ` name.
- Leave `spring.jms.listener.auto-startup` at its default for the demo. A stale message may be consumed before `DataSeeder.run()`, but the consumer's idempotency checks should reject already-started return events, and the seeder still resets demo orders. Avoid adding `JmsListenerEndpointRegistry` coupling to `DataSeeder` unless this becomes a real startup race in manual testing.
- Use Spring AI `ToolContext` exactly as follows in `AssistantService`:

```java
chatClient.prompt()
        .user(message)
        .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
        .toolContext(Map.of("conversationId", conversationId))
        .call()
        .chatClientResponse();
```

- Add `ToolContext` as the last unannotated tool parameter:

```java
public String initiateReturn(String orderId, String reason, ToolContext toolContext)
public String createSupportTicket(String orderId, String issue, String priority, ToolContext toolContext)
```

- Inject `WorkflowEventPublisher` into `AgentTools` alongside the existing `CustomerOrderRepository`, `SupportTicketRepository`, and `Clock` dependencies. `AgentToolsTest` should provide a mock or in-memory publisher when constructing `AgentTools`.
- Extract `conversationId` from `toolContext.getContext().get("conversationId")`; fall back to `"unknown"` only for defensive robustness.
- Update the system prompt with: `When a tool returns a workflow-started message, relay it directly to the user. Do not imply the action has already completed. Do not invent a workflow status.`

## Tests

- Update `AgentToolsTest`:
  - construct `AgentTools` with a mock or in-memory `WorkflowEventPublisher` in addition to the existing repository and clock dependencies.
  - lookup tests stay synchronous.
  - return tool publishes a `RETURN_REQUESTED` workflow event, returns workflow-started text, and does not save the order.
  - ticket tool publishes a `SUPPORT_TICKET_REQUESTED` workflow event, returns workflow-started text, and does not save a ticket.
  - blank order/reason/issue validation still fails before publishing.
- Add `WorkflowEventPublisherTest` for JSON envelope creation and JMS destination usage.
- Add `WorkflowEventConsumerTest` covering:
  - return event success updates order status.
  - old/ineligible return logs/rejects and does not save.
  - support-ticket event creates a ticket with normalized priority and `OPEN` status.
  - malformed/unknown event type logs visibly, returns without propagating an exception, and does not touch repositories.
- Update `AssistantServiceTest` to verify the conversation ID is passed to both memory advisor and tool context.
- Update `DataSeederTest` for the new constructor and drain behavior:
  - Create a mock `JmsTemplate`, stub `receive("SHOPASSIST_WORKFLOW_TEQ")` to return `null` in the empty-queue case, and construct `DataSeeder` with `customerOrderRepository`, `vectorStore`, `jmsTemplate`, and `"SHOPASSIST_WORKFLOW_TEQ"`.
  - Verify each test calls `jmsTemplate.receive("SHOPASSIST_WORKFLOW_TEQ")` at least once.
  - In the reset test, optionally stub `receive(...)` to return one mock `Message` and then `null` so the test proves the drain loop terminates after removing a stale event.

```java
JmsTemplate jmsTemplate = mock(JmsTemplate.class);
when(jmsTemplate.receive("SHOPASSIST_WORKFLOW_TEQ")).thenReturn(null);

DataSeeder dataSeeder = new DataSeeder(
        customerOrderRepository, vectorStore, jmsTemplate, "SHOPASSIST_WORKFLOW_TEQ");

dataSeeder.run(new DefaultApplicationArguments(new String[0]));

verify(jmsTemplate, atLeastOnce()).receive("SHOPASSIST_WORKFLOW_TEQ");
```

- Add an `InMemoryWorkflowEventPublisher` in test support that implements the same publisher interface and stores published events in a list for assertions; do not use JMS infrastructure in the default test phase.
- Update smoke test support to use the in-memory publisher so no Oracle queue is required for default tests.
- Run `./mvnw clean test`; the default test phase must not require Oracle, Docker, TxEventQ, or OpenAI.

## Manual Demo Verification

- Start the app with Docker and `OPENAI_API_KEY`.
- Confirm `GET /actuator/health`, `GET /api/v1/orders`, RAG examples, and memory examples still work.
- Ask `What is the status of order ORD-1002?`; response should remain immediate and read-only.
- Ask `Initiate a return for ORD-1001 because the product was defective.`; response should say the return workflow started.
- Watch logs for event publish, event receive, and return workflow success; verify `CUSTOMER_ORDER` later shows `ORD-1001` as `PREPARING_RETURN`.
- Ask `Initiate a return for ORD-1003 because the product was defective.`; response should say workflow started, then logs should show consumer rejection and `ORD-1003` should remain `DELIVERED`.
- Ask `Create a high-priority support ticket for ORD-1002 because shipping is stuck.`; response should say the support ticket workflow started, logs should show ticket creation, and `SUPPORT_TICKET` should contain the new row.

## Assumptions

- Episode 4 intentionally uses Oracle TxEventQ as the event transport, not an in-process Spring event bus.
- One point-to-point TxEventQ queue is enough for the demo; event type in the JSON envelope determines the handler. `multiple_consumers => FALSE` is intentional for the single workflow consumer.
- `purchaseDate` remains the return-window anchor.
- No new public endpoints are added.
- No retries, dead-letter queue walkthrough, outbox table, workflow engine, or multi-service split is added in this episode.
