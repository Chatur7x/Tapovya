# Quality, evaluation, and launch

## Test strategy

| Layer | Required checks |
|---|---|
| Android | Unit checks for workout timers, rep state machine, data mapping and offline queue; UI tests for capture alternatives and permissions |
| API | Auth/ownership, validation, idempotency, calculation, pagination and deletion integration tests |
| Data | Migration tests; product-label versioning; export and deletion completeness |
| AI | Golden cases, human-reviewed failures, schema compliance, factual grounding and safety checks |
| Device | Low/mid/high Android phones, different cameras, battery/thermal behaviour, poor network and offline use |
| Accessibility | Screen reader, text scaling, contrast, touch targets, camera-free paths |

The most important end-to-end tests are: complete a workout offline and sync later; correct a meal-photo analysis before nutrients are calculated; reject an allergen-bearing product; compare skin/hair photos with different lighting; delete an account and verify all private media is removed according to policy.

## Model evaluation sets

Build consented datasets with labels and explicit demographic/device coverage. Track food item precision/recall, portion error after clarification, OCR ingredient error, rep false positives/negatives, form-cue false positives, photo quality rejection, and unsafe or unsupported claims. Report per category and subgroup rather than hiding failure in a global average. Retest before each model change.

## Beta operations

Use staged rollouts and feature flags. Monitor crashes, API errors, sync backlog, photo upload failures, p95 response time, model cost, correction rates, and critical safety reports. Provide a visible in-app error report and support route. A kill switch can disable an unreliable AI feature while preserving manual tracking.

## Launch checklist

- Trademark and app-store name clearance in the selected launch market.
- Legal review of privacy notice, terms, health claims, minors policy and third-party processors.
- Current food and product data with attribution and licensing confirmed.
- Security review of auth, object storage, signed URLs, logging and access controls.
- Export, correction and deletion tested end to end.
- Specialist review of training, nutrition and skin/hair guidance.
- App-store listing accurately describes estimates and supported camera exercises.
- Staged rollout plan, support owner, incident response and rollback owner assigned.

## Definition of launch-ready

A representative adult user can finish the seven-day loop with or without camera permissions; all saved numbers have provenance; critical allergy and privacy checks pass; device tests reveal no unresolved blocker; and the team can detect, disable and correct a failing agent or model.

