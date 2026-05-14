# Episode 4 Plan Review — Round 3

All six round-2 recommendations have been incorporated correctly. This review identifies one critical startup bug in the new drain logic and two smaller gaps.

---

## What Was Fixed (Round 2 → Round 3)

- Custom JMS config class replaced with `application.yml` properties.
- `spring.jackson.serialization.write-dates-as-timestamps: false` added.
- `GRANT EXECUTE ON DBMS_AQADM` removed; `AQ_USER_ROLE` plus queue-level grants retained.
- Drain loop added to `DataSeeder.run()` with concrete code.
- `@JsonInclude(NON_NULL)` with the correct Jackson 3.x package added to `WorkflowEvent`.
- `@EnableJms` definitively removed.
- `jmsTemplate.send(queueName, session -> session.createTextMessage(json))` committed to.

---

## Critical Issue

### The drain loop will freeze application startup

The plan shows:

```java
Message message;
while ((message = jmsTemplate.receive(queueName)) != null) {
    logger.info("Drained stale workflow event from {} on startup", queueName);
}
```

`JmsTemplate.receive(String)` blocks for `receiveTimeout` milliseconds waiting for a message. Inspecting Spring Framework 7.0.5 bytecode directly confirms: `JmsTemplate.receiveTimeout` is initialised to `0L`. Per Spring's own property documentation, `0` means **"no timeout — wait indefinitely"**. When the queue is empty, this call blocks forever and the application never finishes starting.

Note: `JmsTemplate.receiveNoWait()` does not exist in Spring Framework 7. The correct fix is configuration.

**Fix — add one property to `application.yml`:**

```yaml
spring:
  jms:
    template:
      receive-timeout: -1   # -1 = return immediately if no message (no-wait)
```

With `receive-timeout: -1`, `jmsTemplate.receive(queueName)` returns `null` immediately when the queue is empty, and the drain loop terminates correctly. Add this alongside the other `spring.jms.*` properties already in the plan.

---

## Medium Issue

### `DataSeeder` needs two new injected dependencies — not addressed

The drain loop uses `jmsTemplate` and `queueName`, but `DataSeeder` currently only depends on `CustomerOrderRepository` and `VectorStore`. The plan shows the drain code without specifying how `DataSeeder` receives these.

**Required additions to `DataSeeder`:**

```java
private final JmsTemplate jmsTemplate;
private final String queueName;

public DataSeeder(
        CustomerOrderRepository customerOrderRepository,
        VectorStore vectorStore,
        JmsTemplate jmsTemplate,
        @Value("${app.workflow.queue-name}") String queueName
) { ... }
```

The plan should state this explicitly. If adding JMS concerns to `DataSeeder` feels like the wrong coupling, an alternative is a separate `WorkflowQueueInitializer` component annotated `@Order(Ordered.HIGHEST_PRECEDENCE)` that implements `ApplicationRunner` and runs the drain before `DataSeeder` seeds orders. Either approach is fine for a demo; the plan should commit to one.

---

## Low Issue

### Queue name qualification — JMS destination vs bootstrap SQL

The bootstrap SQL creates the queue as `shopassist.SHOPASSIST_WORKFLOW_TEQ` (schema-qualified). The JMS destination name used in `jmsTemplate.send(queueName, ...)` and `@JmsListener(destination = "...")` must be the **unqualified** name: `SHOPASSIST_WORKFLOW_TEQ`. When the JMS connection authenticates as the `shopassist` user, Oracle AQ resolves unqualified destination names against that user's schema automatically.

The plan should state this explicitly so the developer sets:

```yaml
app:
  workflow:
    queue-name: SHOPASSIST_WORKFLOW_TEQ   # unqualified — schema resolved from connection user
```

If the developer sets `app.workflow.queue-name=shopassist.SHOPASSIST_WORKFLOW_TEQ` (matching the bootstrap SQL), the JMS send will fail with a destination-not-found error.

---

## Everything Else Is Correct

- Version (`26.1.1`): correct.
- UCP datasource config: correct.
- `spring.jms.listener.session.transacted: true`: correct.
- `spring.jms.pub-sub-domain: false`: correct.
- `spring.jackson.serialization.write-dates-as-timestamps: false`: correct.
- Bootstrap SQL: privileges, idempotency guard, queue creation — all correct.
- `@JsonInclude(NON_NULL)` with `tools.jackson.annotation`: correct.
- `@EnableJms` omission: confirmed correct by inspecting `JmsAnnotationDrivenConfiguration` in `spring-boot-jms:4.0.5`.
- `ToolContext` signature and call site: correct.
- `SESSION_TRANSACTED` + `@Transactional` consumer strategy: correct.
- `InMemoryWorkflowEventPublisher` for tests: correct.
- System prompt addition: correct.
- `jmsTemplate.send` with lambda: correct.

---

## Summary of Changes Needed

1. Add `spring.jms.template.receive-timeout: -1` to `application.yml`.
2. Add `JmsTemplate` and `@Value("${app.workflow.queue-name}") String queueName` to `DataSeeder` constructor (or move the drain to a separate component).
3. Add a note stating `app.workflow.queue-name` must be the unqualified name `SHOPASSIST_WORKFLOW_TEQ`.
