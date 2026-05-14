# Episode 4 Plan Review — Round 6

Both round-5 issues are fixed. Three concrete gaps remain: two interface/signature specifications that the developer must infer, and one injection dependency that is implied but not stated.

---

## What Was Fixed (Round 5 → Round 6)

- Unknown event type handling: "log an error at ERROR level and return without throwing" — specified correctly.
- `@JsonInclude` uses a proper import statement rather than an inline fully-qualified name.
- Consumer test updated to assert no exception propagates for unknown event types.

---

## Issue 1 — `WorkflowEventPublisher` interface is never defined

The plan describes a `WorkflowEventPublisher` gateway, the `InMemoryWorkflowEventPublisher` test implementation, and `AgentTools` calls that publish events — but the interface contract is never shown. The developer must guess the method signature that ties all three together.

Based on the plan's usage (building a `WorkflowEvent` record and sending it), the interface is:

```java
public interface WorkflowEventPublisher {
    void publish(WorkflowEvent event);
}
```

The plan should include this definition explicitly. Without it the developer has no single source of truth for what `AgentTools` calls, what `WorkflowEventPublisher` implements, and what `InMemoryWorkflowEventPublisher` stores.

---

## Issue 2 — `@JmsListener` method signature is not specified

The plan says to use `@JmsListener(destination = "${app.workflow.queue-name}")` but never shows the listener method parameter type. This matters because the wrong type causes a `MessageConversionException` at runtime.

Inspecting Spring Framework 7's `JmsTemplate` bytecode directly confirms it initialises with `new SimpleMessageConverter()`. `SimpleMessageConverter.fromMessage()` extracts the `String` from a `TextMessage`. This means the listener method can receive the JSON string directly:

```java
@JmsListener(destination = "${app.workflow.queue-name}")
public void onWorkflowEvent(String json) {
    // json is the full text content of the TextMessage
}
```

Taking `String json` is cleaner than `jakarta.jms.TextMessage` because it avoids a manual `message.getText()` call and matches how the publisher sends (a raw JSON string via `session.createTextMessage(json)`). The plan should show this signature.

---

## Issue 3 — `AgentTools` new `WorkflowEventPublisher` dependency not stated

The plan says `AgentTools` should "publish workflow events" but the current EP3 constructor only takes `CustomerOrderRepository`, `SupportTicketRepository`, and `Clock`. The plan does not explicitly say that `WorkflowEventPublisher` must be added to the `AgentTools` constructor.

This is implied but easy to miss during implementation — especially since `AgentToolsTest` will also need to be updated to provide a mock or in-memory `WorkflowEventPublisher`.

The plan should add: "Inject `WorkflowEventPublisher` into `AgentTools` alongside the existing repository and clock dependencies."

---

## Minor — `ObjectMapper` injection should be stated explicitly

Both `WorkflowEventPublisher` (for serialization) and `WorkflowEventConsumer` (for deserialization) need an `ObjectMapper`. The plan says to use `ObjectMapper` but does not say where it comes from. The developer might create `new ObjectMapper()` which ignores `write-dates-as-timestamps=false` and produces numeric timestamps instead of ISO-8601 strings.

The correct approach is to inject the auto-configured Spring Boot `ObjectMapper` bean:

```java
public WorkflowEventPublisher(JmsTemplate jmsTemplate, ObjectMapper objectMapper, ...) { ... }
public WorkflowEventConsumer(ObjectMapper objectMapper, ...) { ... }
```

Spring Boot's `JacksonAutoConfiguration` configures this bean with `write-dates-as-timestamps=false` from `application.yml`. Injecting it ensures serialization and deserialization use the same configuration.

Add one line to the Implementation Notes: "Inject the auto-configured Spring Boot `ObjectMapper` bean into both `WorkflowEventPublisher` and `WorkflowEventConsumer`; do not create `new ObjectMapper()`."

---

## Everything Else Is Correct

Version, UCP config, JMS properties, bootstrap SQL, event envelope, workflow behavior, transaction strategy, drain loop, `ToolContext` usage, system prompt, `InMemoryWorkflowEventPublisher` test pattern, `DataSeederTest` update — all correct and complete.

---

## Summary of Changes Needed

1. Add the `WorkflowEventPublisher` interface definition: `void publish(WorkflowEvent event)`.
2. Show the `@JmsListener` method signature as `public void onWorkflowEvent(String json)`.
3. State explicitly that `WorkflowEventPublisher` is added to the `AgentTools` constructor, and that `AgentToolsTest` must provide it.
4. Add one sentence: inject the auto-configured `ObjectMapper` bean into publisher and consumer; do not use `new ObjectMapper()`.
