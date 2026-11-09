# Tapovya — AI agent design

## Principle

One user-facing coach; many narrow services behind it. **Deterministic math lives in
code; models only interpret and explain.** Every model output is typed/validated and
every failure degrades to a rule-based path (verified by tests).

```mermaid
flowchart TD
    Q["User question / action"] --> Planner["Planner / orchestrator"]
    Planner --> Training["Training agent\n(plans, progression)"]
    Planner --> MealVision["Meal vision agent\n(candidates + portions)"]
    Planner --> Product["Product / ingredient agent\n(KB matching)"]
    Planner --> SkinHair["Skin & hair agent\n(conservative summaries)"]
    Planner --> Safety["Safety & quality gate\n(allergies, plausibility,\nbanned claims)"]
    Training & MealVision & Product & SkinHair --> Safety
    Safety --> Reply["Grounded reply\n(user_data | general_guidance | estimate)"]
    Planner -.-> LLM["Optional LLM layer\n(rewrite only, never arithmetic)"]
    LLM -.-> Reply
```

## Provider abstraction

| Layer | Backend | Android |
|---|---|---|
| Default provider | `MockLLMProvider` (returns None → rules run) | rules only, `DemoFoodVision` labeled simulation |
| Real provider | `OpenAICompatibleProvider` with image input on `/v1/chat/completions` | Connected meal-photo flow calls backend after cloud consent; coach text still uses local rules |
| Failure policy | 1 retry → None → rule-based reply (tested) | try/catch → deterministic text |

Configure: `TAPOVYA_LLM_PROVIDER=openai_compatible`, `TAPOVYA_LLM_BASE_URL`, `TAPOVYA_LLM_API_KEY`,
`TAPOVYA_LLM_MODEL` (see `.env.example`). No keys ship in the repo or the APK.

## What each agent does (and refuses to do)

- **Planner** — routes intents, aggregates the user's records, composes grounded replies. Refuses: generating numbers.
- **Training** — template selection, double-progression advice, MET-based energy ranges. Refuses: medical claims.
- **Meal vision** — candidate foods, portion options, macro estimates with confidence; requires user confirmation before storage. Default demo provider is a deterministic simulation, always labeled. A configured multimodal provider receives the photo only after cloud consent.
- **Product / ingredient** — parses label text, matches a fixed KB (~80 entries), flags allergens/added sugars/irritants, reports unknowns as unknown. Refuses: safety scores, "chemical-free" classifications, product-specific health claims.
- **Skin & hair** — aggregates journal metadata and self-reported notes; general care suggestions by concern. Refuses: diagnosis, improvement claims from photos, disease language.
- **Safety gate** — allergy conflict detection, macro/kcal plausibility (4/4/9 cross-check), banned phrase list ("chemical free", "clinically proven", "verified", …), medical-claim detector. Runs on every agent output.

## Grounding labels (user-visible)

Every coach statement carries one of: `your data` (derived from the user's own records),
`guidance` (general knowledge), `estimate` (computed approximation). The UI renders these
as badges next to each statement.
