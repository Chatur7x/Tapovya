# Tapovya — API contract

The machine-readable contract is **`docs/implementation/openapi.json`** — generated from the live
FastAPI app (`make openapi` / `python -m app.gen_openapi`). Android sync DTOs in
`core/data/sync/Api.kt` mirror this contract.

## Conventions

- Base: `/api`. Auth: `Authorization: Bearer <opaque-token>` (register/login return it).
- IDs: UUID strings, **client-generated** — every POST create is an idempotent upsert
  (replaying the same id updates the row; duplicates are impossible).
- Timestamps: ISO-8601 UTC.
- Pagination: `?limit=&cursor=` on list endpoints → `{items, next_cursor}`.
- Errors (all non-2xx): `{"error": {"code", "message", "trace_id", "details"?}}`
  with `X-Trace-Id` on every response.
- Ownership: every row is scoped to the authenticated user; cross-user access → 404.

## Endpoint groups (38 paths)

| Group | Endpoints |
|---|---|
| Auth | `POST /auth/register`, `POST /auth/login`, `GET /auth/me`, `POST /auth/logout` |
| Profile | `GET/PATCH /profile`, `GET/PATCH /preferences`, `GET/PUT /consents` |
| Training | `GET /exercises`, `GET /workout-templates`, `POST /sessions` (upsert), `GET /sessions`, `GET/PATCH /sessions/{id}`, `POST /sets` (batch upsert), `POST /movement-observations` |
| Meals | `POST /meals` (upsert), `GET /meals`, `GET/PATCH /meals/{id}` (confirm), `POST /meals/{id}/items`, `DELETE /meals/{id}/items/{item_id}`, `DELETE /meals/{id}`, `GET /food-catalog`, `GET /meals/suggestions` |
| AI (consent-gated) | `POST /ai/meal-photo/analyze` (multipart; 403 `consent_required` unless cloud consent on) |
| Products | `POST /products/analyze`, `POST /product-scans` (upsert), `GET /product-scans`, `GET/DELETE /product-scans/{id}` |
| Skin & hair | `POST /skinhair/entries` (upsert), `GET /skinhair/entries`, `GET/DELETE /skinhair/entries/{id}`, `POST /skinhair/compare`, `GET /skinhair/care-suggestions` |
| Coach | `GET /coach/messages`, `POST /coach/ask`, `GET /coach/weekly`, `GET /coach/context` |
| Media | `POST /media/uploads` (consent-gated), `PUT /media/uploads/{id}`, `GET /media/{id}`, `DELETE /media/{id}` |
| Portability | `GET /export` (full JSON), `DELETE /account` |
| Sync | `GET /sync/pull?since=` |
| Meta | `GET /healthz` |

## Sync & conflict policy

- Push uses idempotent upserts by client UUID.
- The backend supports `?since=` and returns `server_time`. Android currently requests the full pull and imports only missing IDs; it does not advance an incremental cursor.
- Meal, product, and skin/hair deletion markers are merged. Updates to IDs present on both devices, session deletion, and photo transfer remain pending.
