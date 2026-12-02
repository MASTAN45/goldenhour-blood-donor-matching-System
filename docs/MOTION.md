# Motion System — GoldenHour (`frontend/src/motion/`)

GoldenHour uses `framer-motion` backed by a single token, hook, and primitive system in `frontend/src/motion/` so every interaction stays calm, responsive, medically trustworthy, and strictly 60 fps on mid-range devices.

## Architecture

| Module | Exports | Responsibility |
|---|---|---|
| `src/motion/tokens.js` | `DURATIONS`, `EASINGS`, `SPRINGS`, `FORBIDDEN_ANIMATED_PROPS` | Timing scale (`90 / 160 / 240 / 420 ms`, reduced `110 ms`), cubic-bezier curves, and spring tuning |
| `src/motion/hooks.js` | `useReducedMotionSafe`, `usePageVisible`, `useCountUp`, `useInViewReveal` | OS + Framer reduced-motion sync, tab visibility pause, 1%-overshoot counters, reveal-once IntersectionObserver |
| `src/motion/variants.js` | `getPageTransition`, `getStepSlideVariants`, `getModalBackdropVariants`, `getModalLiftVariants`, `getToastArcVariants`, `getListItemVariants`, `getPopoverUpVariants`, `getShakeKeyframes` | GPU-only (`transform` & `opacity`) transition variants |
| `src/motion/primitives.jsx` | `GoldenMotionProvider`, `PageTransition`, `CountUpNumber`, `BloodDropGauge`, `RequestLifecycleDiagram`, `EcgPulseBadge`, `SuccessMoment`, `MagneticCta` | Shared clinical motion components & app `<MotionConfig reducedMotion="user">` |

---

## Hard Safety & Clinical Rules

1. **Zero Delay on Critical Actions**: `Accept`, `Decline`, `Withdraw`, `Confirm donation`, and `Sign In` buttons render immediately with no entrance opacity/scale fade or wind-up blocking input; feedback (`SuccessMoment`, toast arc, tracker fill) plays **after** the user action.
2. **`prefers-reduced-motion: reduce`**: Global `<MotionConfig reducedMotion="user">`, `useReducedMotionSafe()`, `motion-safe:` Tailwind classes, and CSS `@media (prefers-reduced-motion: reduce)` disable springs, parallax, shakes, pulses, and infinite loops, leaving only opacity transitions `<= 120 ms`.
3. **Tab-Hidden Pauses**: `usePageVisible()` pauses ambient loops (`AuroraBackground` blob drift, `Login` droplet pulse, `MapView` donor/critical CSS rings, `JaanuWidget` launcher pulse, `EcgPulseBadge`) whenever `document.hidden` is true.
4. **GPU-Composited Properties Only**: Animations only mutate `transform` (`x`, `y`, `scale`, `scaleX`, `scaleY`), `opacity`, or SVG path properties (`strokeDashoffset`). Animating `width`, `height`, `top`, `left`, or `margin` is prohibited and enforced by unit tests (`src/test/motionSystem.test.jsx`).
5. **Meaning Paired with Text/Icons**: Every animated gauge, toggle, and badge pairs motion with explicit status labels (`On`/`Off`, percentages, status text).

---

## 10 Principles & Pattern Catalog

| Principle | Implementation & Surfaces |
|---|---|
| **01 Squash & Stretch** | Alerts `On`/`Off` switch thumb (`donor/Dashboard.jsx`), `<BloodDropGauge>` fill settle (`donor/Dashboard.jsx`, `RequestTracker.jsx`), `CreateRequest` blood group chips, `JaanuWidget` launcher press |
| **02 Anticipation** | `Withdraw`, `Cancel Request`, `Reject`, and `Suspend` modals lift gently (`getModalLiftVariants`); `JaanuWidget` panel eases down 4 px before rising (`y: [4, -2, 0]`). **Skipped on Accept / Decline / Sign In per Hard Rule 1** |
| **03 Staging Focus** | Blurred dark backdrop (`backdrop-blur-md`) behind all modals & mobile bottom sheets; critical alert distance/hospital spotlight; active selection ring on `NearbyRequests` |
| **04 Pose to Pose** | Gliding `scaleX` step bar + directional slide transitions in `DonorWizardNew`, `HospitalWizardNew`, `CreateRequest`, and `AdminCsvImport`; `<RequestLifecycleDiagram>` chips (`Open → Partially filled → Filled → Fulfilled`) |
| **05 Follow Through** | `ToastProvider` arc slide-in overshoot & rest; `useCountUp` 1% settle overshoot (`DonorDashboard`, `HospitalDashboard`, `AdminOverview`); `<SuccessMoment>` check ripple (zero confetti/exclamation marks); staggered list settle |
| **06 Slow In, Slow Out** | Shared `[0.2, 0, 0, 1]` and `[0.4, 0, 0.2, 1]` easings across `Layout`/`AdminLayout` route fades, bottom sheets, `FAQ` accordions, and `AccountBlock` popovers |
| **07 Moving in Arcs** | Curved `flyTo` (`easeLinearity: 0.25`) in `MapView`; curved toast entrance (`getToastArcVariants`); `gh-marker-drop` pin reveal |
| **08 Secondary Action** | `<EcgPulseBadge>` next to `CRITICAL` badges (`NearbyRequests`, `HospitalDashboard`, `AdminRequests`); donor dot pulse ring (`MapView`); `Login` logo breath; `JaanuWidget` pulsing heart on `about-2` story reply; counter completion indicator |
| **09 Snappy Timing** | 90–160 ms hover/focus feedback; sliding shared `layoutId` active pill in `Layout`, `AdminLayout`, and `MyResponses` filter tabs |
| **10 Exaggerated Feedback** | Spring horizontal error shake (`getShakeKeyframes`) on `Login`, `DonorWizardNew`, `HospitalWizardNew`, and `CreateRequest`; calm `<SuccessMoment>` on `AcceptedRequestView`, filled `RequestTracker`, and completed `AdminCsvImport` |
| **Extra Patterns** | Magnetic CTAs strictly on auth screens (`Login`, `Register`); `AuroraBackground` drift (visibility/reduced-motion aware); `LazyMotion`/route lazy loading (`MapView`, `Credits`, role dashboards); viewport reveal hooks (`useInViewReveal`) |
