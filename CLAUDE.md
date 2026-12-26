# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project context

Asteroid Radar is a Play-Store-published Android app (internal track) tracking NASA Near Earth Objects. Single-module, **Jetpack Compose UI + Navigation Compose** (migrated off Fragments/Data Binding in Phase 9), Hilt DI, offline-first via Room, daily background refresh via WorkManager. Default package is `com.tarek.asteroidradar`. The Architecture section below reflects the current Compose/Hilt/Room/kotlinx.serialization stack; when in doubt, trust the source and `IMPROVEMENT_PLAN.md`.

**Roadmap and ongoing improvements** live in [`docs/IMPROVEMENT_PLAN.md`](docs/IMPROVEMENT_PLAN.md) — phased modernization (Gradle Kotlin DSL → convention plugin → quality tooling → toolchain bump → Hilt → R8 → tests + Kover → edge-to-edge → Compose → buildHealth → kotlinx.serialization → ongoing). The plan's "Current shipping state" section is the load-bearing handoff — read it first when starting a session. Live on Play Internal is `v4.1.1-INTERNAL` (Pixel-verified 2026-08-08); version-of-record on `master` is `v4.1.3-INTERNAL` — the APOD endpoint-migration fix (#346/#347, NASA moved APOD off `api.nasa.gov/planetary/apod`) plus the 2026-11/2026-12 dep/toolchain sweep (Kotlin 2.5.0, AGP 9.5.3, Compose BOM 2026.12.00, KSP 2.3.16, Hilt 2.61, Firebase BoM 35.3.0), device-smoked 2026-12-26 and tagged. PRs should reference the relevant phase.

## Build, test, run

Single-module Android Gradle project. JDK 17, Kotlin 2.5.0, AGP 9.5.3, `compileSdk` 37.1 (`compileSdk = 37` + `compileSdkMinor = 1`), `targetSdk` 36, `minSdk` 26. (Toolchain versions live in `gradle/libs.versions.toml`; SDK levels in the `asteroidradar.android.application` convention plugin.)

```bash
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # signed release APK (needs keystore env vars, see below)
./gradlew bundleRelease          # signed AAB for Play Store
./gradlew test                   # all unit tests (JVM)
./gradlew connectedAndroidTest   # instrumented tests (needs device/emulator)

# Run a single unit test class or method
./gradlew :app:testDebugUnitTest --tests "com.tarek.asteroidradar.ExampleUnitTest"
./gradlew :app:testDebugUnitTest --tests "com.tarek.asteroidradar.ExampleUnitTest.someMethod"
```

There is no separate lint step in CI; use `./gradlew lint` locally if needed.

## Required configuration

`app/build.gradle.kts` reads these from env vars first, then falls back to `local.properties`:

- `NASA_API_KEY` — required for both debug and release; injected as `BuildConfig.NASA_API_KEY`.
- `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — required only when running `assembleRelease` / `bundleRelease`. The keystore must be PKCS12 (`storeType "PKCS12"` is hard-coded in `signingConfigs.release`).

`local.properties` is gitignored; do not commit secrets there to git.

## Versioning and tags

Version is computed in `app/build.gradle.kts` from four fields at the top:

```
versionMajor / versionMinor / versionPatch / versionClassifier
versionCode = minSdk*1_000_000 + major*10_000 + minor*100 + patch
versionName = "<major>.<minor>.<patch>-<classifier>"
```

Bump these — not `versionCode`/`versionName` directly — when cutting a release.

SemVer with this app-shipped lens:

| Bump | When |
|---|---|
| **MAJOR** (`vX.0.0`) | Breaking for users — `minSdk` bump, complete UI rewrite, removed feature, or a toolchain migration that forces every fork to follow (Kotlin major, AGP major, etc.) |
| **MINOR** (`v1.X.0`) | New user-visible feature (a new filter, a new screen, new data source) |
| **PATCH** (`v1.0.X`) | Bug fixes, dep bumps, internal refactor — most Phase 0–3 PRs land as PATCH |

The classifier suffix maps cleanly to Play tracks:

| Classifier | Play track |
|---|---|
| `-INTERNAL` | Internal testing |
| `-ALPHA` | Closed alpha |
| `-BETA` | Open beta |
| `-RC` | Production rollout candidate |
| (none) / `-RELEASE` | Production |

**Conventions:**

For the step-by-step release runbook (how to cut a signed build, tag naming rules, required secrets, troubleshooting), see [`docs/RELEASING.md`](docs/RELEASING.md). The points below are the policy summary.

- Bump `versionMajor/Minor/Patch` in `app/build.gradle.kts` as part of the PR that earns the bump, so the version-of-record on `master` always reflects what's there. Doc/CI/dep-bump-only PRs skip the bump.
- Cut a tag only when actually shipping a build — phases can stack into a single tag. e.g. Phases 4 + 5 + 6 ship as one `v2.0.0-INTERNAL` once the toolchain + DI + R8 rewrite is on a device, not three separate cuts. The version field tracks the work; the tag tracks shipments.
- When we tag, the release workflow runs: signed APK + AAB build, GitHub Release with auto-generated notes, AAB attached as a workflow artifact (Play Store upload stays manual).
- Tag names containing `INTERNAL`, `alpha`, `beta`, `rc`, or `RC` auto-flag as pre-release.

`.github/workflows/release.yml` runs on tags matching `v*`:

1. **Validates** that `vMAJOR.MINOR.PATCH` (classifier ignored) matches `versionMajor/Minor/Patch` in `app/build.gradle.kts`. Mismatch fails the workflow before building. Always update `build.gradle.kts` and commit before tagging.
2. Runs unit tests, decodes `KEYSTORE_BASE64` to a temp `.jks`, builds signed APK + AAB.
3. Attaches the APK to the GitHub Release; uploads the AAB as a workflow artifact (Play Store uploads are manual).

Required GitHub secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `NASA_API_KEY`.

PRs targeting `master` run `.github/workflows/build_pull_request.yml`. The workflow has two jobs:

1. **`detect`** (~10s) — diffs the PR against its base ref and emits `code=true|false` based on whether anything outside the docs allowlist (`*.md`, `docs/`, `LICENSE`, `.gitignore`) changed.
2. **`build`** — `needs: detect`, runs only when `code == 'true'`. Steps in order: `spotlessCheck` → `detekt` → `lintRelease` → `assembleDebug` → `test`. Fast checks first so signal arrives early. Always uploads lint + test reports as `build-reports` artifacts (`if: always()`).

Docs-only PRs skip `build` — a skipped required check counts as "passing" for branch protection, so they merge without burning gradle minutes. If a new docs-only path is added later (e.g. `screenshots/`), update the regex in the `detect` job's `filter` step.

Both workflows pin third-party Actions to commit SHAs (with the version tag in a trailing comment); Dependabot's `github-actions` ecosystem auto-bumps them weekly. The `detect` job's bash interpolates `github.base_ref` via `env: BASE_REF` (not `${{ … }}` directly into the script body) to avoid context-injection into shell.

## Branching, commits, issues

- **Branches** — `feat/<slug>`, `fix/<slug>`, `chore/<slug>`, `docs/<slug>`, `ci/<slug>`, `build/<slug>`, `refactor/<slug>`, `test/<slug>`, `perf/<slug>`. Match the Conventional Commits prefixes.
- **Commits** — [Conventional Commits](https://www.conventionalcommits.org/) prefixes (`feat:`, `fix:`, `chore:`, `docs:`, `ci:`, `build:`, `test:`, `refactor:`, `perf:`).
- **Issues first** — every non-trivial change opens a GitHub issue first. The PR body uses `Fixes #N` (auto-closes the issue on merge) or `Refs #N` (cross-links without closing). Doc/typo/dep-bump PRs are exempt.
- **One scope per PR.** Phase 0 ships as three small PRs, not one mega-diff. Same pattern through the roadmap.
- **Merge** — squash-merge by default; delete the branch on merge so the active-branches list stays scannable.

## Recommended Claude Code skills

Google maintains official AI-optimized skills for Android at <https://github.com/android/skills>. Skills relevant to this project's roadmap:

| Skill | Use when |
|---|---|
| [`r8-analyzer`](https://github.com/android/skills) | Phase 6 (R8 enablement, ProGuard keep rules) |
| [`edge-to-edge`](https://github.com/android/skills) | Phase 8 (edge-to-edge adoption) |
| [`jetpack-compose`](https://github.com/android/skills) | Phase 9 (Compose migration), if/when it's pulled forward |
| [`agp-9-upgrade`](https://github.com/android/skills) | When AGP 9 lands as a dedicated migration |
| [`navigation`](https://github.com/android/skills) | If revisiting Navigation safe-args setup |

Skills are not vendored — install locally when starting the matching phase.

## Architecture

Offline-first Android architecture inside one package `com.tarek.asteroidradar`.
Jetpack Compose UI, Navigation Compose with typed routes, Hilt DI, Room as the
source of truth, kotlinx.serialization for both JSON and nav-route encoding:

```
domain/      — plain Kotlin models exposed to UI (Asteroid, PictureOfDay); Asteroid is @Serializable
network/     — AsteroidService (Retrofit), DataTransferObjects (@Serializable DTOs), NetworkUtils (manual feed parse), RetryInterceptor
database/    — Room: AsteroidDatabase, AsteroidDao + PictureOfDayDao, DatabaseEntities
repository/  — AsteroidRepository: single source of truth, mediates network ↔ DB
work/        — RefreshDataWorker (@HiltWorker CoroutineWorker) for daily background refresh
ui/main/     — MainScreen (Compose) + MainViewModel (@HiltViewModel) + AsteroidNavType
ui/detail/   — DetailScreen (Compose)
ui/theme/    — AsteroidRadarTheme
di/          — Hilt modules: DatabaseModule, NetworkModule, FirebaseModule, LoggerModule
log/         — structured logging: Logger, CompositeLogger, TimberLogger, CrashlyticsLogger, LogEvent, LogPriority
util/        — Constants
Routes.kt (@Serializable MainRoute / DetailRoute), AsteroidRadarApplication.kt, MainActivity.kt
```

Key flows worth knowing before editing:

- **Data flow.** `MainScreen` collects `StateFlow`s from `MainViewModel`, which exposes `AsteroidRepository.getAsteroidSelection(filter)` (a `Flow<List<Asteroid>>` read from Room via `AsteroidDao`) and `getPictureOfDay()` (`Flow<PictureOfDay?>`), each `stateIn(viewModelScope)`. Network refresh is a separate write-only path (`refreshAsteroids()` / `refreshPictureOfDay()` → DAO upsert); the repo never returns network data directly — the DB is the source of truth, APOD included. `AsteroidsFilter` is a sealed class (`TODAY` / `WEEK` / `STORED`) with one DAO query per case — when adding a filter, add a DAO query, a sealed subclass, and a branch in `getAsteroidSelection`.
- **Two API endpoints, two response shapes.** `neo/rest/v1/feed` returns a JSON `String` parsed manually (`parseAsteroidsJsonResult` in `network/NetworkUtils.kt`) because of its nested-by-date structure; `planetary/apod` is decoded into `ImageOfTheDay` by kotlinx.serialization. The Retrofit builder (in `di/NetworkModule.kt`) registers `ScalarsConverterFactory` **first** and the kotlinx-serialization converter **second**; Retrofit walks factories in order, so `String`-returning `getAsteroids` gets the raw body and class-returning `getImageOfDay` gets the generated serializer. One serialization library (kotlinx.serialization) covers both HTTP decoding and nav-route encoding — fully reflection-free, no codegen processor, so R8 strips kotlin-reflect.
- **Hilt DI throughout — no manual singletons.** Everything is constructor-injected. `di/DatabaseModule` provides the Room DB, both DAOs, and `AsteroidRepository` (`@Singleton`); `di/NetworkModule` provides `Json`, the `OkHttpClient` (with `RetryInterceptor` + widened timeouts), `Retrofit`, `AsteroidService`, and the Coil `ImageLoader`; `di/FirebaseModule` and `di/LoggerModule` wire Crashlytics and the logger. `MainViewModel` is `@HiltViewModel` + `@Inject`; there is no hand-rolled `getDatabase()` global or ViewModel `Factory`.
- **Background refresh.** `AsteroidRadarApplication` (`@HiltAndroidApp`, also a `Configuration.Provider` supplying the injected `HiltWorkerFactory`) enqueues a unique periodic `RefreshDataWorker` in `onCreate()` (1 day, `ExistingPeriodicWorkPolicy.KEEP`) gated on unmetered network + charging + battery-not-low + device-idle. The worker (`@HiltWorker` / `@AssistedInject`) runs `deletePastAsteroids()` → `refreshAsteroids()` → `refreshPictureOfDay()`. `MainViewModel.init` also refreshes both on launch — keep both paths idempotent. The default `WorkManagerInitializer` is removed in the manifest so `workManagerConfiguration` is read lazily, after Hilt has populated `workerFactory`.
- **Navigation Compose with typed routes.** `Routes.kt` declares `@Serializable` route types (`data object MainRoute`, `data class DetailRoute(val asteroid: Asteroid)`); arguments are passed as the typed `Asteroid` object, not bundles or generated `*Args`. Nav-Compose handles primitives natively but needs a custom `NavType` for the object — `ui/main/AsteroidNavType` encodes/decodes it via `Json.encodeToString` / `decodeFromString` (URL-encoded). No Fragments, no `safeargs`.
- **Structured logging.** The `log/` package defines a `Logger` taxonomy fanned out through Hilt multibinding (`LoggerModule`): `CompositeLogger` dispatches each typed `LogEvent` to `TimberLogger` (always) and `CrashlyticsLogger` (release). See [`docs/patterns/structured-logging.md`](docs/patterns/structured-logging.md).
- **KSP, not kapt.** Room's compiler runs through KSP (`com.google.devtools.ksp`); Hilt's compiler also runs through KSP (Phase 13a dropped `kotlin-kapt` entirely — there is no Data Binding, so nothing else needs it). See the convention plugin `asteroidradar.android.application` for the applied plugins.
