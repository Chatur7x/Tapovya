# Data, privacy, and safety

## Data ownership and provenance

The user can view, correct, export, and delete their records. Each record stores `source_type` (`user_confirmed`, `device_imported`, `camera_observed`, `ai_estimated`), source timestamp, unit, confidence where relevant, and revision history. Never silently replace a confirmed record with a later AI guess.

## Core entities

`User`, `Consent`, `Goal`, `Preference`, `TrainingPlan`, `WorkoutSession`, `ExerciseSet`, `MovementObservation`, `Meal`, `MealItem`, `Food`, `Product`, `ProductLabel`, `CareRoutine`, `CareCheckIn`, `PhotoAsset`, `Recommendation`, `AgentRun`, `Feedback`, `AuditEvent`.

Important relationships: a workout contains sets and optional observations; a meal contains confirmed items linked to food data; a care check-in links private images and products used; recommendations link to the facts that support them. Product labels are versioned because formulations change.

## Sensitive information

Workout history, dietary preferences, health data, face/scalp images, and user notes require strong access control. Encrypt data in transit and at rest; keep media private; use signed URLs that expire; restrict employee access; audit administrative access. Avoid raw photo/video in logs and analytics. Keep model training use off by default unless a separate, informed opt-in is designed.

## Permissions and retention

- Request Android camera permission only for capture features.
- Use the system photo picker for optional existing images where practical.
- Health Connect is optional and asks for only the data types a feature needs.
- Process live workout video on device when possible; do not retain raw video by default.
- Give separate controls for meal, skin, and hair photo retention and deletion.
- Define exact retention periods and deletion SLA before launch, based on the launch jurisdiction.

## Health and claims boundary

The app offers general wellness planning and tracking. It does not diagnose skin or scalp conditions, prescribe treatment, claim exact calories from images, or assert that a cosmetic ingredient is universally safe or harmful. Persistent pain, severe skin reactions, worrying skin changes, or significant hair loss should be discussed with a qualified professional. Product recommendations explain known facts and uncertainty.

## Safety validation

Allergies and dietary exclusions are hard filters when labels are reliable. Missing or conflicting label data triggers a physical-label check. Workout plans respect user-reported limitations and do not automatically increase load after missed sessions. Care suggestions avoid changing several products at once, making reactions easier to interpret.

## Deletion and portability

The app provides account export and deletion requests. Delete or de-identify database records, derived embeddings, cached thumbnails, and object-store media according to a documented process. Backups and third-party processors must be covered by the published retention policy. Test deletion end to end before beta launch.

