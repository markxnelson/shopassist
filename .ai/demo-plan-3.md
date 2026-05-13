Absolutely. Episode 3 is where the series shifts from:

> “this feels conversational”

to:

> “this can actually interact with business systems.”

This episode should feel like a major upgrade.

The core idea is:

> The assistant can now *do things*, not just answer questions.

And the demos need to reinforce that clearly.

---

# Episode 3 — Demo Requirements

## Episode Theme

### Previous episodes

* Episode 1 → grounded knowledge
* Episode 2 → persistent memory

### Episode 3

* real business actions
* tool calling
* structured business data
* validation + guardrails

---

# Core Narrative

The demo story should be:

1. The assistant can answer questions
2. The assistant remembers conversations
3. The assistant can now interact with business data
4. The assistant can safely perform actions

That “safely” part matters.

You are NOT demoing:

> “AI autonomy”

You ARE demoing:

> “AI orchestrated business operations”

---

# Recommended Episode Scope

Keep the scope narrow and realistic.

## Include

* order lookup
* return initiation
* support ticket creation

## Avoid

* payment changes
* destructive operations
* approvals
* complicated workflows
* external APIs

---

# Technical Concepts to Demonstrate

The demos should reinforce:

* Spring AI tool calling
* controlled actions
* Oracle relational data usage
* AI + business logic integration
* validation rules
* deterministic backend behavior

---

# Demo Flow (High Level)

You want this exact progression:

## 1. Show the assistant remembering context

(short callback to Episode 2)

## 2. Show order lookup

(read-only action)

## 3. Show return initiation

(state-changing action)

## 4. Show validation failure

(guardrails matter)

## 5. Show support escalation

(workflow-ish action)

## 6. Optional: show DB changes

(reinforce “this is real backend state”)

---

# Required Demo 1 — Memory Callback

## Purpose

Reconnect to Episode 2.

## Demo

```bash
X-Conversation-Id: demo-1
"My name is Maya"
```

Then:

```bash
X-Conversation-Id: demo-1
"What's my name?"
```

Expected:

* assistant remembers

Keep this short.

The point is:

> “we already solved memory”

---

# Required Demo 2 — Order Lookup

## Purpose

First real business interaction.

## Example Prompt

```text
What's the status of order ORD-1002?
```

Expected:

* assistant uses tool
* retrieves Oracle relational data
* answers correctly

Example response:

```text
Order ORD-1002 for the Mechanical Keyboard is currently SHIPPED.
```

---

## What this demonstrates

* tool invocation
* structured data access
* not hallucinating order details

---

# Required Demo 3 — Return Initiation (Success)

## Purpose

First state-changing action.

This is the “aha” moment of the episode.

## Example Prompt

```text
I want to return order ORD-1001 because the product was defective.
```

Expected:

* tool invoked
* validation succeeds
* order status updated
* assistant confirms

Example:

```text
Your return for order ORD-1001 has been initiated.
The order status is now PREPARING_RETURN.
```

---

## What this demonstrates

* AI can trigger backend actions
* backend logic still controls rules
* Oracle data actually changes

---

# Required Demo 4 — Return Validation Failure

## Purpose

MOST IMPORTANT demo after the success path.

This is where trust is built.

## Example Prompt

```text
I want to return order ORD-1003 because the product was defective.
```

Where:

* order is too old
* or already returned
* or invalid

Expected:

* tool invoked
* validation rejects operation
* assistant explains why

Example:

```text
This order is outside the 30-day return window.
```

---

## Critical Teaching Point

Say something like:

> “The model does not decide business policy.
> The backend does.”

This line is important.

---

# Required Demo 5 — Support Escalation

## Purpose

Show “workflow-ish” behavior without overcomplicating.

## Example Prompt

```text
Create a high-priority support ticket for ORD-1002 because shipping is stuck.
```

Expected:

* support ticket row created
* assistant confirms

Example:

```text
A high-priority support ticket has been created for ORD-1002.
```

---

## What this demonstrates

* business workflow initiation
* AI orchestrating backend actions
* realistic support use case

---

# Optional Demo 6 — Show the Database

## Purpose

Reinforce:

> “these are real backend changes”

## Recommended

Show:

* CUSTOMER_ORDER
* SUPPORT_TICKET

Examples:

```sql
SELECT * FROM CUSTOMER_ORDER;
```

```sql
SELECT * FROM SUPPORT_TICKET;
```

Highlight:

* changed status
* new ticket row

---

# Required Data State

You need deterministic seeded data.

---

## Recommended Orders

### ORD-1001

* DELIVERED
* recent
* return eligible

### ORD-1002

* SHIPPED
* shipping issue candidate

### ORD-1003

* DELIVERED
* too old for return

### ORD-1004

* PROCESSING
* not returnable yet

---

# Required Tool Behaviors

## Tool: lookupOrderStatus

### Input

* order ID

### Output

* order details/status

---

## Tool: initiateReturn

### Rules

* order must exist
* must be DELIVERED
* must be inside return window

### Side effect

* update status

---

## Tool: createSupportTicket

### Side effect

* insert SUPPORT_TICKET row

---

# Demo Sequence (Recommended Recording Order)

Record in this order:

## 1. Order lookup

(low risk)

## 2. Return success

(main payoff)

## 3. Return failure

(trust-building)

## 4. Ticket creation

(workflow setup)

## 5. Database inspection

(optional)

## 6. Memory callback

(can be inserted earlier in edit)

---

# Suggested Terminal Commands

## Order lookup

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"What is the status of order ORD-1002?"}'
```

---

## Return success

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1001 because the product was defective."}'
```

---

## Return failure

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"I want to return order ORD-1003 because the product was defective."}'
```

---

## Ticket creation

```bash
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Conversation-Id: demo-1" \
  -d '{"message":"Create a high-priority support ticket for ORD-1002 because shipping is stuck."}'
```

---

# Most Important Messaging for the Episode

You want the audience to leave understanding:

## 1. The AI is not directly controlling the database

The backend is.

---

## 2. Tool calling is orchestration

Not autonomy.

---

## 3. Validation still matters

This is where most AI demos get unrealistic.

---

## 4. Oracle matters because:

* relational data is already there
* memory is already there
* vector search is already there

Now:

* actions are using the same backend system

That continuity is a big strength of the series.

---

# The Single Most Important Demo

Not the successful return.

The FAILED return.

Because that proves:

* the backend still owns policy
* the system is trustworthy
* the AI is not bypassing rules

That’s the moment that makes the episode credible.
