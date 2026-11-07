# Delivery roadmap

The schedule is a planning estimate for a dedicated team. Dates start when the team, market, and data sources are chosen.

| Phase | Duration | Deliverable | Exit gate |
|---|---:|---|---|
| 0. Discovery | 2–3 weeks | Audience interviews, launch market, journeys, brand clearance, clickable design | Users understand the daily value; legal name review completed |
| 1. Foundation | 4–5 weeks | Native Android shell, onboarding, auth, Room, sync, API and database | Core records survive offline and sync safely |
| 2. Daily loop | 5–6 weeks | Training, meal photo correction, guided care photos, Today plan | A user completes a week without staff help |
| 3. Coach | 3–4 weeks | Coordinator and specialist proposals, weekly review, quality checks | Evaluations pass and recommendations cite their inputs |
| 4. Private beta | 4–5 weeks | Device testing, catalogue fixes, privacy review, accessibility work | Critical safety issues resolved; retention and deletion verified |
| 5. Public release | 2–3 weeks | Store listing, support flow, monitoring, staged rollout | Crash and sync metrics stable under rollout |
| 6. Expansion | Ongoing | Product scanner, Health Connect, rep counting, retailer links | Each feature has a specific quality gate |

## Milestone 1: vertical slice

Build one end-to-end path: set a goal → receive a workout → record it → photograph and confirm a meal → take one guided care photo → receive a weekly summary. This tests the product and architecture before polishing every module.

## Dependencies

The launch market determines food data, product catalogue, retailer integrations, language, and privacy/legal details. Rep counting depends on exercise-specific labelled data and real-device testing. Product recommendations depend on accurate, current labels. Skin/hair trends depend on consistent image capture.

## Team assumption

Product lead, designer, two Android engineers (one strong in camera), two backend/AI engineers, one ML/vision engineer, QA support, and part-time qualified nutrition and dermatology reviewers. A smaller team can deliver a narrower first release over a longer period.

## Release gates

- No unresolved critical allergy or ingredient errors.
- No unsupported diagnostic claims in evaluated coach outputs.
- Clear source labels on food, calories, and camera observations.
- Offline workout and meal logs recover after network loss.
- Photo export/deletion and permission withdrawal work end to end.
- Camera performance is measured on representative low, mid, and high-end Android phones.
- Accessibility checks cover capture alternatives, readable text, touch targets, and screen readers.

## Post-launch learning

Review weekly plan completion, 4-week retention, time to log, correction rates, agent acceptance, model cost per successful task, support requests, and user trust feedback. Expand the feature with strongest demand and validated quality, not simply the most impressive demo.

