# Tapovya: feature status and production readiness

Updated: 2026-12-16. This is a planning and verification note for the Android-first release. See [verified limits](implementation/limitations.md) for the evidence behind the current status. A passing build does not mean a feature has passed a physical-device test.

## December 16 implementation and Pixel checks

- The app now compiles and targets Android API 36 using Android Gradle Plugin 8.10.1 and Gradle 8.11.1. The debug build installed in place on Pixel 8a without clearing demo records.
- Room no longer uses destructive migration fallback; the version 1 schema is exported to source control. A future schema change must include and test an explicit migration.
- The unlisted-food form clears on cancel and uses a numeric keyboard. On Pixel, a 150 g custom item with user-entered nutrients was saved, shown in the daily total and detail view, then the temporary meal was deleted. The total returned to zero.
- The meal camera permission and capture-to-review path worked on Pixel. In offline mode the review is clearly marked as simulated. On the final installed build, backing out of review removed the temporary photo file; the meal was never saved.
- The Food screen no longer interprets a partial day of logged meals as an unusually low or high full-day intake.
- Pixel product checks: barcode and OCR camera modes opened; OCR returned to editable text. No real product label or barcode accuracy was measured. Android Back from barcode mode now returns to typed entry on the final installed build.
- Pixel skin capture reached its detail form. A discarded photo originally remained in private storage; the final installed build removed the temporary file after navigating back. Hair uses the same capture cleanup code, but its camera route has not been separately exercised.
- Production AI, retailer feeds, billing, server deployment, complete photo backup/restore and cross-device sync remain open. This update is an Android preview improvement, not a production release.

## Current position

Tapovya has a working native Android preview installed on a Pixel 8a. The core offline experience exists, but camera accuracy, data recovery, cross-device sync, and production operations remain open. The full product is not production ready. Earlier rough estimates of 75–85% for the Android offline foundation and 35–45% for the full product were judgment calls, not measured completion or test coverage.

The connected Pixel has exercised demo onboarding, meal correction and immediate daily-total refresh, product ingredient notes/history, workout set history, and skin-journal add/delete/comparison. The latest unlisted-food form compiled and installed but has not yet had a manual Pixel check. Android unit tests, debug APK build, and lint passed on 2026-12-14.

## Feature inventory

| Area | Available in the preview | Remaining for a dependable release |
|---|---|---|
| Today and progress | Dashboard, local summaries and trends that refresh from stored records | Check totals and dates against varied records; accessibility, empty states and performance on more devices |
| Training | Gym, home, calisthenics and martial-arts planning/logging; sessions, timers, sets, reps, effort, energy estimates and history | Test a full live workout and recovery after interruption; calibrate camera rep counting for supported moves; verify energy estimates and correction flows |
| Food | Manual meal logging, portions, totals, meal history and correction; user-supplied unlisted food; photo review flow | Manually check unlisted-food entry on Pixel; test camera/photo permissions and the full review flow; validate nutrition estimates and error handling |
| Product ingredients | Manual ingredients, local analysis notes, OCR/barcode entry and scan history | Test OCR/barcodes with real packages; improve ingredient coverage and evidence; retailer inventory, prices and ranked recommendations need an authorized data source |
| Skin and hair | Private photo/text journal, history, delete and comparison with conservative guidance | Test camera capture, repeat-photo comparison and photo retention/restore; avoid presenting visual changes as clinical diagnosis |
| Coach and AI | Preview guidance; connected model adapter exists behind consent/configuration | Evaluate a real provider, quality, latency, cost and failure behavior; label estimates and require user review; production integrations remain disabled |
| Accounts and sync | Backend accounts, device sessions, basic upload/import and export/delete endpoints | Complete cross-device edits, deletes, conflicts, pagination, photo transfer and full restore after reinstall |
| Health Connect | Consent placeholder | Implement and verify only if included in the launch scope |
| Billing and SaaS | Backend foundation | Plans, entitlement enforcement, billing, account recovery, hosting and operations are pending; no server is ready |

## Production milestones

### 1. Finish and verify the offline Android app

- [ ] Exercise every journey on the Pixel 8a with real records: workout start/pause/finish/correction, manual and photo meals, unlisted foods, product barcode/OCR, skin/hair capture and comparison, progress, settings, export and deletion.
- [ ] Check permission denial/regrant, airplane mode, app process death, restart, device rotation, low storage and large histories. Resolve data loss or blocked-flow defects.
- [ ] Test different screen sizes, large text, TalkBack, touch targets, contrast and reduced-motion behavior. Fix measured layout and performance issues.
- [ ] Verify nutrition and workout calculations against known examples. Show estimates, uncertainty and user-supplied values clearly.
- [ ] Complete local backup and restore of records **and photos**, and prove database migrations preserve existing user data.

**Exit condition:** all launch journeys pass on physical devices; no known data-loss bug; an offline user can export and restore their complete data.

### 2. Complete account sync and privacy controls

- [ ] Define conflict rules for concurrent edits, corrections and deletions; implement stable IDs, tombstones, paginated pulls and idempotent retries.
- [ ] Transfer and restore photos with explicit consent and appropriate storage protection. Verify two-device round trips, reinstall recovery and account deletion.
- [ ] Review data minimization, retention, encryption, access controls, logging and consent withdrawal. Keep sensitive images out of diagnostic logs.

**Exit condition:** two devices converge after offline edits and reconnect; a fresh install restores the expected records and photos without duplicates.

### 3. Secure and operate the server

- [ ] Provision the user's server, domain, HTTPS, database, private object storage, secret management and least-privilege access.
- [ ] Add automated encrypted backups and practice restore; set monitoring, alerting, health checks, incident steps and deployment rollback.
- [ ] Test rate limits, auth/session lifecycle, password reset and email verification, input/upload validation and abuse controls. Perform dependency, API and configuration security reviews against the deployed service.
- [ ] Run load and reliability tests for expected usage; set retention and deletion jobs.

**Dependency:** the owner has said the server is not ready yet. Local work can continue while provisioning waits.

### 4. Connect and evaluate real services

- [ ] Select an image-capable model and product data provider, obtain authorized credentials and data-use terms, and measure quality against a representative evaluation set.
- [ ] Keep uncertain food, ingredient and pose results reviewable and correctable. Set cost limits, timeout behavior and graceful offline fallbacks.
- [ ] Add retailer availability, prices and links only when reliable licensed feeds exist. If paid subscriptions launch, implement platform billing and server-side entitlement checks.

**Dependency:** production AI, retailer and billing integrations are intentionally disabled until providers are chosen.

### 5. Release and store readiness

- [ ] Update Android target API to the current Google Play requirement and retest behavior changes. As checked on 2026-12-14, new phone app submissions/updates require API 36: [Android target API policy](https://developer.android.com/google/play/requirements/target-sdk).
- [ ] Produce a signed release Android App Bundle, protect the signing key, verify 16 KB page support, and run closed testing with upgrade and rollback scenarios.
- [ ] Publish an accessible privacy policy and accurate data-safety disclosures; complete the Health apps declaration and review health claims: [Google Play health policy](https://support.google.com/googleplay/android-developer/answer/16679511).
- [ ] Prepare store listing, screenshots, support contact, terms, crash reporting, release notes and a staged rollout. Review live crash and performance data before broad rollout.

## Suggested launch sequence

1. **Offline Android release:** complete milestone 1 and the applicable store/privacy work from milestone 5. Keep cloud and shopping claims out of the listing until they work.
2. **Connected release:** complete milestones 2–4, then repeat security, privacy and release checks for the hosted flows.

The next concrete work item is a hands-on Pixel check of unlisted-food entry, followed by real camera/barcode/OCR/pose flow verification and fixes. The December Android changes are on GitHub `main` at `8d48e40`, but a new signed release has not yet been published.
