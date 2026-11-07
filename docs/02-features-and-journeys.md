# Features and user journeys

## Navigation

**Today · Train · Eat · Discover · Progress · Coach** with profile and privacy settings. Discover may launch in release 2; its entry point can remain hidden until catalogue quality is ready.

## Onboarding

Collect goals, training experience, weekly availability, equipment, preferred activities, food preferences, allergies, budget, existing skin/hair products, and optional health constraints. Explain why each input is requested. Permit skipping sensitive fields. Ask for camera and Health Connect access only at the moment the relevant feature is used.

**Acceptance:** a user can create a basic plan without sharing photos, body measurements, or wearable data.

## Today and coaching

Show today's workout duration and equipment, meal ideas, care routine, and at most two priority actions. Offer a quick change such as “20 minutes only,” “no gym today,” or “I cannot cook.” Each change updates the plan with a short reason. Weekly review compares completed actions to planned actions and asks for feedback before changing goals.

**Acceptance:** a missed day results in a sensible next plan, without punishment or automatically doubling workload.

## Training

### Gym

Routines and substitutions; exercise demos; sets, reps, load, rest, effort, notes, active/elapsed time, volume, and personal records. Previous values appear while logging. An optional wearable may supply heart rate and an energy estimate.

### Home and calisthenics

Filter by equipment, space, and time. Skill paths have prerequisites and a progression history. For camera-supported movements, show candidate rep count and confidence, then let the user correct it. Do not mark an entire workout “verified” because a few movements were visible.

### Karate and other sports

Start with session timer, drills, rounds, intensity, and notes. Sport-specific computer vision is a later research task.

**Acceptance:** users can finish and save any session entirely manually and offline. Calorie burn is labelled as estimated, with a displayed source.

## Food

Take or upload a meal photo, scan a barcode, speak, or type. AI proposes items; ask about portion, oils, sauces, recipe ingredients, and leftovers when material. Match confirmed items to a documented food database. Save calories and nutrients with source and estimate quality. Support repeated meals, recipes, dietary preferences, and simple meal suggestions.

**Acceptance:** nothing inferred from a meal photo becomes a confirmed food entry until the user reviews it. Unknown foods remain unknown rather than receiving invented nutrient values.

## Skin and hair

Provide capture guides for consistent angle, distance, lighting, focus, and area. Store photos privately. Compare like-for-like images, product routine, user-reported symptoms/reactions, and adherence over weeks. Avoid daily appearance scoring that encourages overinterpretation of normal variation. Show visible trends with capture quality.

**Acceptance:** low-quality images request a retake; the user can still save a personal note. The app does not diagnose acne, scalp disease, or hair loss cause from a photo.

## Product discovery

For packaged food, show serving size, energy, protein, fibre, added sugar and sodium where available, ingredients, allergens, price, and alternatives. For skin/hair products, show the ingredient list, intended use, relevant user preferences and known reactions, and patch-test guidance. Show data source and when the catalogue entry was last verified. “Natural” or “chemical-free” is not a safety rating.

**Acceptance:** an allergen match blocks a positive recommendation; missing label data is shown as missing. The user can compare two products without a single opaque score.

## Cross-area examples

- A user with only 20 minutes gets a shorter home workout and keeps their progression history.
- A meal image shows rice and curry; the app asks for approximate portions and cooking oil before calculating.
- A user reports irritation after a new cleanser; the coach suggests stopping that product and seeking professional help if the reaction is severe or persists.
- A product recommendation explains its price per serving and how it fits a user-defined food preference.

