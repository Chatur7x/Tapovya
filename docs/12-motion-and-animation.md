# Motion and animation specification

**Status:** Design specification for the Android frontend. The [Heka reference](https://useheka.com/) informs the restrained, high-contrast visual rhythm. These motion rules are Tapovya's own: they prioritize understanding, camera feedback, and calm use during training and personal care.

## Motion goals

1. **Orient:** show where a screen or sheet came from and where it goes.
2. **Confirm:** make a logged action, correction, or saved photo visibly complete.
3. **Explain change:** reveal a new plan or trend without implying false precision.
4. **Stay out of the way:** no ambient motion behind live camera, food review, or progress photos.

## Motion tokens

| Token | Duration | Curve / behaviour | Use |
|---|---:|---|---|
| `instant` | 0–90 ms | snap/linear | Focus, pressed state, camera landmark response |
| `quick` | 120–180 ms | ease-out | Chips, check marks, small state changes |
| `standard` | 220–300 ms | emphasized ease-out | Screen content and bottom sheets |
| `deliberate` | 350–450 ms | soft spring, no bounce | Weekly plan reveal and progress chart update |
| `stagger` | 35–50 ms/item | capped at 4 items | Initial dashboard card reveal only |

Use a high-damping spring for physical elements that may be interrupted, such as a draggable sheet. Use a fixed tween for fades and chart reveals. Avoid elastic bounce in health metrics; bounce can make measurements feel celebratory or more certain than they are. Android Compose supports both interruptible springs and duration-based tweens. [Compose animation guidance](https://developer.android.com/develop/ui/compose/animation/quick-guide).

## Screen-by-screen choreography

| Screen/flow | Trigger | Animation | Duration | Critical rule |
|---|---|---|---:|---|
| App open | First frame | Static shell appears; Today content fades up 8dp | 240 ms | No splash animation delaying use |
| Bottom navigation | Tap | Destination crossfade with 8dp vertical entrance; active icon colour shift | 180–240 ms | Preserve scroll position per tab when returning |
| Today cards | First visit of session | Hero, then up to three cards fade/translate in | 240 ms + stagger | Never replay on every back navigation |
| Change plan | User request | Old plan holds while loading; changed rows highlight, then settle | 250–350 ms | Explain what changed in text |
| Workout start | Tap Start | CTA becomes active timer; session header expands | 250 ms | Timer starts from monotonic clock, not animation completion |
| Rep detected | Valid state-machine event | Count increments and flashes once | 100–160 ms | No pulse for low-confidence candidate |
| Set completed | Tap / confirmed count | Check draws, row condenses, rest timer appears | 180–260 ms | Numeric data changes immediately |
| Camera quality | Lighting/pose status change | Border colour and short text transition | 120 ms | Avoid flicker with hysteresis and sustained status |
| Meal analysis | Server response | Skeleton stops; candidate items reveal together | 220 ms | Never imply data is confirmed |
| Meal correction | Portion/item edit | Nutrient preview interpolates once | 180–250 ms | Keep units and final value readable |
| Meal saved | Confirm | Check mark and concise toast | 180 ms | Do not celebrate calories or food restrictions |
| Skin/hair capture | Shutter | Brief neutral shutter veil, then still preview | 120–180 ms | No beauty filter or automatic smoothing |
| Photo comparison | User drags divider | Direct 1:1 drag tracking | Frame synced | No animated morph between dates |
| Progress chart | Change period | Bars/line interpolate from prior values | 300–400 ms | Axis and units remain visible; no misleading overshoot |
| Coach proposal | New proposal | Card expands, rationale follows | 250–320 ms | Accept/Edit/Decline visible without waiting |
| Error/offline | Failure | Inline status appears without screen shake | 150 ms | Preserve user input |

## Live camera and workout feedback

Video remains the visual anchor. Render pose landmarks only if they improve framing or count comprehension; do not cover the body with constant animated skeleton effects. Show a small `IN FRAME`, `MOVE BACK`, or `LOW LIGHT` status with an icon and text. Stabilize status over several frames so small tracking fluctuations do not cause flashing. Camera rep counts are derived from a movement-specific state machine, not directly from animation frames. If confidence drops, freeze the count and offer a correction control.

Haptics: one light confirmation for a saved set or rep milestone; a distinct gentle pattern for session completion. Never vibrate for every frame or every low-confidence detection. Audio cues and haptics are independently optional.

## Loading and uncertainty

For operations under roughly 300 ms, avoid a spinner. For longer analysis, show a stable progress state: “Looking at your meal” followed by “Confirm the portions.” Do not animate fake percentages. A skeleton represents loading only, never a calculated value. Timeouts lead to manual entry or retry with existing input intact.

## Reduced motion and accessibility

Respect Android's animator duration scale and the user's reduced-motion preference. At zero scale, use immediate state changes; keep labels, check marks, toasts and focus movement. Disable parallax, stagger, chart interpolation, animated camera overlays and decorative texture motion. Ensure TalkBack announces the final state once instead of each animation frame. Motion must not be the only signal of success, error, uncertainty, or selection.

## Performance budget

Target smooth animation on representative low, mid and high-end launch devices. Prefer alpha and translation over animating large blur, shadows, or full-screen gradients. Keep image decoding, model inference and network work off the UI thread. During live camera analysis, prioritize preview and input responsiveness over decorative animation. Measure frame time and dropped frames during navigation, capture, and chart interactions; Android identifies frames exceeding the display budget as jank. [Android rendering guidance](https://developer.android.com/topic/performance/issues/render).

## Compose implementation map

| Motion | Compose primitive |
|---|---|
| Single colour/alpha/value | `animate*AsState` |
| Content entering/leaving | `AnimatedVisibility` |
| Swapping content | `AnimatedContent` or `Crossfade` |
| Expanding plan / detail | `animateContentSize` |
| Coordinated card state | `updateTransition` |
| Draggable bottom sheet | Material 3 sheet with interruptible spring behaviour |

Centralize durations and easing in a small `TapovyaMotion` object. State should describe **what is true** (loading, candidate, confirmed, error); animations are a presentation of the state transition. Never make an animation callback the source of a saved health record. [Compose animation APIs](https://developer.android.com/develop/ui/compose/quick-guides/content/video/animation-in-compose).

## Acceptance tests

- Navigation remains usable during and after rapid repeated taps.
- All transitions complete or snap correctly at Android animation scale 0, 0.5, 1 and 2.
- Low-end device camera preview stays responsive while rep status changes.
- A meal saved during a transition appears exactly once in daily totals.
- TalkBack announces state changes without repeated per-frame announcements.
- Progress photos are never filtered, morphed, or auto-enhanced for comparison.

