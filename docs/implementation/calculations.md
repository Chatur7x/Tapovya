# Tapovya — Calculation & uncertainty rules

All arithmetic is deterministic code (Android `core/logic`, backend `app/agents`),
unit-tested, and never produced by a language model. Every derived number shown to
users carries its uncertainty in the UI.

## Energy expenditure (MET formula)

```
kcal_per_minute = MET × 3.5 × body_weight_kg / 200
central_total   = kcal_per_minute × duration_minutes
range          = [central × 0.8, central × 1.2]     (±20%, rounded)
```

- MET values per exercise come from the reference catalog (`Catalog.exercises`, backend `exercise_catalog.py`).
- Session MET blends the exercises involved (mean, clamped to [1.5, 14]).
- Presented as "estimated energy: X–Y kcal (est.)" — never "calories burned".
- Source of the formula: ACSM metabolic-equation convention (population averages).
- Reference test: `EnergyMathTest` (6 MET, 70 kg, 45 min → 264–397 kcal).

## Nutrition

- Reference foods carry per-100 g values (public nutrition tables, rounded, ±15%).
- Portion scaling is linear: `value = per_100 × grams / 100`.
- Plausibility cross-check: macro-derived kcal = `4×protein + 4×carbs + 9×fat`;
  a >35% divergence from stated kcal is flagged for review (never silently corrected).
- Supportive daily bounds: <800 kcal/day → "anything missing?" note; >5000 → portion
  review note. No judgemental language, no restriction encouragement.

## Volume & progression

- Session volume = Σ(reps × load). Bodyweight-only sets contribute 0 volume unless a load is entered.
- Average RPE = mean of set RPEs, rounded to 0.1.
- Double progression: hit the top of the rep range at target RPE → +2.5 kg next session; otherwise +1 rep.

## Rep counting (pose)

- Input: ML Kit on-device pose landmarks → 2D joint angle (hip-knee-ankle for squats,
  shoulder-elbow-wrist for push-ups/curls) → EMA smoothing (α = 0.35).
- Hysteresis state machine: TOP → DESCENDING → BOTTOM → ASCENDING → TOP counts one rep.
  A rep is only a full bottom→top cycle (unit-tested with synthetic signals).
- Confidence gate: samples below landmark likelihood 0.6 are ignored; the UI shows a cue
  to reposition instead of counting.
- Users can always ±1-correct the count; observations are stored as `camera_observed`
  with a confidence value — never "verified".

## Adherence & weekly metrics

- adherence = completed_sessions / planned_sessions (plan default 3/week) × 100.
- avg kcal/day requires ≥2 logged days; otherwise shown as "—" with an honest note.
- Weekly review text is generated from these metrics; citations reference the user's
  actual session rows (ids + dates + details).

## Ingredient analysis

- Parsing: split on `, ; • ·` and the word "and"; strip percentage annotations; cap at 80 entries.
- Matching: exact alias hit first, then substring (≥5 chars) for phrases like "roasted peanuts".
- Unknown entries are reported as unknown — never guessed.
- Added sugar / allergen / irritant classifications come from the fixed KB
  (Android `IngredientAnalyzer`, backend `ingredient_kb.py` — kept in sync).
- Alternatives are rule-based (e.g. ≥3 added-sugar entries → lower-sugar comparison hint)
  and phrased as comparisons, never product-specific health claims.
