# Tenth plan: Firebase Performance Monitoring

## Context
- On 2026-12-12 the cold start was measured on the API 36 emulator with a debug build: 2.6 to 3.1 s to `MainActivity`, 54 to 84 skipped frames during the start.
  - `DFMApplication.onCreate` takes about 270 ms, of which `MapInitializer` (`MapsInitializer.initialize`) is about 230 ms on the main thread and `startKoin` about 35 ms. The rest is the activities, the first composition and the map.
  - These are emulator and debug numbers: good for ranking costs, not as numbers users see.
- The user proposed Firebase Performance Monitoring to measure load times on real devices before optimising anything. It gives the app start, the screen rendering of each Activity (slow and frozen frames) and the HTTP requests, plus custom traces.
- The app already uses Firebase (Crashlytics 19.4.4 with plugin 3.0.3, Google Services 4.4.4). `minSdk` is 24, which `firebase-perf` 23 requires.
- Current versions on Google Maven: `com.google.firebase:perf-plugin` 2.0.2 and `firebase-perf` 23.0.2. The only AGP 9 note found ("Fixed compatibility with AGP 9.0.0" for the plugin 2.0.2) wasn't read in the release notes' raw text, so it is unverified. The project is on AGP 9.3.3, so the first step checks that the build works before anything else.
- Each screen is its own Activity, so the automatic screen traces split the data by screen without code. Firebase's docs don't say how they treat Compose, so this is checked in the console after the release.
- The data only arrives once a release with the SDK is on Google Play. This plan ends with the code ready; the release is the user's.

## Steps
One step at a time, each explained before its first edit, shown with its diff and committed only after the user's approval.

### 0. Commit this plan
- This file alone, before step 1.

### 1. Add the SDK and measure the HTTP requests
- Changed on 2026-12-12: the Gradle plugin was tried first. It builds on AGP 9.3.3, but it skips every `okhttp3/` class, and the app's only call is `executeAsync`, in `okhttp3.coroutines`, so no request was measured. The user chose an interceptor instead, without the plugin.
- New module `:support:performance` with `firebase-perf` 23.0.2: `PerformanceInterceptor` creates an `HttpMetric` per request, without the query of the URL. `:core:geocoding` adds `PerformanceInterceptor()` to `GOOGLE_API_CLIENT`, ahead of the key interceptor.
- Check: the interceptor's unit tests, `assembleDebug`, `assembleRelease -x uploadCrashlyticsMappingFileRelease`, `assembleScreenshots`, then `testDebugUnitTest :tools:konsist:test lint`. The app isn't run until step 2, so a debug build sends nothing.

### 2. No data from debug and screenshots builds
- `app/src/debug/AndroidManifest.xml` and `app/src/screenshots/AndroidManifest.xml`: meta-data `firebase_performance_collection_deactivated` = `true`. The screenshots manifest already does the same for Crashlytics.
- Konsist: a guard reading both manifests, in the style of `StoreListingKonsistTest` (`File(Konsist.projectRootPath)`), so a later change doesn't send debug or screenshots data.
- Check:
  - A debug build with `adb shell setprop log.tag.FirebasePerformance DEBUG` should log that collection is deactivated and send nothing.
  - Proving that a release build does collect means running it, and that sends events to the production Firebase project. See the open question below.

### 3. A custom trace for the map
- The time from the start of `MainActivity` to the first `onMapLoaded`. That is when the user sees the map, which the automatic traces don't mark.
- A thin wrapper in `:support:performance` (for example `PerformanceTracer`: `start(name)`, `stop(name)`), so `MainActivity` doesn't call Firebase directly and the trace can be turned into a no-op. It is a Koin `single`, in a new `performanceModule` added to `startKoin`.
- `MapContent` already handles `onMapLoaded` (`isMapLoaded = true`). A new `MapActions.onMapLoaded` reports it to `MainActivity`, which stops the trace once. That is one more lambda in `MapActions`; `MapContent` stays within the Konsist limit.
- Check: with collection temporarily on in a debug build, logcat shows the trace with its duration, and the request of a search. Then put the flag back.

### 4. Privacy policy (the user approves the text)
- `PRIVACY_POLICY.md` (English only):
  - Add Firebase Performance Monitoring to the list of third-party services, and a short paragraph under "Log Data" on what it collects: app start and screen times, network request times and sizes without their content, device and app details, and an identifier of the installation.
  - Add a new effective date.
- Following `RELEASING.md`, the approved text is committed on its own. The Data safety form in Play Console is the user's: "App info and performance" and "Device or other IDs" probably cover it already through Crashlytics, but the user checks.

### 5. Docs and memory
- `CLAUDE.md`: Performance Monitoring next to Crashlytics. It is off in debug and screenshots, and the Konsist guard keeps it that way. Also name the map trace.
- Memory: record this plan. Keep in `future-plan-ideas` what waits for real data:
  - move `MapsInitializer.initialize` off the main thread (its reference doesn't say which thread it must run on);
  - a Baseline Profile;
  - an index on `POSITION.DISTANCE_ID`.
- Final check: `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug`, plus `assembleRelease -x uploadCrashlyticsMappingFileRelease`.

## Open question for the user
- Checking that a release build really collects means running it once, and that sends a few events to the production Firebase project, as already happens with Crashlytics. The alternative is to trust the debug logcat and look at the console after the release.

## Out of scope
- Any optimisation (map initialiser, Baseline Profile, Room index): only after the real data.
- The release and the Play Console forms.
