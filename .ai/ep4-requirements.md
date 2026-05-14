# Episode 4 Requirements
## Add Event-Driven Workflows to the Existing ShopAssist App

Repo: https://github.com/markxnelson/shopassist

## Goal

Extend the existing Episode 3 application with the smallest possible change so that AI-triggered business actions become **event-driven workflows** instead of fully synchronous request/response actions.

The application already has:
- grounded RAG answers
- persistent chat memory
- tool calling
- Oracle-backed relational data
- Oracle Vector Store retrieval

Episode 4 should add only the missing workflow layer:

> when the assistant initiates a real business action, the backend should publish an event and a workflow consumer should complete the work asynchronously.

The app should still use the same `/api/v1/agent/chat` endpoint and the same overall single-app architecture.

---

## Guiding principle

Make the smallest practical change.

Do **not** rewrite the app.
Do **not** split this into multiple services.
Do **not** introduce a frontend.
Do **not** add complex distributed workflow infrastructure.
Do **not** redesign the memory or RAG layers.

Keep the same app, same style, same endpoint, same Oracle backend.

The only new capability should be:

- the assistant can start workflows
- workflows are represented as events
- a workflow consumer completes the actual backend work
- order and ticket changes are eventually persisted in Oracle

---

## What Episode 4 should demonstrate

The assistant should still be able to:

1. look up order status
2. initiate a return
3. create a support ticket

But for the action-oriented operations, the behavior should now be workflow-driven:

- the assistant initiates the workflow
- the backend publishes an event
- a workflow consumer processes the event
- Oracle state changes after processing

---

## What must stay the same

Do not break or replace:

- `POST /api/v1/agent/chat`
- chat memory from Episode 2
- RAG / Oracle Vector Store retrieval from Episode 1
- existing order data model
- existing support ticket functionality from Episode 3
- the overall single Spring Boot application

---

## Non-goals

Do not add:

- a second microservice
- Kubernetes
- a general-purpose workflow engine
- a saga framework
- retries/dead-letter queue deep dives
- streaming UI
- external APIs
- payment handling
- approvals
- notifications
- observability dashboards
- large-scale refactoring

This episode is about **workflow handoff**, not about building a full enterprise workflow platform.

---

## Desired user-facing behavior

The chatbot should respond naturally to prompts like:

- “Initiate a return for ORD-1001 because the product was defective.”
- “Create a high-priority support ticket for ORD-1002 because shipping is stuck.”

But now the assistant response should make it clear that the workflow has been started rather than implying everything has already completed inline.

### Required UX difference
The assistant should say something like:
- “Return workflow started for ORD-1001.”
- “Support ticket workflow started for ORD-1002.”

Then the actual backend work should complete asynchronously in the workflow consumer.

---

## Core design requirement

The model should **not** directly orchestrate backend state changes.

The model may:
- decide that a tool should be used
- request a workflow start

The application must:
- publish an event
- process the event asynchronously
- apply the database changes in the consumer
- enforce business rules in backend code

This is the key message of the episode.

---

# Required implementation changes

## 1) Add a workflow event abstraction

Introduce a small event layer between the tool methods and the actual database mutation.

Recommended shape:
- one event publisher interface
- one consumer/handler layer
- one event payload type per workflow

Keep this very small and focused.

### Recommended events
- `ReturnRequestedEvent`
- `SupportTicketRequestedEvent`

### Recommended event fields
Use only what the workflow needs:
- `eventId`
- `occurredAt`
- `conversationId`
- `orderId`
- `reason` or `issue`
- `priority` if needed

Keep the payload transport-friendly and compact.

---

## 2) Keep order lookup synchronous

The order lookup tool should remain read-only and synchronous.

No event needed for:
- `lookupOrderStatus`

This is important because it keeps the episode focused on workflows only where they matter.

---

## 3) Convert return initiation to workflow-driven behavior

The current return tool should no longer do all the work inline.

### New behavior
When the assistant requests a return:
1. validate enough data to know the request is structurally valid
2. publish a `ReturnRequestedEvent`
3. return a message to the user that the workflow has started
4. let the consumer perform the actual state transition later

### Consumer responsibilities
The workflow consumer should:
- validate the business rule again
- update the order state only if the order is actually eligible
- skip or reject the update if the business rule fails
- log the outcome clearly

### Important
Do not let the model decide whether a return is eligible.
The backend must still enforce the rule.

---

## 4) Convert support ticket creation to workflow-driven behavior

The support ticket tool should also become event-driven.

### New behavior
When the assistant requests a support ticket:
1. publish a `SupportTicketRequestedEvent`
2. return a message to the user that the workflow has started
3. let the consumer create the ticket asynchronously

### Consumer responsibilities
The workflow consumer should:
- create the `SUPPORT_TICKET` row
- set the appropriate initial ticket status
- persist the requested priority and issue
- log the result

---

## 5) Add a small workflow publisher

Add a small publisher/gateway class so the tool methods do not know about transport details.

The publisher should expose methods such as:
- `publishReturnRequested(...)`
- `publishSupportTicketRequested(...)`

This keeps the tool class thin and makes the event transport easier to swap later.

---

## 6) Add a workflow consumer

Add a consumer/handler that receives the events and performs the actual work.

The consumer should live inside the same Spring Boot app.

### Consumer behavior
- handle return request events
- handle support ticket request events
- update Oracle state
- log each step clearly
- fail safely and visibly if the workflow cannot complete

---

## 7) Use Oracle-backed event transport if already supported in the repo

Preferred option:
- Oracle TxEventQ using JMS producer/consumer APIs

If the current codebase already supports this cleanly, use it.

If the current codebase does not already have a transport abstraction, keep the event layer transport-agnostic by wrapping it behind the small publisher/consumer interfaces above.

### Important
Do not make the application depend on a giant eventing refactor just to get the demo working.

The smallest useful event transport is the right choice.

---

## 8) Preserve the existing chat/tool contract

Do not create a new public endpoint.

The chat endpoint should still be the entry point for everything:

`POST /api/v1/agent/chat`

The assistant asks for a tool.
The tool starts a workflow.
The workflow consumer finishes the work.

---

# Suggested file-level change list

The developer should aim to touch only the following areas:

## Existing files to modify
- the current tool class
- the current chat/tool configuration if needed
- the current support ticket persistence flow if needed
- the current order status transition flow if needed
- the current README if demo instructions change

## New files to add
- workflow event payload classes
- a workflow publisher/gateway class
- a workflow consumer/handler class
- any small config class needed for the event transport

Avoid changes outside the workflow layer unless absolutely necessary.

---

# Required workflow behavior

## Return workflow
- user asks for a return
- system publishes a return request event
- assistant says the workflow started
- workflow consumer later updates the order state
- if the order is not eligible, consumer logs a clear rejection and leaves the order unchanged

## Support ticket workflow
- user asks for a support ticket
- system publishes a support ticket request event
- assistant says the workflow started
- workflow consumer later inserts the ticket row
- the ticket is persisted in Oracle

---

# Required state model behavior

## Order returns
Keep the smallest possible status model change.

If the existing codebase already has a suitable return-related status, reuse it.

Only add a new status value if it is absolutely necessary for the workflow demo.

## Support tickets
Keep the current support ticket model simple.

Use the smallest possible status set that still makes the workflow visible in the demo.

---

# Logging requirements

Add clear logs for:
- workflow start
- event publish
- event receive
- workflow success
- workflow failure
- state update

The logs should make the async nature of the workflow obvious during the demo.

---

# Testing requirements

Add or update tests so the following behaviors are covered:

## Happy path
- return request publishes an event
- consumer updates order state
- ticket request publishes an event
- consumer creates ticket row

## Failure path
- ineligible return request is rejected by backend logic
- order state is not updated

## Non-regression
- RAG still works
- memory still works
- order lookup still works
- existing chat endpoint still works

Prefer small unit tests around the publisher/consumer split and one or two lightweight integration tests.

---

# Acceptance criteria

The implementation is complete when all of the following are true:

- the app still starts and runs with the Episode 3 behavior intact
- the chat endpoint still works
- memory still works
- RAG still works
- order lookup still works
- return initiation now starts a workflow instead of completing everything inline
- support ticket creation now starts a workflow instead of completing everything inline
- a workflow consumer completes the database mutation asynchronously
- Oracle state changes are visible after workflow processing
- no new public endpoint is required
- the code changes are small and localized

---

# Demo scenarios that must work

## 1. Order lookup
Prompt:
> What is the status of order ORD-1002?

Expected:
> the assistant returns the current order status

## 2. Return workflow start
Prompt:
> Initiate a return for ORD-1001 because the product was defective.

Expected:
> the assistant says the return workflow has started

## 3. Return workflow processing
Expected:
> the workflow consumer later updates the order state

## 4. Failed return
Prompt:
> Initiate a return for ORD-1003 because the product was defective.

Expected:
> the workflow is rejected and the order is not updated

## 5. Support ticket workflow
Prompt:
> Create a high-priority support ticket for ORD-1002 because shipping is stuck.

Expected:
> the assistant says the support ticket workflow has started, then the consumer inserts the ticket row

---

# Implementation preference

Prefer the simplest possible design:
- one publisher/gateway
- one consumer/handler
- one or two event classes
- minimal config
- no framework-heavy abstractions

The goal is to make Episode 4 feel like a natural continuation of Episode 3, not a rewrite.

---

# Summary

Episode 4 should add **event-driven workflows** while preserving everything that already works.

The new capability should feel like this:

- Episode 1: it knows things
- Episode 2: it remembers things
- Episode 3: it does things
- Episode 4: it starts workflows

That is the smallest useful next step.