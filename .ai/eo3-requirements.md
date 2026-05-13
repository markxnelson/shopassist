# Episode 3 Requirements
## Add Tool Calling for Real Business Actions
Repo: https://github.com/markxnelson/shopassist

## Goal

Extend the existing Episode 2 application with the smallest possible change so the chatbot can take **real business actions**.

The app already has:
- grounded RAG answers
- persistent chat memory
- Oracle-backed relational data
- Oracle vector search for policy knowledge

Episode 3 should add only the minimal missing piece:

> **tool calling for order lookup, return initiation, and support ticket creation**

The app should still use the same `/api/v1/agent/chat` endpoint and the same overall architecture.

---

## Guiding principle

Make the smallest practical change.

Do **not** rewrite the app.
Do **not** introduce a second architecture.
Do **not** add a frontend.
Do **not** add new infrastructure.

Keep the same app, same style, same endpoint, same Oracle backend.

The only new capability should be:

- the model can request tools
- the backend executes those tools
- the tools read/write Oracle data safely
- the assistant explains the result to the user

---

## What Episode 3 should demonstrate

The chatbot should be able to:

1. **Look up order status**
2. **Initiate a return**
3. **Create a support ticket**

It should also enforce business rules in the backend, not in the model.

---

## What must stay the same

Do not break or replace:

- `POST /api/v1/agent/chat`
- chat memory from Episode 2
- RAG / Oracle Vector Store retrieval from Episode 1
- Oracle relational persistence
- the existing demo order seed data, except where needed for deterministic return behavior

---

## Non-goals

Do not add:

- hybrid search
- frontend UI
- streaming responses
- authentication
- workflow orchestration engines
- async job processing
- external APIs
- payment handling
- approvals
- email notifications
- observability enhancements
- major refactoring

This episode is about **tool calling**, not a production workflow platform.

---

## Desired user-facing behavior

The assistant should respond naturally to prompts like:

- “What’s the status of order ORD-1002?”
- “I want to return order ORD-1001 because the product was defective.”
- “I want to return order ORD-1003 because the product was defective.”
- “Create a high-priority support ticket for ORD-1002 because shipping is stuck.”

The assistant should:
- call the appropriate tool
- rely on Oracle-backed business rules
- return a clear plain-language answer
- avoid inventing order details
- avoid bypassing validation

---

## Core design requirement

The model should **not** decide the business rules.

The backend should.

That means:
- the model may decide *which tool to call*
- the application decides whether the action is allowed
- the application decides what data gets updated

This is the key message of the episode.

---

# Required implementation changes

## 1) Add tool support to the existing ChatClient

Extend the existing `ChatClient` configuration so it can invoke tools.

The implementation should keep:
- the current system prompt behavior
- the current memory advisor
- the current vector-store advisor

Add a tool layer on top of the existing setup.

### Requirement
Register a tool-bearing bean with the existing `ChatClient` so the model can call application methods when the user asks for:
- order lookup
- return initiation
- ticket creation

### Constraint
Do not replace the current RAG/memory configuration.
Only extend it.

---

## 2) Add one tool class

Create a single tool class, preferably named something like:

- `AgentTools`
- or `ShopAssistTools`

Keep all Episode 3 business actions in this one class if possible.

### Required tool methods

#### `lookupOrderStatus(orderId)`
Read-only lookup.
Returns the current status and basic order summary.

#### `initiateReturn(orderId, reason)`
State-changing action.
Validates whether the order can be returned.
If allowed, updates the order status.

#### `createSupportTicket(orderId, issue, priority)`
Creates a support ticket record in Oracle.

### Tool behavior requirement
Keep tool methods narrow and deterministic.
Do not expose generic database access.
Do not let the model execute arbitrary queries.

---

## 3) Add support-ticket persistence

Create a new relational entity and repository for support tickets.

### New entity: `SupportTicket`

Suggested fields:
- `ticketId` (primary key, generated)
- `orderId`
- `issue`
- `priority`
- `status`
- `createdAt`

### Suggested repository
- `SupportTicketRepository`

### Notes
Keep the entity simple.
No relationships or extra abstractions unless absolutely necessary.

---

## 4) Reuse existing order entity and repository

Do not rebuild the order model.

Use the existing `CustomerOrder` entity and `CustomerOrderRepository`.

If a repository helper method is missing, add only what is required for:
- finding an order by order ID
- saving the updated status after a return is initiated

---

## 5) Keep order-return logic in the backend

The return action must be validated in code.

### Required rules
A return may only be initiated when:
- the order exists
- the order status is eligible
- the order is within the return window
- the return has not already been initiated

### Required behavior
If the return is allowed:
- update the order status to the existing return-related status already used in the app
- if that status does not already exist, add the smallest possible enum change needed

If the return is not allowed:
- return a clear reason
- do not update the database

### Important
Do not let the model decide whether a return is allowed.

The backend must enforce it.

---

## 6) Update seed data only as needed for deterministic demo behavior

Adjust the existing seed data only if needed so the demo is deterministic.

### Recommended seeded orders

- `ORD-1001`
  - should be eligible for return
  - should be recent enough to pass the return window rule
  - should be in a delivered state

- `ORD-1002`
  - should be usable for status lookup
  - should also be suitable for support ticket creation
  - shipping-related wording in the demo should make sense

- `ORD-1003`
  - should fail the return rule
  - should be outside the return window or otherwise ineligible

- `ORD-1004`
  - can remain as a non-returnable or not-yet-eligible order

### Important
Keep the seed data deterministic.
The demo must always behave the same way.

---

## 7) Keep the chat endpoint unchanged

Do not add a new public endpoint for actions.

The existing chat endpoint should continue to drive everything:

`POST /api/v1/agent/chat`

The user asks the assistant for an action.
The assistant chooses a tool.
The tool executes.
The assistant replies.

That is the full interaction pattern.

---

## 8) Update the system prompt only if needed

If the current system prompt needs a small addition, keep it minimal.

Suggested additions:
- use tools for order lookup, return initiation, and support ticket creation
- do not invent order status
- do not invent business actions
- use backend validation and explain failures clearly

Do not rewrite the prompt heavily.
Do not make it long.

---

# Suggested file-level change list

The developer should aim to touch only the following areas:

## Existing files to modify
- `src/main/java/.../config/ChatClientConfig.java`
- `src/main/java/.../seed/DataSeeder.java`
- `src/main/java/.../model/OrderStatus.java` if needed
- `src/main/resources/application.yml` only if a small prompt or tool config change is needed
- `README.md` only if demo instructions need updates

## New files to add
- `src/main/java/.../tools/AgentTools.java`
- `src/main/java/.../model/SupportTicket.java`
- `src/main/java/.../repository/SupportTicketRepository.java`

If the developer can keep everything else unchanged, that is preferred.

---

# Required business rules

## Order lookup
- read-only
- must return current order status and minimal order details
- must not modify any data

## Return initiation
- must validate eligibility
- must update the order only on success
- must return a useful explanation on success or failure

## Support ticket creation
- must insert a support ticket row
- priority may be extracted from the user’s request or default to `NORMAL`
- status may default to `OPEN`

---

# Suggested assistant responses

The assistant does not need a fancy JSON response change.
Plain-language output is fine.

### Example success:
“Order ORD-1002 is currently SHIPPED.”

### Example return success:
“Your return for ORD-1001 has been initiated.”

### Example return failure:
“This order is outside the return window.”

### Example ticket creation:
“A high-priority support ticket has been created for ORD-1002.”

---

# Acceptance criteria

The implementation is complete when all of the following are true:

- The app still starts and runs Episode 2 functionality unchanged
- The chat endpoint still works
- RAG still works
- memory still works
- the assistant can look up order status
- the assistant can initiate a return for an eligible order
- the assistant rejects an ineligible return with a clear reason
- the assistant can create a support ticket
- order and ticket changes are persisted in Oracle
- no new public endpoint is required
- the changes are small and localized

---

# Demo scenarios that must work

## 1. Order lookup
Prompt:
> What’s the status of order ORD-1002?

Expected:
> a correct status lookup from Oracle

## 2. Successful return
Prompt:
> I want to return order ORD-1001 because the product was defective.

Expected:
> return is initiated and the order status changes

## 3. Failed return
Prompt:
> I want to return order ORD-1003 because the product was defective.

Expected:
> return is rejected with a clear business reason

## 4. Ticket creation
Prompt:
> Create a high-priority support ticket for ORD-1002 because shipping is stuck.

Expected:
> support ticket is inserted into Oracle and confirmed

---

# Implementation preference

Prefer the simplest possible design:
- one tool class
- one new entity
- one new repository
- minimal controller changes
- minimal config changes
- no framework-heavy abstractions

The goal is to make Episode 3 feel like a natural extension of Episode 2, not a rewrite.

---

# Summary

Episode 3 should add **tool calling** and **real business actions** while preserving everything that already works.

The new capability should feel like this:

- Episode 1: it knows things
- Episode 2: it remembers things
- Episode 3: it does things

That is the smallest useful step forward.