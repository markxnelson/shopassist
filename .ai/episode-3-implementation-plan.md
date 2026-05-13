# Episode 3 Tool Calling Implementation Plan

## Summary

Extend the existing Episode 2 backend with Spring AI tool calling so the same chat endpoint can perform real business actions against Oracle-backed data. Keep `POST /api/v1/agent/chat`, memory, RAG, Oracle persistence, and the response shape unchanged.

The implementation should be the smallest practical extension: one tool class, one new support-ticket entity and repository, minimal ChatClient configuration changes, deterministic demo seed data, and focused tests.

## Key Changes

- Add `AgentTools` with three narrow methods: `lookupOrderStatus(orderId)`, `initiateReturn(orderId, reason)`, and `createSupportTicket(orderId, issue, priority)`.
- Register `AgentTools` in `ChatClientConfig` with `defaultTools(agentTools)` while preserving the current system prompt, memory advisor, and vector-store advisor.
- Update the system prompt minimally so the assistant uses tools for order lookup, return initiation, and support-ticket creation; treats tool results as source of truth; and does not invent order details or action outcomes.
- Add `SupportTicket` and `SupportTicketRepository`; map a simple `SUPPORT_TICKET` table with generated `ticketId`, `orderId`, `issue`, `priority`, `status`, and `createdAt`.
- Add `PREPARING_RETURN` to `OrderStatus` and add a small domain method on `CustomerOrder` to mark a return initiated.
- Update seed data so the four demo orders are deterministic: `ORD-1001` delivered/recent/eligible, `ORD-1002` shipped, `ORD-1003` delivered/outside return window, and `ORD-1004` processing.

## Business Rules

- Order lookup is read-only and returns only current Oracle-backed order data or a clear not-found result.
- Return initiation succeeds only when the order exists, status is `DELIVERED`, the order date is within 30 days, and the return has not already been initiated.
- Return initiation updates status to `PREPARING_RETURN` only on success; all failures return a clear reason and save nothing.
- Support ticket creation first verifies the order exists, defaults blank or unknown priority to `NORMAL`, stores status as `OPEN`, and creates a new ticket row.
- Tool methods must use repositories/JPA only, not arbitrary SQL. Do not add destructive DB operations or new public action endpoints.

## Implementation Notes

- Use `CustomerOrder.purchaseDate` as the return-window anchor because the current model has no delivery date and the episode asks for the smallest practical change.
- Keep `ChatResponse.mode` as `stateful-rag` to avoid changing the public response contract.
- Let Hibernate's existing `ddl-auto=update` create the new demo table; do not introduce Liquibase or Flyway for this episode.
- Keep support tickets accessible only through the chat tool. Do not add a support-ticket REST endpoint.
- Keep tool return values plain and deterministic so the model can summarize them naturally.

## Tests

- Add `AgentToolsTest` covering lookup success/not-found, return success, missing order, non-delivered order, old order, already-started return, ticket success, priority defaulting, and missing-order ticket rejection.
- Update `ChatClientConfigTest` to verify existing advisors remain and `defaultTools(agentTools)` is registered.
- Update `DataSeederTest` for deterministic order reset/upsert behavior and return-window dates.
- Update smoke test support with an in-memory `SupportTicketRepository` bean so the context still loads without Oracle or OpenAI.
- Run `./mvnw clean test`.

## Manual Demo Verification

- Memory callback still works on `POST /api/v1/agent/chat` with `X-Conversation-Id: demo-1`.
- `What is the status of order ORD-1002?` returns the Oracle-backed status.
- `I want to return order ORD-1001 because the product was defective.` updates the order to `PREPARING_RETURN`.
- `I want to return order ORD-1003 because the product was defective.` is rejected with a clear return-window or eligibility reason.
- `Create a high-priority support ticket for ORD-1002 because shipping is stuck.` inserts a `SUPPORT_TICKET` row and confirms the ticket.
- Optional SQL inspection shows the changed `CUSTOMER_ORDER` status and the new `SUPPORT_TICKET` row.
