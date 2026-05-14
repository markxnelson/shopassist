# Episode 4 Implementation Review

Reviewed against: `episode-4-implementation-plan.md` and the six plan review rounds.
Test result: **63 tests, 0 failures, BUILD SUCCESS**.

---

## Overall Assessment

The implementation is clean, well-structured, and follows the plan closely. The new workflow layer is isolated in a single `workflow/` package. All required behaviors are present. The Oracle bootstrap strategy is significantly better than what the plan described. Three issues need attention: one correctness bug in the Jackson annotation package, one dead dependency in `AgentTools`, and one minor placement of `@Transactional`.

---

## What Was Implemented Correctly

### Architecture and structure
- `WorkflowEventPublisher` interface + `JmsWorkflowEventPublisher` implementation cleanly separates the contract from the JMS transport. Package-private class visibility is correct — the interface is the public API.
- `WorkflowEventConsumer` receives `String json` directly, as specified. `SimpleMessageConverter` handles the `TextMessage` extraction automatically.
- `WorkflowEvent` flat record with `eventType` constants as static fields — a nice addition beyond the plan that eliminates magic strings at call sites.
- All three tools are correctly split: `lookupOrderStatus` stays synchronous, `initiateReturn` and `createSupportTicket` publish events and return "workflow started" messages without touching the database directly.
- `AgentTools` correctly uses `@Transactional(readOnly = true)` on both action tools — only the pre-publish existence check is a DB read; the actual write happens in the consumer.
- `conversationId` flows through `ToolContext` exactly as specified, with a safe fallback to `"unknown"`.
- `DataSeeder` drains the workflow queue before seeding orders, with `jakarta.jms.Message` imported correctly.
- Auto-configured Spring Boot `ObjectMapper` injected into both publisher and consumer — not `new ObjectMapper()`.
- System prompt updated with the "relay workflow-started messages directly" addition.
- `app.workflow.queue-name=SHOPASSIST_WORKFLOW_TEQ` (unqualified) in `application.yml`.

### Jackson configuration
The developer used `spring.jackson.datatype.datetime.write-dates-as-timestamps: false` rather than the plan's `spring.jackson.serialization.write-dates-as-timestamps: false`. This is actually better: it maps to `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS` which is the Jackson 3.x-native feature, whereas the plan's property maps to the legacy `SerializationFeature`. The consumer test confirms this with `JsonMapper.builder().disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)`.

### Oracle bootstrap — significantly better than the plan
The developer moved TxEventQ setup to `compose/oracle/start/01-ensure-txeventq.sql` (the `startdb.d` directory, which runs on every container start) rather than `initdb.d` (which runs only on first boot with a fresh volume). The `initdb.d/01-bootstrap.sql` now simply delegates:

```sql
@/container-entrypoint-startdb.d/01-ensure-txeventq.sql
```

This is a material improvement: TxEventQ objects and grants are guaranteed to exist regardless of whether the database volume is fresh or reused. The plan's approach would have left existing volumes without the queue on the first restart after the feature was added.

The script also adds:
- `GRANT EXECUTE ON SYS.DBMS_AQIN TO shopassist` — the internal AQ/JMS package Oracle uses for JMS consumer operations, beyond `AQ_USER_ROLE`
- Separate `BEGIN/EXCEPTION/END` blocks for CREATE and START with correct Oracle error codes: `-24001, -24006` for CREATE (queue or table already exists) and `-24210, -24211` for START (already started)
- A schema drift repair section that detects and corrects stale `CUSTOMER_ORDER` CHECK constraints — real-world DBA-quality work, not in the plan

### Tests
All plan-specified test scenarios are present and well-implemented:
- `JmsWorkflowEventPublisherTest` captures the `MessageCreator` lambda, invokes it against a mock Session, and verifies the JSON content including ISO-8601 `occurredAt` format and round-trip deserialization
- `WorkflowEventConsumerTest` covers return success, old order rejection, support ticket creation with normalized priority, unknown event type (no exception, no repository interaction), and malformed JSON
- `AgentToolsTest` uses `InMemoryWorkflowEventPublisher` directly (not mocked) and makes rich assertions on every event field
- `DataSeederTest` verifies the drain runs before seeding and the reset test stubs a stale message followed by null
- `InMemoryWorkflowEventPublisher.events()` returns `List.copyOf(events)` — correctly immutable

---

## Issues

### 1. `WorkflowEvent` uses the wrong Jackson annotation package — `@JsonInclude(NON_NULL)` is silently ignored

**File:** `src/main/java/com/example/shopassist/workflow/WorkflowEvent.java:3-8`

```java
import com.fasterxml.jackson.annotation.JsonInclude;   // ← Jackson 2.x package

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkflowEvent(...)
```

The plan explicitly specified `tools.jackson.annotation.JsonInclude` (Jackson 3.x package). The code uses `com.fasterxml.jackson.annotation.JsonInclude` (Jackson 2.x). The old jar is still on the classpath as a transitive dependency, so it compiles. But the Jackson 3.x `ObjectMapper` does not recognise the Jackson 2.x annotation, so `NON_NULL` is not applied.

The practical consequence is that null fields (`reason`, `issue`, `priority`) appear in the JSON for events where they are not relevant:

```json
{"eventType":"RETURN_REQUESTED","eventId":"...","occurredAt":"...","conversationId":"demo-1",
 "orderId":"ORD-1001","reason":"defective","issue":null,"priority":null}
```

The consumer deserializes this correctly regardless, so behaviour is not broken. But the JSON is noisier than intended and the plan's explicit note about using the Jackson 3.x package is not honoured.

**Fix:**

```java
import tools.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkflowEvent(...) { ... }
```

No other changes needed. The existing tests will continue to pass once this is corrected because the consumer handles null fields safely.

---

### 2. `SupportTicketRepository` is injected into `AgentTools` but never used

**File:** `src/main/java/com/example/shopassist/tools/AgentTools.java:29-51`

In EP3, `AgentTools.createSupportTicket()` saved the ticket directly via `supportTicketRepository`. In EP4, that write was moved to `WorkflowEventConsumer`. The `SupportTicketRepository` dependency was not removed from `AgentTools`.

The field is declared, assigned in both constructors, but called by zero methods. This is dead code that misleads readers into thinking the tool still writes tickets directly.

**Fix:** remove `SupportTicketRepository` from `AgentTools` and both its constructors. Update `AgentToolsTest` to stop passing `supportTicketRepository` (though at present the test already only uses `verifyNoInteractions(supportTicketRepository)` as a sanity check, so removing it cleans the test too).

---

### 3. `@Transactional` is on the `@JmsListener` entry point rather than the handler sub-methods

**File:** `src/main/java/com/example/shopassist/workflow/WorkflowEventConsumer.java:58-60`

```java
@JmsListener(destination = "${app.workflow.queue-name}")
@Transactional
public void onWorkflowEvent(String json) {
```

The plan specified "annotate consumer handler methods with `@Transactional` for JPA writes." The implementation puts it on the entry point instead. This works because the private handler methods (`handleReturnRequested`, `handleSupportTicketRequested`) are called within the same proxy invocation, so they participate in the same transaction.

The minor downside: a JPA transaction is opened for every incoming message, including messages that are discarded immediately (malformed JSON, unknown event type). For a demo this is harmless. For production the transaction should be on the methods that actually write.

**No action required for the demo.** Worth noting for a future episode.

---

## Minor Observations

**`@Transactional(readOnly = true)` on tool methods:** correct — the tools now only do read-only existence checks before publishing. No mutation happens in the tool layer.

**`WorkflowEvent` constants:** adding `RETURN_REQUESTED` and `SUPPORT_TICKET_REQUESTED` as static constants on the record (not in the plan) eliminates magic strings at call sites. Good addition.

**Consumer uses `case null, default`:** the switch expression handles a null `eventType` explicitly. This means a `WorkflowEvent` with `eventType=null` is caught rather than causing a `NullPointerException`. Correct.

**`savedTicket` null-check in `handleSupportTicketRequested`:** the code checks `savedTicket == null` before logging the ticket ID. `supportTicketRepository.save()` should never return null in production, but the check is defensive and harmless.

---

## Summary

| Area | Status |
|---|---|
| `WorkflowEventPublisher` interface + JMS impl | ✅ |
| `WorkflowEventConsumer` with `String json` listener | ✅ |
| Tool → publish → "workflow started" pattern | ✅ |
| Business rule re-validation in consumer | ✅ |
| Unknown/malformed event types: log and discard | ✅ |
| `ToolContext` for `conversationId` | ✅ |
| `DataSeeder` drain before seed | ✅ |
| `app.workflow.queue-name` unqualified | ✅ |
| `spring.jms.template.receive-timeout: -1` | ✅ |
| `spring.jms.listener.session.transacted: true` | ✅ |
| Jackson `DateTimeFeature` config (better than plan) | ✅ |
| `ObjectMapper` injected (not `new ObjectMapper()`) | ✅ |
| Oracle bootstrap — `startdb.d` approach (better than plan) | ✅ |
| System prompt updated | ✅ |
| All 63 tests pass | ✅ |
| `@JsonInclude(NON_NULL)` wrong Jackson package | ❌ fix needed |
| `SupportTicketRepository` dead dependency in `AgentTools` | ❌ remove |
| `@Transactional` on entry point vs handler methods | ⚠️ acceptable for demo |
