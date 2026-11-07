# AI agent design

## User-facing model

There is one Tapovya Coach. Specialist agents work behind it and return structured proposals. The coach never claims an action was observed or measured when it was inferred. The user approves meaningful changes to their plan.

## Agents and allowed tools

| Agent | Reads | Writes/proposes | Cannot do |
|---|---|---|---|
| Coordinator | Goals, confirmed history, specialist outputs | Daily and weekly plan proposal | Invent measurements or override safety rules |
| Training | Schedule, equipment, history, effort feedback | Exercises, sets, substitutions, progression | Diagnose injury or assert a workout happened |
| Movement | On-device landmarks and selected movement | Candidate reps, active intervals, confidence | Infer lifted weight or exact energy expenditure |
| Meal Vision | User-selected meal image | Candidate food items and questions | Commit nutrients without confirmation |
| Nutrition | Confirmed foods, preferences, workout plan | Meal ideas and nutrient-pattern insights | Diagnose deficiency from food logs |
| Skin | Comparable photos, routine and reaction notes | Visible trend and routine suggestion | Diagnose a skin condition |
| Hair | Comparable photos, routine and shedding notes | Visible trend and routine suggestion | Diagnose the cause of hair loss |
| Product | Catalogue, label, price, preferences | Alternatives with reasons and sources | Treat “natural” as proof of safety |
| Quality | Proposed response and structured facts | Approve, revise, or refer | Replace missing evidence with confident prose |

## Orchestration

1. The coordinator identifies the user's intent and the minimum specialist data needed.
2. Specialist tools retrieve confirmed records and create typed proposals.
3. Deterministic validators check allergens, contraindication flags, missing sources, numeric bounds, contradictory plans, and unsupported claims.
4. The quality step produces a safe, concise response or asks the user for a missing fact.
5. The system stores the inputs, versions, output, confidence, and user feedback for evaluation.

Use ordinary application functions for calculators, scheduling constraints, and catalogue lookup. The LLM performs language understanding and explanation. Add durable workflow infrastructure only if actual multistep jobs and retry requirements justify it.

## Proposal contract

Each agent returns a typed object with `proposal_type`, `actions`, `supporting_fact_ids`, `assumptions`, `confidence`, `requires_confirmation`, `safety_flags`, and `model_version`. A proposal lacking a supporting source cannot become a numeric user record. A rejected proposal records the reason without punishing the user.

## Guardrails

- Medical symptoms, injury, severe reactions, disordered-eating signals, or high-risk requests route to an appropriately worded professional-care recommendation.
- The coach uses neutral language around bodies, skin, and hair; it does not grade attractiveness.
- Do not infer protected or sensitive traits from photos unless strictly needed for a feature and explicitly consented to.
- Allergy and product-label conflicts fail closed: show uncertainty and ask the user to check the physical label.
- A photo is evidence of an image, not proof of exact intake, total workout completion, or treatment efficacy.
- Separate sponsored product placement from suitability ranking.

## Evaluations before release

Create a consented test set of real workflows, including mixed meals, regional foods, poor lighting, different Android devices, varied skin tones and hair textures, and camera occlusion. Measure item recognition, portion correction, rep error, false form cues, photo comparability, ingredient OCR error, hallucinated facts, and unsafe advice. Review failures by category and rerun the set after every model or prompt change.

