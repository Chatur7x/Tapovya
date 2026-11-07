# Decisions and open questions

## Decisions recorded

| Decision | Rationale |
|---|---|
| Android first | Camera, offline tracking and Health Connect are central to the experience |
| Kotlin and Compose | Native Android development with current platform tooling |
| Python and FastAPI backend | Practical AI orchestration and structured API services |
| One visible coach, specialist agents behind it | Consistent user experience and narrow agent responsibilities |
| User confirmation before nutrition facts | Food images cannot reliably establish ingredients and portions alone |
| On-device workout analysis where feasible | Low latency and lower exposure of private video |
| Tapovya as working name | User selected a Hindu/Sanskrit-inspired coined name; trademark clearance is pending |

## Inputs required before implementation or launch

1. **Launch country and languages.** Determines official trademark search, food/product data, retailers and local policies.
2. **Primary audience and age floor.** The current plan assumes adults; youth support would require a separate design and review.
3. **Budget and team size.** Determines schedule and provider choices.
4. **Initial Android device and OS support.** Choose from target-market data and test camera performance accordingly.
5. **Food catalogue and licensed product data.** Confirm coverage, permitted use, update frequency and costs.
6. **AI model provider and data-processing terms.** Evaluate privacy, quality, latency and cost with a representative dataset.
7. **Exact retention and deletion policy.** Align to the launch jurisdiction and selected processors.
8. **Final trademark, domain and Play Store name clearance.** Complete before public branding.

## Proposed first implementation ticket

Create the Android project and backend repository, establish CI, then implement an offline workout session from Today → Train → Complete → Progress. This gives the team a working vertical slice and exercises the chosen Android architecture before adding model integrations.

