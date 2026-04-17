# Implementation Plan Review

Review of `.ai/implementation-plan.md` against `REQUIREMENTS.md`.

---

## Overall Assessment

The plan is well-structured and covers the right phases in the right order. The sliced execution approach is sound. However, several specific requirements are either missing or underspecified in ways that could cause implementation drift.

---

## Issues by Phase

### Phase 1 – Project Scaffold

**Missing:** The `spring-ai-advisors-vector-store` artifact is not named explicitly. The requirements list it as a distinct dependency (`org.springframework.ai:spring-ai-advisors-vector-store`), separate from the Oracle vector-store starter. Easy to miss or merge into the wrong starter.

**Recommendation:** List all three Spring AI dependencies by artifact ID the way the requirements doc does.

---

### Phase 3 – Application Configuration

This is the most underspecified phase. The tasks say "configure Oracle vector-store schema initialization options" and "configure OpenAI chat and embedding model selection" but don't enumerate the specific properties. Several required properties are absent from the task list:

| Missing from plan | Required value |
|---|---|
| `spring.jpa.hibernate.ddl-auto` | `update` |
| `spring.ai.model.chat` | `openai` |
| `spring.ai.model.embedding` | `openai` |
| `spring.ai.openai.chat.options.temperature` | `0.2` |
| `spring.ai.vectorstore.oracle.remove-existing-vector-store-table` | `true` |
| `spring.ai.vectorstore.oracle.index-type` | `NONE` |
| `spring.ai.vectorstore.oracle.distance-type` | `COSINE` |

`remove-existing-vector-store-table=true` is particularly important — it's what makes the seeder deterministic by dropping and recreating the vector table on startup, which is the intentional demo design. If this gets missed, policy documents will accumulate across restarts instead of resetting.

**Recommendation:** List every required `application.yml` property explicitly in the Phase 3 task list, not just categories. The requirements doc already provides this list in full.

---

### Phase 4 – Domain and Relational Data

**Missing deliverable:** `dto/OrderResponse.java` is in the required package structure and is the return type for the orders endpoint, but it's not listed as a named deliverable. The plan says "DTO for returning orders" generically. This is a minor gap but easy to overlook.

---

### Phase 5 – Seed Data

**Seeder behavior distinction is not captured:** The plan says "seed four orders if missing" and "seed four realistic policy documents" — but doesn't call out a key difference between the two:

- Orders: idempotent (check before inserting)
- Policy documents: **always reseeded** on startup because `remove-existing-vector-store-table=true` drops the table each run

The requirements doc is explicit about this: *"Because local config drops the vector-store table on startup, it is okay for vector documents to be reseeded every run in local mode."* If this distinction isn't captured in the plan, the implementation might add an unnecessary idempotency check to the vector seeding path, or might miss it for orders.

**Also missing:** The plan doesn't specify `CommandLineRunner` or `ApplicationRunner` as the seeder mechanism, though the requirements do.

---

### Phase 6 – Chat and RAG Wiring

**System prompt content is not specified.** The plan says "configure default system prompt" but the requirements have explicit behavioral requirements for the prompt:

- Admit the app does not remember previous conversation history
- Not invent policy details
- Not invent order details
- Explicitly admit when answer is not in retrieved context
- Be concise and practical

The statelessness admission is especially important — it's an acceptance criterion that the chatbot explicitly says it doesn't retain prior context, not just silently ignores it. This needs to be encoded in the system prompt and the plan doesn't make that clear.

**Recommendation:** Add a bullet to Phase 6 that lists the required prompt behaviors so the implementer doesn't guess.

---

### Phase 7 – API Layer

**Error response shape not specified.** The requirements define a specific JSON shape:
```json
{ "error": "Validation failed" }
```

The plan says "add `@ControllerAdvice` for clean 400/500 responses" but doesn't capture the required shape. Small gap but worth being explicit.

---

### Phase 8 – Tests

This phase is the least specific relative to what the requirements ask for. The requirements call out:

1. Context-load smoke test
2. Validation behavior test (invalid chat input → 400)
3. Service-level test with mocks for the debug search endpoint flow
4. Assistant orchestration behavior

The plan lists these generically as "cover: context load, validation behavior, debug search mapping behavior, assistant orchestration behavior" — which matches in spirit, but the phase doesn't specify *which test class types* to use (e.g., `@SpringBootTest` for context load, `@WebMvcTest` or plain unit test for controller validation, plain unit test for service).

**Key risk not called out:** Tests that use `@SpringBootTest` will try to autoconfigure Spring AI beans, which will fail without an OpenAI key and without a database. The plan mentions avoiding this, but doesn't specify the mechanism — the implementation will need `@MockBean` or `@TestConfiguration` stubs for the `ChatClient` and `VectorStore` beans, or test-scoped properties that disable autoconfiguration. This is the most technically tricky part of the test phase and deserves more attention in the plan.

**Recommendation:** Explicitly note that `@SpringBootTest` context-load tests require stubbing or disabling OpenAI and Oracle autoconfiguration, and suggest how (e.g., `spring.ai.openai.api-key=test` with mocked beans, or test properties to disable datasource).

---

### Phase 9 – README

**Nice-to-have items are not mentioned anywhere.** The requirements list these as optional but explicit:

- Actuator `info` endpoint with OpenAI model config values
- Simple smoke test (covered by Phase 8, but the actuator item isn't in any phase)

The actuator `info` endpoint is easy to add in `application.yml` with `management.info.*` properties and is useful for the demo. It should at least appear somewhere as an optional task.

---

### Phase 2 – Oracle Infrastructure

**Health check command not specified.** The plan says "include a health check appropriate for the image" but doesn't specify what that looks like for `gvenzl/oracle-free`. The standard check for this image uses `healthcheck.sh` or a `sqlplus` command. The requirements say to "allow enough startup/readiness time for first-run database initialization" — worth noting that first-run Oracle init can take 3–5 minutes and the readiness timeout in `application.yml` (`5m`) must align with the health check configuration.

---

## Minor Gaps

- The plan's Phase 3 mentions `app.assistant.*` and `app.rag.*` namespaces but doesn't specify what properties live there (the requirements suggest `topK` and the system prompt should be config-driven, not hardcoded)
- The plan doesn't mention the `@SpringBootApplication` class needs no additional annotations beyond the default (no JPA repos scan override needed, no component scan customization)
- The `spring.docker.compose.lifecycle-management=start-only` significance isn't explained — worth noting this prevents Spring Boot from stopping Oracle on app shutdown, which is desirable for development iteration

---

## Summary

| Category | Status |
|---|---|
| Phase ordering and structure | Good |
| Phase 1 (scaffold) | Minor gap: Spring AI advisor artifact name |
| Phase 2 (compose) | Minor gap: health check command not specified |
| **Phase 3 (config)** | **Significant gap: missing several required properties** |
| Phase 4 (domain) | Minor gap: `OrderResponse.java` not named |
| **Phase 5 (seed)** | **Gap: vector vs. order seeder behavior distinction missing** |
| **Phase 6 (chat/RAG)** | **Gap: system prompt behavioral requirements not captured** |
| Phase 7 (API) | Minor gap: error response shape not specified |
| **Phase 8 (tests)** | **Gap: test isolation strategy not specified** |
| Phase 9 (README) | Minor gap: actuator info nice-to-have absent |

The biggest risks are Phase 3 (incomplete config checklist), Phase 6 (system prompt underspecified), and Phase 8 (test isolation strategy unaddressed). Expanding those three phases before starting implementation is recommended.
