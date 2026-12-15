# Eleventh plan: a remote gate for the video tutorial link

## Context
- On 2026-12-13 the About screen got a link to the video tutorial (English or Spanish, by the app's language), with the GitHub profile first. It is not committed yet.
- The user wants to show or hide that link at will, without publishing a new version. A build flag would need a release and a Play review each time, so the switch must be remote.
- Choice: Firebase Remote Config. The app already uses Firebase (Crashlytics, Performance Monitoring, `google-services.json`), it is free, caches the value and supports conditions (app version, language, country, percentage).
- Decisions by the user:
  - The link is **hidden** until the app has a value from Remote Config (first start, offline).
  - The uncommitted link is committed first, as it is.
- The gate only works from the version that includes it. 4.3.0 has no link, so link and gate ship together in the next release.

## Steps
One step at a time, each explained before its first edit, shown with its diff and committed only after the user's approval.

### 0. Commit this plan
- This file alone.

### 1. Commit the video tutorial link
- The current uncommitted change, as it is: `AboutScreen.kt` (GitHub first, tutorial second) and `link_video_tutorial` / `link_video_tutorial_url` in the 10 `features/about/src/main/res/values*/strings.xml`. Then the regenerated `MEMORY.md` in its own commit.
- Already checked on 2026-12-13: `:app:assembleDebug`, emulator in en-US and es-ES. Before committing, run `:features:about:lintDebug :tools:konsist:test` again (not rerun after the reorder).

### 2. New module `:support:remote-config`
- An Android library like `:support:performance` (`dfm.android.library`, `dfm.unit-test`), with `firebase-config` at its latest version on Google Maven (checked at the start of the step, added to `gradle/libs.versions.toml`).
- No app domain inside, so it fits `:support`:
  - `RemoteFlags` interface: `fun isEnabled(key: String): Boolean`, read from the activated values, synchronous.
  - `FirebaseRemoteFlags` implementation over `FirebaseRemoteConfig` (internal constructor taking the instance, public no-arg one, as `PerformanceTracer` does).
  - `fun refresh()`: `fetchAndActivate()`, fire and forget; a failure is only logged (Timber, as elsewhere), never thrown.
  - Default for an unknown key: `false`, Firebase's own default for booleans, so no defaults file is needed.
  - Fetch interval: 1 h in release, so a change reaches users soon (Firebase's default is 12 h); short (for example 0) in `debug`, so changes in the console can be checked at once.
  - `remoteConfigModule` with `single<RemoteFlags>`, added to `startKoin` in `DFMApplication.kt`.
- A `RemoteConfigInitializer` in `app/.../initializers`, registered in `appModule`, calls `refresh()` at start, after `FirebaseInitializer`.
- Tests: `FirebaseRemoteFlagsTest` (reads the value; a failed fetch doesn't throw) with a mocked `FirebaseRemoteConfig`, as `PerformanceTracerTest`. No assertions on logging.
- Check: `assembleDebug`, `:support:remote-config:testDebugUnitTest`, `:tools:konsist:test` (module groups, build conventions, DI, test presence), lint.

### 3. An `AboutViewModel` that holds the business logic, and the gate
- Decided by the user: About gets a ViewModel, and every decision leaves `AboutActivity`, which only wires the screen and starts Intents. Pattern: `OpenSourceViewModel` and `openSourceModule` (`features/opensource/.../presentation/OpenSourceViewModel.kt`, `.../di/OpenSourceModule.kt`).
- `:features:about` gains the layers it lacks, and depends on `:support:remote-config`, `:support:coroutines` if needed and `dfm.unit-test`:
  - `domain/IsVideoTutorialEnabledUseCase`: `operator fun invoke(): Boolean`, reads `RemoteFlags.isEnabled("about_video_tutorial_enabled")`; the key is a constant here.
  - Version name: moves out of the Activity. A small `AppVersionProvider` in `:support:android` (wraps `packageManager.getPackageInfo(...).versionName`, returns `null` when missing), and the ViewModel falls back to `R.string.version_unknown` through `ResourceProvider`.
  - `presentation/model/AboutUiState`: `versionName: String`, `showVideoTutorial: Boolean` (immutable, no `var`).
  - `presentation/AboutViewModel(isVideoTutorialEnabledUseCase, appVersionProvider, resourceProvider)`: exposes `StateFlow<AboutUiState>`, built when created; `onStart()` reads the gate again, so a value activated after the start shows the next time the screen is opened.
  - `di/aboutModule` with `viewModel { ... }` and the use case as `factory`; added to `startKoin` in `DFMApplication.kt`.
- `AboutActivity`: `by viewModel()`, collects `uiState` with `collectAsStateWithLifecycle`, passes it to `AboutScreen`. The email address and the Intents stay in the Activity (Android plumbing, no decisions).
- `AboutScreen` takes `uiState: AboutUiState` in place of `versionName`. `LinksCard` draws the tutorial `LinkAction` only when `showVideoTutorial`. Previews: with and without the link (light and dark, per `PreviewKonsistTest`).
- Tests: `AboutViewModelTest` (gate on and off, version name and its fallback, `onStart` rereads the gate) with `CoroutineExtension`; `IsVideoTutorialEnabledUseCaseTest`; `AppVersionProvider` only if `TestConventionsKonsistTest` asks for it.
- Firebase console (the user's): create the boolean parameter `about_video_tutorial_enabled`, default `false`, and publish it.
- Check, on the emulator with a debug build (build, stop the daemons, then the emulator), before/after screenshots sent to the user:
  - Without the parameter or with `false`: no link.
  - The user sets it to `true`; after restarting the app: the link appears and still opens the right video in en-US and es-ES.
  - Airplane mode on a fresh install: no link.

### 4. Privacy policy (the user approves the text)
- `PRIVACY_POLICY.md` (English only): add Firebase Remote Config to the third-party services, with a short paragraph: the app downloads settings from Google, sending the Firebase installation ID, app version, language and country/region (worked out from the IP). New effective date. Committed alone, as `RELEASING.md` says.
- Data safety form: probably already covered by "Device or other IDs" (Crashlytics, Performance); the user checks it at the next release.

### 5. Docs, memory, final check
- `CLAUDE.md`: the new `:support:remote-config` module in the module list, how to add a gate (a use case in the feature, read by its ViewModel), and that the default is off; `:features:about` now has a ViewModel.
- Memory: this plan's progress; in `next-release-notes`, create the parameter in Firebase before promoting, and mention the video tutorial in "What's new"; in `promo-video`, the link can be hidden remotely.
- Final check: `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug`. A release build reports to production Firebase, so it is only run if the user approves it (new dependency: see [[run-release-after-dependency-changes]] in memory).

## Out of scope
- Other gates or an in-app list of flags.
- Real-time updates (`addOnConfigUpdateListener`): the value is fetched at start and read when About opens.
- Google Analytics (Remote Config conditions by audience need it; version, language and country conditions don't).
- The release, the Firebase console and the Play Console forms.
