# Episode 3 Production Script

## Add Real Business Actions to Your Spring AI App with Oracle

---

# 0:00–0:30 — Cold Open

## SAY

Last time, we gave this assistant memory.

So now it can hold a real conversation.

But it still had one major limitation.

It couldn’t actually *do* anything.

It could answer questions.

But it couldn’t:

* look up an order
* create a support ticket
* initiate a return

So in this video, we’re fixing that.

---

## SHOW

### Terminal demos (rapid cuts)

### 1. Order lookup

```bash id="is6d7k"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What is the status of order ORD-1002?"}' | jq -C
```

---

### 2. Successful return

```bash id="r1n6s5"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1001 because the product was defective."}' | jq -C
```

---

### 3. Failed return

```bash id="2r2g3j"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1003 because the product was defective."}' | jq -C
```

---

## VISUAL

Use:

* `01-now-it-can-act.svg`

---

# 0:30–1:05 — Series Framing

## SAY

This is part three in the series where we’re turning a simple chatbot into a real AI application.

Episode 1:
grounded retrieval with Oracle Vector Store.

Episode 2:
persistent conversation memory.

And now:
real business actions.

And this is where things get interesting.

Because now the assistant is interacting with actual backend state.

---

## SHOW

### Graphic

Use:

* Episode 3 series graphic
  (Actions highlighted red)

---

# 1:05–1:50 — Key Concept

## SAY

The important thing here is:

the model is not directly controlling the database.

The model can decide:
“I should call this tool.”

But the backend still decides:

* whether the action is allowed
* what data changes
* what business rules apply

That’s the difference between:
AI orchestration
and
AI chaos.

---

## SHOW

### Graphic

Use:

* `04-backend-decides-policy.svg`

---

# 1:50–2:40 — Architecture Update

## SAY

At a high level, the architecture barely changed.

That’s actually one of the nice things about Spring AI.

We already had:

* memory
* RAG
* Oracle-backed persistence

Now we’re just layering tools on top.

So every request can now:

* retrieve knowledge
* load conversation history
* and optionally invoke a backend action

---

## SHOW

### Visual

Use:

* `02-architecture-update.svg`

---

## SHOW (editor)

### Open:

```text id="3twv7n"
src/main/java/.../config/ChatClientConfig.java
```

### Highlight:

* tool registration
* memory advisor
* vector advisor

---

# 2:40–3:20 — Code Changes Overview

## SAY

And the actual code changes are surprisingly small.

We added:

* one tool class
* one support ticket entity
* and a few backend methods

The rest of the application stayed basically the same.

That continuity is important.

Because this still feels like the same app.

It just has more capabilities now.

---

## SHOW

### Open:

```text id="6n0o0i"
src/main/java/.../tools/AgentTools.java
```

Then:

```text id="r5z4f4"
src/main/java/.../model/SupportTicket.java
```

Then:

```text id="0f4oau"
src/main/java/.../repository/SupportTicketRepository.java
```

Do quick cuts.
Don’t linger.

---

# 3:20–4:15 — Tool Calling

## SAY

The core change is tool calling.

In Spring AI, tools are just backend methods exposed to the model.

So we added methods like:

* lookupOrderStatus
* initiateReturn
* createSupportTicket

The model decides:
“I should use this tool.”

But the backend still owns the logic.

---

## SHOW

### Open:

```text id="k8y1hb"
src/main/java/.../tools/AgentTools.java
```

### Highlight:

```java id="gh7gqg"
@Tool
public String lookupOrderStatus(...)
```

Then:

```java id="g7w72u"
@Tool
public String initiateReturn(...)
```

Then:

```java id="wmc6gm"
@Tool
public String createSupportTicket(...)
```

---

# 4:15–5:00 — Business Rules

## SAY

And this part matters.

The model does not decide business policy.

The backend does.

For example:

Returns only work if:

* the order exists
* it was delivered
* and it’s inside the return window

The model can request the action.

But the backend validates whether it’s allowed.

That’s the trust layer.

---

## SHOW

### Open:

```text id="v56v6f"
src/main/java/.../tools/AgentTools.java
```

### Highlight:

* validation logic
* return-window check
* order-status checks

Example:

```java id="wqqwq4"
if (...)
```

Keep this very short.

---

## VISUAL

Use:

* `03-retrieval-vs-actions.svg`

---

# 5:00–5:45 — Demo 1: Order Lookup

## SAY

Alright, let’s try it.

First:
simple order lookup.

---

## SHOW

```bash id="0ct7q5"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What is the status of order ORD-1002?"}' | jq -C
```

Pause after response.

---

## SAY

This is already a big step forward.

Because now the assistant is reading real business data from Oracle.

Not hallucinating it.

---

# 5:45–6:35 — Demo 2: Successful Return

## SAY

Now let’s try a real action.

I’ll ask it to return an order because the product was defective.

---

## SHOW

```bash id="a5g1y7"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1001 because the product was defective."}' | jq -C
```

---

## SAY

And this is the moment where the app starts feeling less like a chatbot…

and more like a backend assistant.

---

# 6:35–7:20 — Demo 3: Failed Return

## SAY

But the really important case is the failure path.

Let’s try returning an order that should not be eligible.

---

## SHOW

```bash id="4g7brg"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1003 because the product was defective."}' | jq -C
```

Pause after rejection.

---

## SAY

This is the important part.

The AI does not bypass policy.

The backend still enforces the rules.

That’s what makes this trustworthy.

---

## VISUAL

Use:

* `04-backend-decides-policy.svg`

---

# 7:20–8:00 — Demo 4: Support Ticket

## SAY

Now let’s try something workflow-ish.

I’ll ask it to create a high-priority support ticket.

---

## SHOW

```bash id="3gxv40"
clear

curl -s -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"Create a high-priority support ticket for ORD-1002 because shipping is stuck."}' | jq -C
```

---

## SAY

This is still simple.

But now we’re moving beyond:

* retrieval
  and
* conversation

into:

* orchestration
* backend actions

---

# 8:00–8:40 — Database Demo

## SAY

And one thing I really like showing here…

is the actual database state.

Because none of this is magic.

These are just backend operations.

---

## SHOW

### SQL client

Run:

```sql id="0fhw8x"
SELECT ORDER_ID, STATUS
FROM CUSTOMER_ORDER;
```

Then:

```sql id="h0fdyk"
SELECT TICKET_ID, ORDER_ID, PRIORITY, STATUS
FROM SUPPORT_TICKET;
```

Highlight:

* updated order status
* inserted ticket row

---

## SAY

The assistant is useful because it’s connected to real application state.

Not because the model became intelligent.

---

# 8:40–9:20 — Wrap-up

## SAY

So now we have:

* RAG for knowledge
* memory for conversations
* and tools for actions

And together, that starts looking a lot more like a real AI application.

But we’re still missing one thing.

Right now:
everything happens synchronously inside one request.

Next, we’ll start moving toward workflows and event-driven processing.

---

## SHOW

### Graphic

Use:

* `05-series-progression.svg`

---

# 9:20–9:40 — Final CTA

## SAY

The repo is linked below if you want to try this yourself.

And next…

we make it event-driven.

---

# Files to Show Summary

## Definitely show

```text id="mjlwmu"
src/main/java/.../tools/AgentTools.java
```

```text id="4nkcm0"
src/main/java/.../config/ChatClientConfig.java
```

```text id="jlwmv7"
src/main/java/.../model/SupportTicket.java
```

---

## Optional

```text id="o77x7v"
src/main/java/.../repository/SupportTicketRepository.java
```
