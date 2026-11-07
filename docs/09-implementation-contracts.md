# Implementation contracts

These are design contracts, not frozen public APIs. Validate them with a vertical slice before expanding the schema.

## Repository shape

```text
android/                 Kotlin app, Compose UI, CameraX and Room
backend/                 FastAPI, domain services, agent orchestration
infra/                   Environment definitions and deployment configuration
docs/                    Product and technical documentation
```

Use one repository initially so API changes and mobile changes can be reviewed together. Keep local secrets out of version control. CI builds Android, checks backend types and tests, and runs database migrations against a disposable database.

## Primary API resources

| Resource | Operations | Core fields |
|---|---|---|
| `/v1/profile` | Get/update | goals, preferences, equipment, schedule, consent references |
| `/v1/plans/today` | Get/propose change | date, workout, care actions, meal ideas, rationale |
| `/v1/workouts` | Create/update/get | session ID, mode, times, exercise sets, notes, provenance |
| `/v1/meals/analyze` | Create candidate analysis | image ID, candidate items, questions, model version |
| `/v1/meals` | Confirm/get/update | item IDs, portions, preparation, nutrients, sources |
| `/v1/care-checkins` | Create/get/delete | area, photo IDs, capture metadata, products, notes |
| `/v1/products/search` | Query | barcode/text, category, catalogue source/version |
| `/v1/reviews/weekly` | Get/propose/accept | period, facts, proposed adjustments, feedback |
| `/v1/account/export` | Request/status | archive job and expiry |
| `/v1/account/delete` | Request/status | deletion job and completion state |

All mutation endpoints require authentication, ownership checks, request validation, and idempotency keys for retry. Derived values carry `source_id`, `source_type`, unit, timestamp, and calculation version. Separate analysis proposals from confirmed resources; a proposal ID cannot masquerade as a confirmed meal.

## Sample meal confirmation contract

```json
{
  "analysis_id": "uuid",
  "items": [
    {
      "food_id": "catalogue-id",
      "quantity": 150,
      "unit": "g",
      "preparation_notes": "cooked with 1 tsp oil",
      "confirmed_by_user": true
    }
  ],
  "leftovers": "none",
  "idempotency_key": "client-generated-uuid"
}
```

The server validates food IDs and quantities, calculates nutrients from the selected source and portion, and returns a calculation version. Image analysis output never directly increments a user's calorie total.

## Offline and conflict rules

Room stores user actions with stable client IDs and a sync state. WorkManager retries uploads. The server deduplicates by idempotency key. User-edited values win over AI proposals. If the same confirmed record is edited on two devices, retain both revisions and ask the user to resolve the conflict; never silently drop one. Media upload retries use checksums and short-lived signed URLs.

## Agent trace contract

Record request ID, agent name, model version, task type, permitted tool calls, supporting record IDs, output schema validation, safety flags, latency, cost category, and user feedback. Redact images, health details and secrets from routine logs. Give administrators a restricted view of traces for debugging without broad access to private media.

## Database migrations

Use forward-only reviewed migrations and rollback plans for destructive changes. Keep product labels versioned, not overwritten, because formulations and nutrition panels can change. Preserve provenance when moving or recalculating records.

