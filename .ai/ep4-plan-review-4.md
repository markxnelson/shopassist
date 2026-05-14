# Episode 4 Plan Review — Round 4

All three round-3 issues have been addressed correctly. Two concrete issues remain, both straightforward to fix. One low-priority observation about startup ordering is included for awareness.

---

## What Was Fixed (Round 3 → Round 4)

- `spring.jms.template.receive-timeout: -1` added — drain loop no longer blocks indefinitely.
- `DataSeeder` constructor updated to accept `JmsTemplate` and `@Value("${app.workflow.queue-name}") String queueName`.
- Queue name qualification documented — `app.workflow.queue-name` is unqualified, bootstrap SQL is schema-qualified.

---

## Issue 1 — `DataSeederTest` will not compile

`DataSeederTest` constructs `DataSeeder` directly:

```java
DataSeeder dataSeeder = new DataSeeder(customerOrderRepository, vectorStore);
```

The plan adds `JmsTemplate` and `String queueName` to the `DataSeeder` constructor, so both existing test methods will break at compile time. The plan names `DataSeederTest` under tests to update but does not say what to add.

**Fix:** pass a mock `JmsTemplate` and a queue name string. Since the drain is the new behaviour, verify it:

```java
JmsTemplate jmsTemplate = mock(JmsTemplate.class);
// receive returns null immediately (empty queue) — mirrors production no-wait behaviour
when(jmsTemplate.receive("SHOPASSIST_WORKFLOW_TEQ")).thenReturn(null);

DataSeeder dataSeeder = new DataSeeder(
        customerOrderRepository, vectorStore, jmsTemplate, "SHOPASSIST_WORKFLOW_TEQ");
```

Add one assertion per test that `jmsTemplate.receive(...)` was called at least once, confirming the drain runs before seeding:

```java
verify(jmsTemplate, atLeastOnce()).receive("SHOPASSIST_WORKFLOW_TEQ");
```

The reset test can additionally stub `receive` to return one fake message on the first call and `null` on the second, proving the loop terminates after draining one event.

---

## Issue 2 — `app.workflow.queue-name` is absent from the `application.yml` code block

The plan's bullet points say "Add `app.workflow.queue-name=SHOPASSIST_WORKFLOW_TEQ`" but the `application.yml` code block only shows `spring.*` properties. The developer will need to remember to add it separately, which is easy to miss.

**Fix:** add it explicitly to the `application.yml` code block shown in the plan:

```yaml
app:
  workflow:
    queue-name: SHOPASSIST_WORKFLOW_TEQ
  assistant:
    system-prompt: ...
  rag:
    top-k: 3
  memory:
    max-messages: 100
```

---

## Low-Priority Observation — JMS listener starts before `DataSeeder.run()`

`AbstractJmsListeningContainer` implements `SmartLifecycle`, and `spring.jms.listener.auto-startup` defaults to `true`. This means the JMS listener starts during `context.refresh()`, before Spring Boot calls `ApplicationRunner.run()`. A stale return event in the queue will be dequeued by the listener immediately — before the drain runs.

In practice this is harmless for the demo. When the listener picks up a stale return event for ORD-1001, the order is still in `PREPARING_RETURN` from the previous demo run. The consumer's business rule check ("return already initiated") rejects it without touching the database. The drain then runs, finds nothing, and the seeder resets ORD-1001 to `DELIVERED`. The demo state is clean.

The edge case where this could cause trouble — listener processes the stale event after the seeder has reset ORD-1001 to `DELIVERED` — would require the listener's JPA transaction to commit in the narrow window between seeder reset and drain completion. For a local Docker demo this window is effectively zero and the risk is negligible.

If you want to eliminate the race entirely: add `spring.jms.listener.auto-startup: false` to `application.yml` and call `JmsListenerEndpointRegistry.start()` at the end of `DataSeeder.run()`, after both drain and seed are complete. That is correct but adds a dependency on `JmsListenerEndpointRegistry` to `DataSeeder`, which is arguably worse coupling than leaving the race alone for a demo.

---

## Everything Else Is Correct

- Version `26.1.1` targeting Spring Boot 4.0.5: confirmed correct.
- UCP datasource config with `spring.datasource.type` and `oracleucp.*`: correct.
- `spring.jms.listener.session.transacted: true` via properties (no custom factory): correct.
- `spring.jms.pub-sub-domain: false`: correct.
- `spring.jms.template.receive-timeout: -1` (no-wait drain): correct.
- `spring.jackson.serialization.write-dates-as-timestamps: false`: correct.
- Bootstrap SQL — `AQ_USER_ROLE`, queue creation with `ORA-24006` guard, ENQUEUE/DEQUEUE grants: correct.
- `@JsonInclude(NON_NULL)` with `tools.jackson.annotation` package: correct.
- `@EnableJms` omitted: confirmed correct by `spring-boot-jms:4.0.5` inspection.
- Flat `WorkflowEvent` record with unqualified destination name: correct.
- `ToolContext` as last unannotated parameter, `.toolContext(Map.of(...))` at call site: correct.
- `SESSION_TRANSACTED` + `@Transactional` on consumer handler: correct.
- `InMemoryWorkflowEventPublisher` for tests: correct.
- System prompt addition: correct.
- `jmsTemplate.send(queueName, session -> session.createTextMessage(json))`: correct.

---

## Summary of Changes Needed

1. Update `DataSeederTest` to pass mock `JmsTemplate` and queue name to the constructor, and add drain verification.
2. Add `app.workflow.queue-name: SHOPASSIST_WORKFLOW_TEQ` to the `application.yml` code block in the plan.
