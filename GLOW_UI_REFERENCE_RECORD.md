# LiveScope Glow UI — Reference-to-UI Record

## Source and intent

| Field | Record |
|---|---|
| User intent | Implemented UI redesign for the existing Android app |
| Reference | User-provided Pinterest Glow UI search URL |
| Evidence quality | Limited: public Pinterest page loaded without readable pin imagery in the available browser; direction is therefore original and reference-inspired, not a claim about specific pins |
| Product task | Find TikTok LIVE accounts, inspect LIVE state, record approved sessions locally, and optionally back them up to Telegram |

## Visual observations

The Pinterest page exposed no reliable pin text or image evidence in this environment. The only trustworthy signal is the user's requested “Glow UI” direction. The implemented interpretation is intentionally original: deep dark surfaces, restrained cyan/violet/lime aurora accents, translucent-feeling semantic containers, generous rounded shapes, and motion used for status changes rather than decoration alone.

## Functional translation

| Visual signal | Product translation | Rejected literal interpretation | Accessibility/behavior constraint |
|---|---|---|---|
| Dark glow / aurora | Ambient accent colors behind the home hero and recorder surfaces | A full-screen neon background that competes with text | Semantic M3 roles remain the source of foreground/background contrast |
| Glass-like cards | Elevated/tonal M3 surfaces with large expressive shapes | Fake blur or low-contrast panels around controls | Text, focus, errors, and upload states remain legible without color alone |
| Status-tinted halo | Cyan for discovery, lime for healthy/ready, red for active/error | Using animation or color as the only LIVE/recording signal | Labels and icons continue to communicate status |
| Expressive motion | Existing visibility/content-size transitions retained and extended incrementally | Continuous motion behind lists or recording controls | Reduced-motion and large-text behavior remain future device-check items |

## Protected behavior and change record

| Field | Record |
|---|---|
| Protected paths/behavior | TikTools status checks, internal TikTok WebView route, Android MediaProjection approval, local recording persistence, WorkManager upload queue, encrypted Telegram configuration, Arabic resources and RTL flag |
| Finding | UI entry points and callbacks are wired in `LiveScopeApp.kt` and `RecorderScreen.kt`; recording/upload implementation is isolated under `recorder/` |
| Smallest safe change | Update centralized `Theme.kt` semantic colors, typography, and shapes only in this increment; do not alter navigation, callbacks, persistence, or upload code |
| Risk | Color contrast and perceived density need device verification in both themes and RTL; dynamic color remains opt-in |
| Validation | `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug`; inspect focused diff for protected-path changes |
| Reversal | Revert the single `feat: establish glow ui semantic foundation` commit |

## Evidence status

| Layer | Status | Notes |
|---|---|---|
| Repository/static | VERIFIED | Source cloned from `mohtiher3-afk/livescope-mobile`, branch `feature/glow-ui-foundation` |
| Build/test | PENDING | Run after theme change |
| Device visual/RTL/accessibility | NOT VERIFIED | No emulator/device visual pass available yet |
| Protected runtime flow | NOT VERIFIED | No real Telegram delivery or TikTools sandbox verification in this UI-only increment |
