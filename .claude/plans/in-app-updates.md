# Thirteenth plan: in-app updates

## Context
- Users update when Play updates them, which can take weeks. The app will offer the update itself with the Google Play In-App Updates API.
- It only helps from the release that includes it: it offers the versions published after that one. 4.3.0 and older never ask.
- Library: `com.google.android.play:app-update-ktx:2.1.0` (latest; targets from API 34 need it). `FakeAppUpdateManager` comes in the same artifacts.

## What the user sees
1. On the map, Google's own dialog offers the update. Accepting downloads it while the app keeps working.
2. Once downloaded, a snackbar says "An update is ready to install.", with "Restart". Restart installs it and reopens the app.
3. Nothing else: no progress bar, and nothing at all when Play can't answer.

## When it offers
- An update is available and Play allows a flexible one.
- Play has known about it for at least 3 days (`clientVersionStalenessDays`), so a release with a problem isn't pushed at once.
- The user hasn't refused an offer in the last 7 days.
- At most once while the app is running, and never while the location permission is being asked.

A downloaded update is offered to install every time the map comes back to the foreground, until it is installed.

## Design

### Module `:features:app-update`
An Android library (`dfm.android.library`, `dfm.unit-test`), without Compose: `:app` shows the snackbar with the `SnackbarHostState` it already has. It depends on `:support:android` and `:support:coroutines`.

```
domain/
  model/AppUpdateStatus          sealed interface: NotAvailable, Available(stalenessDays: Int?), Downloading, Downloaded
  AppUpdateRepository            fun status(): Flow<AppUpdateStatus>; suspend fun completeUpdate()
  UpdateRefusalRepository        fun lastRefusal(): Instant?; fun saveRefusal(at: Instant)
  ObserveAppUpdateUseCase        operator fun invoke(): Flow<AppUpdateStatus>, with the offer rules applied
  CompleteAppUpdateUseCase       suspend operator fun invoke()
  RefuseAppUpdateUseCase         operator fun invoke()
data/
  BaseAppUpdateRepository        AppUpdateManager.requestUpdateFlow(), requestCompleteUpdate()
  BaseUpdateRefusalRepository    over UpdateRefusalDiskDataSource (SharedPreferences)
  mapper/AppUpdateStatusMapper   AppUpdateResult -> AppUpdateStatus
presentation/
  AppUpdateViewModel             uiState: StateFlow<AppUpdateUiState>
  AppUpdateStarter               opens Google's dialog
  model/AppUpdateUiState         offerUpdate: Boolean, readyToInstall: Boolean
di/appUpdateModule               added to startKoin
```

- The clock is `kotlin.time.Clock`, injected (`java.time` needs API 26, and `minSdk` is 24).
- An `Available` that the rules reject becomes `NotAvailable` in the use case, so the ViewModel has no rules of its own.
- `AppUpdateStarter` needs the `ActivityResultLauncher` and the `AppUpdateInfo`, both platform types, so it stays out of the domain. It asks for a fresh `AppUpdateInfo` each time, because one can only start one flow.

### ViewModel
| Call | Effect |
|---|---|
| `suspend trackUpdate()` | collects the status while the map is on screen: `Available` sets `offerUpdate` (unless already offered in this run), `Downloaded` sets `readyToInstall` |
| `onOfferShown()` | clears `offerUpdate`, and remembers it was offered |
| `onOfferRefused()` | stores the refusal |
| `onReadyShown()` | clears `readyToInstall`; the next return to the map sets it again |
| `onRestartClick()` | installs the update |

- A failure to ask Play ends the collection and is logged as a warning without the exception, so it isn't reported to Crashlytics. `CancellationException` is rethrown.
- `MainViewModel` doesn't change.

### `MainActivity`
- `collectOnStarted { appUpdateViewModel.trackUpdate() }`, beside `trackLocation()`.
- `registerForActivityResult(StartIntentSenderForResult())`: only `RESULT_CANCELED` counts as a refusal; a failed flow doesn't.
- A `LaunchedEffect` starts the offer when `offerUpdate` is set and no location permission is being asked.
- A `LaunchedEffect` shows the snackbar when `readyToInstall` is set, with "Restart" and `SnackbarDuration.Long`, so it doesn't stay over the buttons.

### Cases
| Case | What happens |
|---|---|
| No Play Store, installed by hand, screenshot builds, offline | nothing, a warning in the log |
| The user refuses the offer | no offer for 7 days |
| The download fails or is cancelled | nothing now; offered again in a later run |
| The app is closed while downloading | on the next return: still downloading, or the snackbar |
| The snackbar is ignored | shown again on every return to the map |
| Theme or language change | the ViewModel survives, so no second offer |

## Files
- New: `features/app-update/` (template: `features/elevation`, a feature shown by `:app` without a screen of its own).
- Changed: `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/java/gc/david/dfm/DFMApplication.kt`, `MainActivity.kt`, `PRIVACY_POLICY.md`, `CLAUDE.md`.
- Reused: `collectOnStarted` (`support/android/.../LifecycleExt.kt`), `launchCatching` and `logUnexpectedFailure` (`support/coroutines/.../CoroutineErrorHandling.kt`).

## Steps
One step at a time, each explained before its first edit, shown with its diff and committed only after the user's approval.

### 0. Commit this plan
- This file alone. The first draft, `.claude/plans/in-app-updates.md`, is deleted: it was never committed.

### 1. The module: data and domain
- The module, the dependency, the `domain/`, `data/` and Koin parts above.
- Tests:
  - `AppUpdateStatusMapper`: each `AppUpdateResult`, staleness present and missing.
  - `BaseAppUpdateRepository` with a mocked `AppUpdateManager`; `BaseUpdateRefusalRepository` with a mocked data source.
  - `ObserveAppUpdateUseCase`: each rule at its edge (2 and 3 days, missing staleness, refused 6 and 8 days ago), other statuses untouched.
- Check: the module's tests and lint, `:tools:konsist:test`, `assembleDebug`.

### 2. The screen
- `AppUpdateViewModel`, `AppUpdateStarter`, the wiring in `MainActivity`, the two strings in the 10 locales (ca, fr, it, pt, ro from the approved Spanish; de, pl, el from the English).
- Tests (`AppUpdateViewModelTest`): each row of the ViewModel table, a single offer per run, and a failing flow.
- Emulator check with `FakeAppUpdateManager`, through a temporary Koin override in `debug` that isn't committed. It sets an available version and a staleness of 5 days, and completes the download after a delay. Screenshots of the snackbar in English and Spanish, light and dark. The fake doesn't draw Google's dialog, so only step 5 shows it.
- Check: `testDebugUnitTest`, `:tools:konsist:test`, `lint`, `assembleDebug`.

### 3. Release build
- A new library, so a minified `release` build is run on the emulator, only with the user's approval: it reports to production Firebase. Always with `-x :app:uploadCrashlyticsMappingFileRelease`.

### 4. Privacy policy and docs
- `PRIVACY_POLICY.md`: "Google Play (app reviews)" becomes "Google Play (app reviews and updates)", with the user's approval.
- The user checks Data safety: Google lists device metadata, app version and installed modules for this library.
- `CLAUDE.md` (the module) and memory. Final check: `testDebugUnitTest :tools:konsist:test lint assembleDebug`.

### 5. End to end with Play (the user's)
- With internal app sharing: install a build from its link, share one with a higher version code, open its link without installing, then open the app.
- The 3-day wait has to be skipped for this check, with a temporary change in the first build.

## Out of scope
- Immediate (blocking) updates and `updatePriority`. They need a way to set the priority when uploading (`fastlane supply --in_app_update_priority` in `upload_release.sh`), it can't be changed after the rollout, and it isn't verified that it survives a promotion in the Play Console.
- A Remote Config switch for the offer: Google's flow has its own safeguards.
- A download progress bar.
