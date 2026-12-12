# AGENTS.md

Guidance for AI coding agents (and humans) working on **Perfsentient** – an on-device Android app
that monitors phone performance and flags misbehaving apps (pop-up/after-call ads, overlay abuse,
hidden icons, background hogs, notification spam, …).

## Stack

| Concern            | Choice                                                                     |
|--------------------|----------------------------------------------------------------------------|
| Language           | Kotlin 2.4 (K2), JVM target 21                                             |
| UI                 | Jetpack Compose + Material 3 (BOM), adaptive `NavigationSuiteScaffold`     |
| Architecture       | Clean Architecture + MVVM, unidirectional data flow (`StateFlow` UI state) |
| Async              | Kotlin Coroutines & Flow                                                   |
| DI                 | Koin 4 (`koin-android`, `koin-androidx-compose`, `koin-androidx-workmanager`) |
| Persistence        | Room (KSP) for telemetry/reports, DataStore Preferences for settings       |
| Background work    | WorkManager (15-min vitals sampler + end-of-day report worker)             |
| Build              | Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`), convention plugins (`build-logic/`) |
| SDK levels         | `compileSdk`/`targetSdk` 37, `minSdk` 32                                   |
| Quality            | ktlint, Android Lint (`checkDependencies`), Kover coverage, R8 full mode  |

## Module map

```
app                    -> Application, MainActivity, root navigation, Koin graph assembly
core/common            -> (JVM) dispatchers, time provider, constants
core/model             -> (JVM) pure domain models – no Android imports
core/domain            -> (JVM) repository interfaces, use cases, detection heuristics (analysis/), scam lists (scam/), stalkerware list (spyware/), expected behaviours (expected/)
core/data              -> (Android) repository implementations, Room, DataStore, system data sources
core/designsystem      -> (Android) theme (light/dark/dynamic), animated components, behaviour copy
core/testing           -> (JVM) fakes, builders and rules shared by all unit tests
feature/report         -> Tab 1: daily report UI + ReportViewModel
feature/apps           -> Tab 2: every app flagged now/in the past, trust (whitelist) toggle + AppsViewModel
feature/parental       -> Parental help tab (only while parental mode is on): concerning apps for the child's age + ParentalViewModel
feature/settings       -> Last tab: permissions, report time, parental mode, appearance + SettingsViewModel
feature/monitoring     -> WorkManager workers, scheduler, notification + NotificationListenerService
```

Dependency rules (enforced by module boundaries):

- `feature:*` → `core:domain`, `core:model`, `core:designsystem`, `core:common`. **Features never depend on each other.**
- `core:domain` is pure Kotlin. It must not import `android.*`. It only depends on `core:model`/`core:common`.
- `core:data` implements `core:domain` interfaces. Nothing outside `app` depends on `core:data`.
- Cross-feature contracts (e.g. `MonitoringScheduler`) live as interfaces in `core:domain`; the implementing feature binds them in its Koin module.

## Conventions

- **Use cases**: one action per class, `operator fun invoke`, named `VerbNounUseCase`. ViewModels talk to use cases, never to repositories directly.
- **ViewModels** expose a single immutable `StateFlow<XUiState>` built with `stateIn(viewModelScope, WhileSubscribed(5_000), initial)` and one-off events via a `Channel`. Collect with `collectAsStateWithLifecycle()`.
- **Composables**: a stateful `XRoute` (gets the VM from `koinViewModel()`) wraps a stateless `XScreen(state, callbacks)`. Pass `Modifier` as the first optional parameter. No business logic in composables.
- **Dispatchers/time** are injected (`DispatcherProvider`, `TimeProvider`) – never call `Dispatchers.IO` or `Instant.now()` directly in domain/data code.
- **Strings** live in each module's `res/values/strings.xml`; use plurals for counts. No hard-coded user-facing text.
  The app is translated into Portuguese (pt-PT style, `values-pt`), French, Spanish, Italian, Romanian and German
  (`values-fr|es|it|ro|de`): every new or changed string must be updated in all six (Lint `MissingTranslation` is an error).
  Plurals need each language's categories: `one`/`many`/`other` for pt, fr, es, it; `one`/`few`/`other` for ro; `one`/`other` for de.
  Brand-only strings use `translatable="false"`. `generateLocaleConfig` exposes the languages in Android 13+ per-app language settings.
- **Parental catalogue**: concerning apps live in `core/domain/parental/ParentalAppCatalog` (verified package names, ages,
  concerns); every addition needs a source in `docs/parental-help-research.md`. Copy/icons are in `feature/parental`'s `ParentalPresentation.kt`.
- **Scam catalogue**: messaging/browser installers, remote-access apps and impersonated names live in
  `core/domain/scam/ScamSignalCatalog`; every addition needs a source in `docs/scam-signals-research.md`.
- **Known malware**: `core/domain/spyware/StalkerwareIndicators.kt` is generated from Echap's stalkerware-indicators
  (CC BY 4.0, keep the credit) by `scripts/update-stalkerware-indicators.py`; never edit it by hand. Play Protect verdicts
  come from `PlayProtectDataSource` (SafetyNet Verify Apps, IPC to Play services) and must degrade to an empty list.
  Rules and sources: `docs/known-malware-research.md`.
- **Expected behaviours**: well-known apps whose job explains a finding (SMS apps reading texts, watch companions reading
  notifications, password managers using accessibility) live in `core/domain/expected/ExpectedBehaviorCatalog`; they are
  only *suggested* for ignoring, never hidden automatically. Every addition needs a source in `docs/expected-behaviors-research.md`.
- **SMS Toolbox partnership**: `core/data/partner/ScamSignalsContract.kt` is a verbatim copy (only the package line
  differs) of SMS Toolbox's `domain/partner/ScamSignalsContract.kt`; change both together. Data flows one way
  (SMS Toolbox → Perfsentient), metadata only; never send anything to SMS Toolbox and never read from a copy that
  fails `PartnerCertificates`. `SmsPartnerLinks` in `core:model` must match the contract (a test checks).
- **Detection heuristics** go in `core/domain/analysis/detector`, implement `BehaviorDetector`, use thresholds from `DetectionThresholds`, are registered in `BehaviorAnalyzer.defaultDetectors` and **must** have unit tests (positive, negative and severity-escalation cases). Add UI copy/icon in `core/designsystem/behavior/BehaviorPresentation.kt`.
- Version numbers go in `gradle/libs.versions.toml` only. Shared build config goes in `build-logic` convention plugins, not copy-pasted into module scripts.

## Android best practices to keep

- **Edge-to-edge** is mandatory (target 35+): `enableEdgeToEdge()` + handle `WindowInsets` (`safeDrawing`) in every screen. Never hard-code status/navigation bar heights.
- **Adaptive layouts**: keep `NavigationSuiteScaffold`; do not lock orientation or resizability (ignored on large screens since Android 16).
- **Predictive back** is enabled (`enableOnBackInvokedCallback`). Use `BackHandler`/`PredictiveBackHandler`, never override `onBackPressed`.
- **Permissions**: request at the moment of use with a clear rationale; special accesses (usage access, notification access) are deep links to system settings. Re-check grants on `ON_RESUME`.
- **Privacy**: everything is on-device. The manifest *removes* `INTERNET`; do not add network libraries. `QUERY_ALL_PACKAGES` and `PACKAGE_USAGE_STATS` require Play Console declarations – keep their use tied to the core purpose.
- **Background work**: WorkManager only (no long-running foreground services). Respect battery – sample cheaply.
- **R8**: release builds are minified + resource-shrunk. Libraries ship `consumer-rules.pro`; anything reflective/serialised must have keep rules. Always verify `./gradlew assembleRelease` after adding dependencies.
- **Accessibility**: content descriptions for meaningful icons, 48dp touch targets, sufficient contrast in both themes.
- **Performance**: stable/immutable UI models, `key`s in lazy lists, heavy work off the main thread (`withContext(dispatchers.io)`).

## Quality gates (must pass before opening a PR)

```bash
./gradlew ktlintFormat                    # auto-format
./gradlew ktlintCheck :app:lintDebug      # style + Android Lint (warnings are fixed, not baselined)
./gradlew test testDebugUnitTest          # all unit tests
./gradlew koverVerify :core:domain:koverVerify   # coverage: >=50% total, >=90% domain
./gradlew assembleDebug assembleRelease   # compiles, R8 release works
```

- Every new use case, detector, mapper and ViewModel needs unit tests. Prefer fakes from `core:testing` over mocks; use `MainDispatcherRule` + Turbine for flows; create ViewModels lazily (after the rule installs `Dispatchers.Main`).
- Coverage is measured with Kover (`build/reports/kover/html/index.html`). Do not lower thresholds – add tests instead.
- Lint must stay at zero errors **and** zero warnings; suppress only with a justification comment.
- The `KoinGraphTest` verifies the DI graph – update it if you add constructor types that are provided outside Koin.

## CI

`.github/workflows/ci.yml` runs four **parallel** jobs on every PR: compile (debug + R8 release),
unit tests (+ the Play upload script tests), coverage (summary in the job page + threshold check)
and lint. PRs follow `.github/pull_request_template.md` (ticket, description, how to test).

Releases (see [store-listing/publishing.md](store-listing/publishing.md)):

- `.github/workflows/release.yml` runs on every merge to `main`: bumps the patch `versionName`
  (commit `[skip ci]` back to `main`), builds the signed APK + AAB, verifies the release manifest
  has no `INTERNET`, and creates GitHub release `vX.Y.Z`. Do **not** bump `versionName` by hand in PRs.
- `versionCode` is derived from `versionName` (`major*10000000 + minor*100000 + patch*100 + build`).
- Google Play upload (`release.yml` internal track + manual `publish-play-store.yml`) is **enabled** and
  uses the `PLAY_STORE_SERVICE_ACCOUNT_JSON` secret; setting the repository variable
  `PLAY_STORE_UPLOAD_ENABLED` to `false` pauses it.
- Pin third-party GitHub Actions to a commit SHA with the tag in a comment.

## Gotchas

- AGP 9 has built-in Kotlin support: do **not** apply `org.jetbrains.kotlin.android`.
- Adaptive launcher icons must stay in `mipmap-anydpi-v26` (AAPT2 requirement) – lint is configured to accept it.
- `UsageStatsManager`/`NetworkStatsManager` return nothing until Usage access is granted; data sources must degrade gracefully (return empty lists, never crash).
