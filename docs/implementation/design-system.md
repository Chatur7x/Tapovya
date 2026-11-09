# Tapovya — Design & motion system

## Palette (dark-first)

| Token | Hex | Use |
|---|---|---|
| `Bg` | `#090A0A` | App canvas (near-black) |
| `Surface` | `#121313` | Cards, bars |
| `SurfaceHigh` | `#191B1B` | Raised surfaces |
| `Outline` | `#2A2E2E` | 1dp borders |
| `TextPrimary` | `#F2EFE6` | Warm off-white text |
| `TextSecondary` | `#9BA0A0` | Muted gray text |
| `Accent` | `#C8F36A` | Electric lime — primary actions, data emphasis |
| `OnAccent` | `#10130A` | Text on accent |
| `Danger` / `Warn` / `Info` | `#FF6B5E` / `#E8C468` / `#8FD0E8` | Allergens / estimates / guidance |

Light mode is fully supported (darker lime `#5E7F16` for contrast); dark is the reference.

## Typography (bundled fonts, SIL OFL 1.1)

- **Chakra Petch** (Regular/Medium/SemiBold/Bold) — display & headlines.
- **Geist** (Light→Bold) — body & titles.
- **Geist Mono** (Regular/Medium/Bold) — labels, data, numerals.

Style scale lives in `core/theme/Type.kt`: `displayLarge` 44sp down to `labelSmall` 10sp
with wide tracking. Large numerals for stats (`StatBlock`).

## Shape, spacing, borders

- 8dp spacing base; section gaps 12–16dp.
- Corner radii: 4 / 8 / 12 / 16 / 24dp only (`Shape.kt`).
- 1dp borders on every card (`TapCard`); no shadows; no gradient fills.
- Charts use a restrained 4-color set (`Chart1..4`).

## Components (`core/ui/Components.kt`)

`TapPrimaryButton` (48dp, lime), `TapSecondaryButton` (48dp, outlined), `TapCard`,
`SectionHeader` (uppercase mono), `StatBlock`, `Badge` (+`GroundingBadge`,
`ConfidenceMeter`), `EmptyState`, `LoadingState`, `ErrorState` (with retry),
`QuietNote` (uncertainty copy), `TopBarScaffold`, `CameraCaptureScreen`
(shared framing-guide capture).

## Motion tokens (`core/theme/Motion.kt`)

| Token | Value | Applies to |
|---|---|---|
| `PRESS_MS` | 100 | Press feedback (80–140 spec) |
| `FAST_MS` | 180 | Exits |
| `NORMAL_MS` | 240 | Screen transitions (fade + 1/4-width slide) |
| `SLOW_MS` | 300 | Large surfaces |
| `STAGGER_MS` | 40 | Dashboard reveal (initial entry only) |

Easings: standard `cubic-bezier(0.4, 0, 0.2, 1)`, emphasized `(0.2, 0, 0, 1)`.
No looping decorations; charts reveal once after data loads (`animateFloatAsState`);
timer/rest-ring updates are immediate. Compose collapses all animations when the
system animator-duration scale is 0 (Reduce Motion).

## States designed for

First-run, permissions denied (with manual fallback), empty, loading, offline
(everything works — data is local), partial AI result, low confidence (visible meter),
error + retry, success. Copy distinguishes **logged / estimated / confirmed /
camera observed**, never "verified".

## Accessibility

48dp minimum touch targets (steppers, buttons, shutter), content descriptions on all
icon-only controls, TalkBack-friendly stat blocks (e.g., confidence read as
"Confidence medium (62 percent)"), dynamic type via sp units, AA-contrast palette,
reduced-motion respected.
