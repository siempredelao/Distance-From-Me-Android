# Fourteenth plan: update the libraries, drop the unused ones

## Context
- The catalog was last touched for the toolchain upgrade (leftovers plan, Nov 2026) and for the new Firebase and Play modules. Since then most libraries have released.
- Read-only survey done on 2026-12-15: every catalog entry is referenced, and every library is used by the app. There is almost nothing to remove, so the work is mostly updates.
- The catalog is already out of step with what runs. `maps-compose` 9.0.1 pulls newer versions and Gradle picks the higher one at runtime, while `useConstraints` is off, so compile classpaths use the older declared ones:
  - Compose UI/runtime resolve to **1.12.1** (BOM 2026.09.00 inside maps-compose) while the declared BOM 2026.02.01 pins **material3 1.4.0**. Compose and Material are from different generations.
  - coroutines 1.11.0, core 1.19.1 and material3-adaptive 1.3.0 resolve higher than declared (1.10.2, 1.17.0, 1.2.0).
  - Measured in step 1: every module compiles against Compose 1.10.4 (the BOM's) and the app runs on 1.12.1, with material3 1.4.0 in both.
- The open source licences screen hard-codes 13 library versions (`features/opensource/.../OpenSourceDiskDataSource.kt`). Each bump of a listed library must edit it in the same commit: Room, Crashlytics, Koin, OkHttp, kotlinx.serialization, LeakCanary, JUnit, Mockito, Compose (BOM), Coroutines, Lottie, Material Components, Timber.

## What counts as necessary
- Do: libraries whose declared version disagrees with the one that runs, major gaps (Crashlytics 19 → 21, Compose BOM), Play services and Firebase (they follow platform and policy changes), and a workaround that waits on an update (`android.r8.strictFullModeForKeepRules=false`, "revisit after a Firebase update").
- Do, cheaply: patch and minor bumps of androidx and Kotlin libraries, in a few grouped commits.
- Don't: pre-releases, and anything that forces Kotlin 2.5 (see the last section).

## Findings: what is unused
- Probably unused: `libs.okhttp.coroutines` in `:features:elevation`. Only `okhttp3.OkHttpClient`/`HttpUrl` are imported there, but the Dependency Analysis run (step 1) does not flag it, because `getGoogleApiJson` in `:core:geocoding` is `inline` and inlines `executeAsync` into elevation's bytecode. `:core:address` uses the same helper without declaring the artifact, so removal should compile; step 2 proves it.
- The `-ktx` artifacts that hold no code the modules use (step 1 analysis; the classes live in the plain artifact):
  - `lifecycle-runtime-ktx` and `lifecycle-viewmodel-ktx` are empty shells that point to `lifecycle-runtime` / `lifecycle-viewmodel`.
  - `activity-ktx` in `:app`, `:features:app-update` and `:features:settings`: they only use `enableEdgeToEdge`, `SystemBarStyle` and `ActivityResultLauncher`, which are in `androidx.activity:activity`.
  - `fragment-ktx` in `:features:feedback`: it only uses `DialogFragment` and `FragmentActivity`, which are in `androidx.fragment:fragment`.
- `material-icons-extended` in `:features:about` and `:features:faq`: they only use core icons (candidate for `material-icons-core`; step 2 checks the imports).
- Catalog tidy: `coroutinesTest` repeats `coroutines` (same 1.10.2); `compose-navigation` has `version = "2.9.7"` inline.
- Kept on purpose: Lottie (the hand hint, `hand_animation.json`), LeakCanary (debug, no code, reports leaks by itself), `material` (the Settings snackbar), `okhttp-coroutines` in `:core:geocoding`, and `koin-android` in `:features:address`, `:features:app-update` and `:features:elevation`. The analysis flags it there, but it is what brings the `viewModel` DSL (`koin-core-viewmodel`) in.

## Steps
One commit per step, each checked before the next starts. The plan file is committed alone first.

### 0. Commit this plan

### 1. Baseline and exact unused list (read-only, nothing committed). Done 2026-12-15
- Result: 856 tests (800 unit, 56 Konsist), none failing; lint 0 errors and 52 warnings; classpaths of the 24 modules; 50 pictures (phone and 10" tablet, light and dark, plus nine more screens on the phone) in the scratchpad `step1/before/`. The Dependency Analysis plugin only runs declared in the root `plugins {}` with `subprojects { apply(plugin = ...) }`, so it was a temporary edit of `build.gradle.kts`, reverted. The findings are in the sections above and in step 2.
- What was planned:
- Dump the resolved classpaths (compile, runtime, unit test) of every module to the scratchpad with an init script (the one from the toolchain plan is gone with its session; rewrite it). Every later step diffs against this to show exactly what changed.
- Record the unit test and Konsist counts, and lint's current findings.
- Run the Dependency Analysis Gradle plugin once through an init script in the scratchpad (not added to the build) to confirm or reject the candidates above.
- Build and keep a "before" set of screenshots on the API 36 emulator (the same AVD as the store pictures), built and run apart, never together (see emulator-and-build-not-together): map with a distance, three points, rail open, Show info, Settings, About, FAQ, licences, the project-a-point dialog, the elevation chart; each in light and dark. Used by step 4.

### 2. Remove what is unused and tidy the catalog
- Drop `okhttp.coroutines` from `features/elevation/build.gradle.kts`. If the module doesn't compile without it, keep it and say so.
- Catalog: `coroutinesTest` → `coroutines`; `compose-navigation` gets a `navigation` entry in `[versions]`.
- Real artifacts instead of the `-ktx` ones, same version: `lifecycle-runtime-ktx` → `lifecycle-runtime`, `lifecycle-viewmodel-ktx` → `lifecycle-viewmodel`, `activity-ktx` → `activity` (`:app`, `:features:app-update`, `:features:settings`), `fragment-ktx` → `fragment` (`:features:feedback`). Rename the `activityKtx` and `fragmentKtx` version keys to match. `:app` still gets `activity-ktx` through `activity-compose`.
- `:features:about` and `:features:faq`: `material-icons-extended` → a new `material-icons-core` entry (same 1.7.8), after checking that every icon they import is in core. If one isn't, leave the module as it is.
- Check: the classpath diff against step 1 shows only these swaps (the ktx shells and extras gone, the plain artifacts in); tests, Konsist (`BuildConventionsKonsistTest`), lint; `assembleRelease` for R8.

### 3. Align the declared versions with what already runs
- `coroutines` 1.10.2 → 1.11.0, `coreKtx` 1.17.0 → 1.19.1, `composeMaterial3Adaptive` 1.2.0 → 1.3.0. They resolve there already, so runtime should not change.
- Licences screen: Coroutines.
- Check: runtime classpath diff is empty; only compile classpaths move.

### 4. Compose BOM 2026.02.01 → 2026.12.00
- UI/runtime/animation/foundation 1.12.1 → 1.13.1, material3 1.4.0 → 1.5.0, `material-icons-extended` stays 1.7.8.
- Licences screen: "Jetpack Compose".
- The only step with visible risk. Check: "after" screenshots against step 1 (same states, light and dark, phone and tablet width); new deprecation warnings; Konsist (themed previews, composable parameters); lint, including `UnusedMaterial3ScaffoldPaddingParameter`; rail animation and predictive back by hand.
- Fallback if 1.5.0 changes the look: BOM 2026.09.00 (what maps-compose already pulls), which only fixes the mismatch.
- **Skipped (2026-12-15), nothing committed.** Compose 1.13 and material3 1.5.0 need `compileSdk` 37.1 (their AAR metadata has `minCompileMinorSdk=1`), and the project compiles against 37.0, so `checkDebugAarMetadata` fails. Doing it later takes: `sdkmanager` installing `platforms;android-37.1`, the SDK level in `build-logic` (`ProjectExtensions.kt`) moved to AGP 9's minor-level DSL, then the BOM bump; `targetSdk` stays 37. It is also why maps-compose 10 waits.

### 5. AndroidX and Material
- activity 1.12.4 → 1.13.0, lifecycle 2.10.0 → 2.11.1, fragment 1.8.8 → 1.9.1, navigation-compose 2.9.7 → 2.10.2, material 1.13.0 → 1.14.0, room 2.8.4 → 2.8.5.
- Kept: preference 1.2.1 (1.3.0 is alpha), splashscreen 1.2.0, play app-update 2.1.0 and review 2.0.2 (already the latest).
- Licences screen: Room, Material Components.
- Check: tests (Room's included; the exported schema must not change); the licences navigation (the only Navigation Compose user); Settings screen and its snackbar; the rate dialog fallback.
- `:features:opensource` compiles against kotlinx-serialization-core 1.7.3 (it comes from Navigation 2.9.7; the module declares no serialization artifact) while the rest of the app uses 1.11.0. See which version Navigation 2.10.2 brings; if it is still old, declare `kotlinx-serialization-json` in that module, as the other modules with `@Serializable` do.

### 6. Play services for the map
- play-services-location 21.3.0 → 21.4.0, play-services-maps 20.0.0 → 20.1.0.
- Check on the debug build: hybrid map, markers, long-press drag, my location, dark mode. Repeat the LeakCanary reproduction from the toolchain plan (switch `cmd uimode night yes` about 0.5 s after MainActivity resumes, then Home; grant POST_NOTIFICATIONS first), because this is the area of the earlier leak. Expect no retained object.

### 7. Kotlin libraries, networking and DI
- kotlinx.serialization 1.11.0 → 1.13.0, kotlinx.collections.immutable 0.3.8 → 0.5.2, OkHttp 5.3.2 → 5.5.1, Koin 4.1.0 → 4.2.2 (4.3.0 is beta).
- Separate commits if one of them needs code changes. Licences screen: Koin, OkHttp, kotlinx.serialization.
- Check: tests (the Geocoding and Elevation data source tests cover OkHttp and serialization); Konsist `ComposeStabilityKonsistTest`; a release build, because R8 and serialization/OkHttp rules only fail there; Koin only fails when a definition is resolved, so open every screen (map, Show info, About, Settings, FAQ, licences, search, saved distances).

### 8. Firebase
- firebase-crashlytics 19.4.4 → 21.1.1, Crashlytics Gradle plugin 3.0.3 → 3.0.8, google-services 4.4.4 → 4.6.0. `firebase-perf` 23.0.2 and `firebase-config` 24.0.2 are already the latest. No Firebase BoM: it would only pin the same three versions.
- Then try removing `android.r8.strictFullModeForKeepRules=false` from `gradle.properties` (its comment says to revisit after a Firebase update). Judge it on the release dex: the registrars' constructors and `CrashlyticsCore` must survive. If they don't, keep the property and update its comment to name 21.1.1.
- Licences screen: Crashlytics.
- Check: the release build (exclude `uploadCrashlyticsMappingFileRelease`) and the release run on the emulator with `-read-only`, a few seconds after launch (run-release-after-dependency-changes). Ask first: it reports to the production Firebase project. Compare the release dex against the previous one.

### 9. Test tooling (optional, no effect on the app; drop it if the plan runs long)
- Mockito 5.22.0 → 5.25.0, mockito-kotlin 6.2.3 → 6.4.0, Konsist 0.17.3 → 0.18.1, JUnit 5.11.4 → 5.14.5 (stay on the 5 line: JUnit 6 brings nothing we use).
- Licences screen: JUnit, Mockito.
- Check: the full unit and Konsist run gives the same counts as step 1.

### 10. Close
- Final scan of what is still outdated: it should list only the "left alone" items below.
- `./gradlew testDebugUnitTest :tools:konsist:test lint`, `assembleRelease`, and a smoke run of the release build (ask first).
- Docs: README "Main libraries used" if a name changed (none expected); CLAUDE.md if the R8 property goes away or a module's dependencies changed. Update the memory notes.

## Left alone, and why
- Compose BOM 2026.02.01 → 2026.12.00 (step 4): needs compileSdk 37.1, see step 4.
- Kotlin 2.4.21 → 2.5.0 and KSP 2.3.14 → 2.3.15: both released 2026-12-02. KGP 2.4.x was only tested with AGP up to 9.3 and Gradle 9.7. Wait for 2.5.1.
- AGP 9.3.3 → 9.5.3 and Gradle 9.7.0 → 9.9.4: no feature we need, and the last upgrade took many staged commits. Move with Kotlin 2.5.
- maps-compose 9.0.1 → 10.0.0: released 2026-12-10, a major version that depends on Kotlin 2.5.0's stdlib and android-maps-utils-core 8. 9.0.1 has the fix for the MainActivity leak.
- Pre-releases: Koin 4.3.0-Beta1, LeakCanary 3.0-alpha, preference 1.3.0-alpha, Konsist 1.0.0-beta.1, activity/lifecycle/core alphas.
- JUnit 6, a Firebase BoM, and moving the licences' `NavHost` to Navigation 3: not version updates, no gain.
- Not part of this plan, only noticed: the licences screen lists 13 libraries but not maps-compose, Play services, Play review/update, Firebase Performance/Config, kotlinx.collections.immutable or mockito-kotlin. Say if you want them added.
- Also only noticed, from the step 1 analysis: `:support:navigation` and `:support:test` use no Android feature, so by the JVM-module rule in CLAUDE.md they could be `dfm.jvm.library` modules. It is module structure, not a library update.
- The `api` vs `implementation` advice of the analysis (for example `api(libs.koin)`) is a different question and not followed here.

## Verification (every step)
- `./gradlew testDebugUnitTest` for the touched modules, then all of it, and `./gradlew :tools:konsist:test`; `./gradlew lint` compared with the baseline.
- Resolved-classpath diff against step 1: only the intended artifacts change.
- Steps 4, 5, 6 and 7: before/after screenshots or a short recording on the API 36 emulator, sent to the user. Builds and emulator never run together; check swap first.
- Steps 7 and 8: a minified release run, after asking.
- Each step ends with its diff in the reply and a commit of only that step's files.
