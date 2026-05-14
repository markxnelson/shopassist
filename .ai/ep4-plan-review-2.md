# Episode 4 Plan Review — Round 2

All seven recommendations from round 1 have been incorporated. The plan is substantially better. This review covers what remains incorrect or incomplete, plus new findings from inspecting the actual Spring Boot 4.0.5 JMS and Jackson module jars.

---

## What Was Fixed (Round 1 → Round 2)

- UCP replaces HikariCP — now explicitly stated with `application.yml` additions.
- Bootstrap SQL — now includes privilege grants, queue creation, and ORA-24006 guard.
- JSON event envelope — now specified as a flat `WorkflowEvent` record with concrete field names.
- Consumer transaction strategy — now states `SESSION_TRANSACTED` + `@Transactional`.
- `ToolContext` API — now shows the exact `AssistantService` call site and tool method signature.
- System prompt — now includes the "relay workflow-started messages directly" addition.
- Test strategy — now specifies `InMemoryWorkflowEventPublisher`.

---

## Remaining Issues

### 1. JMS session transacted should be configured via `application.yml`, not a custom factory bean

The plan says to "add a small JMS config class that enables a `SESSION_TRANSACTED` listener container." Inspecting `spring-boot-jms:4.0.5` directly, Spring Boot 4.x provides this without any Java config. The auto-configured `DefaultJmsListenerContainerFactory` reads:

```
spring.jms.listener.session.transacted   (defaults to false)
spring.jms.listener.session.acknowledge-mode
```

The correct approach is to add to `application.yml`:

```yaml
spring:
  jms:
    listener:
      session:
        transacted: true
    pub-sub-domain: false
```

`pub-sub-domain: false` is the default (point-to-point queue, not topic) but is worth stating explicitly since this is a `TxEventQ` queue, not a topic. A separate config class is unnecessary and adds code that Boot already handles. The plan should update the implementation notes to use `application.yml` properties rather than a config bean for this.

---

### 2. `Instant` in `WorkflowEvent` will serialize as a timestamp array by default — needs explicit config

Jackson 3.x (used by Spring Boot 4.x) defaults `WRITE_DATES_AS_TIMESTAMPS=true`, so an `Instant` field in the `WorkflowEvent` record will serialize as `[seconds, nanos]` rather than the ISO-8601 string shown in the plan's example JSON. The consumer's `ObjectMapper` would also need to match.

The plan shows:
```json
"occurredAt": "2026-05-13T10:01:00Z"
```

This is only correct if dates-as-timestamps is disabled. Two options:

**Option A (recommended):** Add to `application.yml` — this affects the shared auto-configured `ObjectMapper`, so both the JMS publisher and any REST serialization agree:

```yaml
spring:
  jackson:
    serialization:
      write-dates-as-timestamps: false
```

**Option B:** Change `occurredAt` to `String` in the `WorkflowEvent` record and format it with `DateTimeFormatter.ISO_INSTANT` at publish time. Simpler but loses type safety.

Option A is cleaner since the app already uses Spring Boot's `ObjectMapper`. The plan should include this `application.yml` addition.

---

### 3. `GRANT EXECUTE ON DBMS_AQADM TO shopassist` is the wrong package — and unnecessary

`DBMS_AQADM` is the *administrator* package (create queues, drop queues, manage subscribers). The `shopassist` application user does not call any `DBMS_AQADM` procedures at runtime — the queue is created in the bootstrap by the DBA.

What the application user actually needs at runtime is `DBMS_AQ` (the enqueue/dequeue API). `AQ_USER_ROLE` already includes `EXECUTE ON DBMS_AQ`, so the explicit `GRANT EXECUTE ON DBMS_AQADM` in the bootstrap SQL is:
- Technically for the wrong package (admin vs. application)
- Redundant anyway because the queue-level ENQUEUE/DEQUEUE grants plus `AQ_USER_ROLE` cover everything the app needs

Remove the `GRANT EXECUTE ON DBMS_AQADM TO shopassist` line from the bootstrap SQL. The remaining grants (`AQ_USER_ROLE`, ENQUEUE privilege, DEQUEUE privilege) are sufficient.

---

### 4. Stale queue events need a concrete drain strategy, not just a note

The plan says "either purge `SHOPASSIST_WORKFLOW_TEQ` on startup in demo mode or explicitly document that stale unprocessed events can affect reset demo state." This is too vague for a developer to act on.

The correct approach for this demo: drain the queue inside `DataSeeder.run()` before seeding orders, using a `JmsTemplate` receive-no-wait loop:

```java
// Drain any stale workflow events before resetting demo data
Message msg;
while ((msg = jmsTemplate.receive(queueName)) != null) {
    logger.info("Drained stale workflow event from queue on startup");
}
```

This runs synchronously before the seeder resets ORD-1001 to `DELIVERED`, so no consumer can race the seeder. The plan should specify this pattern rather than leaving it as an open decision.

---

### 5. Flat `WorkflowEvent` record with nullable fields — add `@JsonInclude(NON_NULL)`

The flat record approach is correct for demo simplicity. However, without `@JsonInclude(NON_NULL)`, the JSON will include `"reason": null` for support ticket events and `"issue": null`, `"priority": null` for return events. This makes the log output noisy and the JSON harder to read in the demo.

Add to the record:

```java
@tools.jackson.annotation.JsonInclude(tools.jackson.annotation.JsonInclude.Include.NON_NULL)
public record WorkflowEvent(...) {}
```

Note: In Jackson 3.x the annotation is in the `tools.jackson.annotation` package (not `com.fasterxml.jackson.annotation`). The plan should call this out explicitly since the package change from 2.x to 3.x is a common trip-up.

---

### 6. `@EnableJms` is confirmed unnecessary — remove from plan entirely

Inspection of `spring-boot-jms:4.0.5` shows `JmsAnnotationDrivenConfiguration$EnableJmsConfiguration` is an inner configuration class within the JMS auto-configuration. Spring Boot 4.x enables JMS listener processing automatically when `spring-boot-starter-jms` is on the classpath. The plan's current wording ("try without `@EnableJms` first") is fine but the correct final answer is: do not add `@EnableJms` at all. The `@JmsListener` will be discovered by the auto-configuration's `EnableJmsConfiguration` without it.

---

## Minor Points

**`JmsTemplate` send pattern:** The plan says "Use `JmsTemplate.convertAndSend(...)` or `send(...)`". Commit to one. The most readable for a demo is `jmsTemplate.send(queueName, session -> session.createTextMessage(json))` since it makes the TextMessage construction explicit. `convertAndSend` with a String argument also works (Spring's `SimpleMessageConverter` creates a `TextMessage` from a String), but `send` with a lambda is clearer about what is happening.

**`connection-factory-class-name` correctness:** The plan specifies `oracle.jdbc.pool.OracleDataSource` as the UCP `connection-factory-class-name`. This is correct — it is the per-connection factory that UCP wraps. The pool wrapper itself is `oracle.ucp.jdbc.PoolDataSource` (the `spring.datasource.type`). These two work together as specified.

**`multiple_consumers => FALSE`:** Correct for a point-to-point queue with a single consumer. If the demo ever adds concurrent consumers or a second consumer for observability, this will need to change. Worth a note in assumptions.

---

## Summary of Changes Needed in the Plan

1. **Replace the custom JMS config class** with two `application.yml` properties: `spring.jms.listener.session.transacted: true` and `spring.jms.pub-sub-domain: false`.
2. **Add `spring.jackson.serialization.write-dates-as-timestamps: false`** to `application.yml`.
3. **Remove `GRANT EXECUTE ON DBMS_AQADM TO shopassist`** from the bootstrap SQL.
4. **Specify the `DataSeeder` queue-drain loop** as the concrete stale-event solution.
5. **Add `@JsonInclude(NON_NULL)` to `WorkflowEvent`** with the correct Jackson 3.x package name.
6. **Remove the `@EnableJms` caveat** — state definitively that it is not needed.

---

## Overall Assessment

The plan is now technically sound on all the high-priority items from round 1. The remaining issues are all concrete implementation details that a developer could hit during coding but that won't block getting started. Items 1 and 2 are the most likely to cause confusion without guidance; the others are smaller but worth capturing so they don't appear as surprises during the demo recording.
