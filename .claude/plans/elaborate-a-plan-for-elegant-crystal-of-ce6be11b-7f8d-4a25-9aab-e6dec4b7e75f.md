# Leftovers plan: build hygiene, toolchain, logging, polish, two FABs, three languages

## Context

The four cleanup plans and the fastlane plan are done, and 4.1.0 is released (`v4.1.0`, merged into `master`). Their deferred lists and the memory notes from 2026-11-28 left work behind. You chose these groups for this plan (2026-11-28):

- build hygiene, logging, platform polish (from the deferred lists)
- the toolchain upgrade that fixes the known `MainActivity` leak (maps-compose 9), with targetSdk 37
- your two FAB ideas: My location only when it can work, and Undo for the last point
- Polish, Greek and Romanian (Polish is the 2nd language of the user base, with no translation)

Every item was checked against `develop` at 38b129e1 and is still open. The order puts build changes first, so that the AGP 9 upgrade starts from a clean build, and the translations last, so they also cover the new FAB strings.

## How each step is worked

These are the same rules as in the earlier plans.

- One step at a time. Before the first edit, explain what the step changes and how it's checked.
- Each report ends with the reproduction steps (before/after), BEFORE/AFTER screenshots or GIFs when something is visible, and `git diff HEAD`.
- Commit only when you ask, one commit per fix. Stop after each step.
- Emulator only (`ANDROID_SERIAL=emulator-5554`). Make few Geocoding/Elevation calls. Before long builds, check `df -h` and `free -h`.
- A step that touches the map state or `MapContent` also needs your manual long-press check, with logcat filtered for `onMapClick`/`onMapLongClick`. In the steps below these are marked [long-press].
- Before provoking any crash or non-fatal, turn Crashlytics collection off or the emulator's network off.

## Group 1: build hygiene

1. **Jetifier off.** `android.enableJetifier=true` is in `gradle.properties`.
   - `checkJetifier` (2026-11-28): 17 of 18 projects are clean. The only one left is `:features:elevation`, through GraphView 4.2.2 (its last release, 2018) → `com.android.support:support-v4:27.1.1`. Its `Viewport`, `LineGraphSeries` and `BarGraphSeries` call `ViewCompat` and `EdgeEffectCompat`. You chose to replace GraphView (2026-11-28), so the step is split, with one commit each:
   - **1a. Compose elevation chart.** `ElevationChart` draws the profile in a Compose `Canvas` instead of wrapping `ElevationChartView` in an `AndroidView`.
     - Same look: the 100 dp band, the `#66191919` background, the white 15 sp title "Elevation profile (%s)", the `#00FA9A` line, white Y labels and grid, no X labels, and the close icon at the top right with its `elevation_chart_close` label.
     - The Y labels come from a small pure function for round tick values, with its test.
     - GraphView's Y pinch-zoom goes (your decision, 2026-11-28): the Y range always fits the data.
     - Remove `ElevationChartView`, `view_elevation_chart.xml`, `viewBinding` in `:features:elevation`, the `graphview` catalog entries and `proguard-graphview.pro` (loaded through `fileTree`, so no build line). Also GraphView's entry in the in-app open source list and the README, and its now unused colours, dimens and `androidx.core.ktx` in `:features:elevation`.
     - Check: BEFORE/AFTER screenshots of the chart in light and dark mode, metric and imperial, a flat and a steep profile. Then open and close the chart, and the map smoke run. [long-press]
     - The store screenshots show the chart, so the other languages' sets are retaken at the next release (RELEASING step 9).
   - **1b. Remove the line.** Run `checkJetifier` again (all clean), then remove `android.enableJetifier=true`.
     - Check: `assembleDebug assembleRelease -x uploadCrashlyticsMappingFileRelease`, then compare the release dex class lists before and after.
2. **`firebase-crashlytics-ktx` → `firebase-crashlytics`.** The catalog entry is `gradle/libs.versions.toml:66`. The KTX artifacts are discontinued and their APIs moved into the main module.
   - Fix the imports in `app/.../initializers/` (`LoggingInitializer.kt`, `FirebaseInitializer`).
     - Found (2026-11-28): nothing to fix. Both already use the main module (`FirebaseApp`, `FirebaseCrashlytics.getInstance()`), so only the catalog line changes. `firebase-common-ktx` stays, because `firebase-crashlytics` 19.4.4 and `firebase-sessions` depend on it.
   - Check: build, tests, and a Crashlytics-off release smoke run.
3. **R8 rules** (`app/proguard/*.pro`, loaded from `app/build.gradle.kts:69-72`):
   - Drop the stale `android.support.v7` keeps (`proguard-support.pro:32-33`).
   - Drop `-dontwarn`/`-dontnote okhttp3`/`okio` (`proguard-okhttp.pro`), since OkHttp ships its own consumer rules.
   - Delete the two files that hold only comments (`proguard-graphview.pro`, `proguard-playservices.pro`).
   - Decide on the broad `-keep … extends java.lang.Exception` (`proguard-crashlytics.pro:19`) from what Crashlytics' docs say and from the mapping output.
     - Decided (2026-11-28): it stays. The docs call it optional, but without it R8 merged `HttpException` into Play Review's `zzu` and left no class for `InsertDistanceException`, which the uploaded mapping can't undo. The rule now has a comment saying so.
     - `proguard-support.pro` went whole: apart from the two v7 keeps it held only comments.
   - Check: `assembleRelease -x uploadCrashlyticsMappingFileRelease` with no new R8 warnings, a dex/mapping comparison, and a Crashlytics-off release smoke run.
4. **`:app` configures without `keystore.properties`.** `app/build.gradle.kts:41-44` casts the missing values.
   - Create the release signing config only when the file exists.
   - When it doesn't, `assembleRelease` fails with a clear message.
   - Check: move the file aside, then `./gradlew help assembleDebug` passes and `assembleRelease` gives the message. Put the file back.
5. ~~**Explicit `android:exported="false"`** on the activities in the about, faq, opensource and show-info manifests (settings already has it).~~
   - ~~Add a guard in `ActivityKonsistTest` that every activity declares `exported`.~~
   - Dropped 2026-11-29 (user's call): `false` is the default for an activity without intent filters, and since targetSdk 31 the build already fails if an activity with an intent filter leaves `exported` out. The redundant `exported="false"` on Launcher, Main and Settings were removed instead; the launcher alias keeps `exported="true"`.
6. **JUnit platform launcher.** Add `junit-platform-launcher` as `testRuntimeOnly` in `UnitTestConventionPlugin.kt` (~:52) and `JvmLibraryConventionPlugin.kt` (~:45), plus its catalog entry.
   - Check: the Gradle warning "automatic loading of test framework implementation dependencies" is gone, and the test count is unchanged.

## Group 2: toolchain

Today: AGP 8.13.2, Gradle 8.13, Kotlin 2.3.10, compile/target/min SDK 36/36/24, maps-compose 6.2.0, play-services-maps 20.0.0.

7. **Compatibility check** (read-only, no commit). Use the `agp-9-upgrade` skill and the official release notes to find:
   - the latest AGP 9.x and the Gradle it needs
   - the SDK 37 platform and API 37 emulator image in `sdkmanager`
   - what maps-compose 9 requires
   - whether Kotlin 2.3, KSP/Room, Koin, Konsist, the Firebase plugins and fastlane's build steps work with AGP 9

   Then report what blocks or changes what.
8. **Gradle wrapper**, bumped on its own if AGP 8.13 accepts the new version, else together with step 9.
9. **AGP 9.x**, following the `agp-9-upgrade` skill:
   - built-in Kotlin, so the Kotlin Android plugin is removed from `build-logic` (`AndroidApplicationConventionPlugin`, `AndroidLibraryConventionPlugin`, `ProjectExtensions.kt`)
   - the new DSL
   - changed `gradle.properties` defaults
   - `BuildConventionsKonsistTest` updated if the plugin IDs change

   Check: all unit tests, Konsist, lint, `assembleRelease`, a dex comparison, and a smoke run.
10. **compileSdk 37** (`libs.versions.toml:3`). targetSdk stays 36 in this step.
11. **maps-compose 9** (and play-services-maps if it requires a newer version). This fixes the leak.
    - Remove the comment at `MapContent.kt:112-116` and the "Known issues" bullet in `CLAUDE.md`.
    - Check: LeakCanary, before and after, with a dark-mode change within about a second of launch (`cmd uimode night yes`). Before, `MainActivity` leaks. After, no leak. Then the full map smoke run. [long-press]
12. **targetSdk 37.**
    - List the Android 17 behaviour changes for apps that target it (source-driven, official docs). Show which ones touch this app (location, intents, edge-to-edge, background work, back) before changing anything.
    - Raise `targetSdk`, then fix what's needed.
    - Check: a smoke run on an API 37 emulator, and one on API 34 for the older behaviour.

## Group 3: logging

13. **`ReleaseTree` keeps the message.** `LoggingInitializer.kt:48-53` drops message and tag when there's a throwable. Log them as a Crashlytics breadcrumb before `recordException`, and extend its test.
14. **Rejected API statuses as non-fatals.**
    - Today they are breadcrumbs only (`ElevationViewModel.kt:69`, `ShowInfoViewModel.kt:151`), and `AddressViewModel.kt:83-87` doesn't log them at all.
    - Add a small exception type in `:core:geocoding`, next to `HttpException`, carrying the API status. Log it with `Timber.e(exception, …)` in the three ViewModels.
    - Add tests per ViewModel. Checked with Crashlytics collection off.
15. **Timeouts on the shared client.** `GOOGLE_API_CLIENT` (`core/geocoding/.../di/GeocodingModule.kt:35-39`) has no timeouts.
    - Add `callTimeout`, plus connect and read timeouts.
    - Confirm that a timeout reaches the same user-facing path as a network failure today, instead of being logged as an unexpected bug.
    - Check: delay the network with `tc netem` (memory notes) until a search times out. Before, it spins for as long as OkHttp's defaults allow. After, it stops at the timeout with the network message.

## Group 4: platform polish

16. **Deprecated `Icons.Default.ShowChart`** → `Icons.AutoMirrored.Filled.ShowChart` (`MainScreen.kt:48,309`).
17. **Predictive back.** Set `android:enableOnBackInvokedCallback="true"` in the app manifest, so devices on API 33–35 get it too. With targetSdk 36+ it is already the default on 36+.
    - Check: Back on API 34 and 36 from the rail (`BackHandler` in `MainScreen.kt:152`), Show info, Settings, and the OpenSource detail.
    - Back with the chart open is your investigation and stays out of scope.
18. **Splash icon, checked first.** `styles.xml:31` uses the 108 dp launcher foreground bitmap (432 px at xxxhdpi), which Android 12+ draws at 240–288 dp.
    - Send you a screenshot of the splash on a high-density emulator (debug orange and release green).
    - Only if you find it blurry, ask for an SVG or trace a vector. Otherwise close the step without changes.
19. **Maximum list width on tablets** for the FAQ (`FaqScreen.kt:83`), About (`AboutScreen.kt:94`) and OpenSource (`OpenSourceListScreen.kt:109`) lists: centred, with `widthIn(max = …)`.
    - Put one shared value in `:core:design-system`.
    - Check: BEFORE/AFTER screenshots at tablet size (`wm size 1600x2560`, density 320), portrait and landscape, and on a phone (unchanged).

## Group 5: the two FABs

20. **My location FAB only with permission and a location fix.**
    - Today it is always drawn (`MainScreen.kt:316-323`), and a tap does nothing without a fix (`MainViewModel.kt:247`).
    - Add a UI-state flag for permission granted and `currentLocation` known. Base it on `MainUiState.isLocationPermissionGranted` (`MainUiState.kt:34`) and on `currentLocation`, the `MutableStateFlow` in `MainViewModel.kt:102`.
    - Hide the FAB otherwise. The `WAITING_FOR_LOCATION` hint covers the wait.
    - `MainViewModelTest` cases: no permission; permission but no fix; fix; permission revoked afterwards.
    - Check: screenshots of the three states, using `pm revoke`/`grant` and `adb emu geo fix`.
21. **Undo FAB** [long-press]
    - **`CoordinatesRepository.removeLast()`** in `:core:coordinates` (JVM module), with its test.
    - **`MainViewModel.onUndoClick()`:**
      - removes the last point and reopens the path: markers only, no line, no distance label, no profile (`triggerElevationUpdate = emptyList()`, as in `onMapClick`), and `isUserSelectingPoints = true`, so the next tap adds and a long press finishes
      - when no point the user placed is left, it clears the map as at the start of a new path. In current-position mode the location point appended by the app doesn't count. Track whether the path started from the location.
      - it works the same on a saved distance loaded from the list, and changes only the map, never the stored copy
    - **Visibility:** shown while there is a point to undo. Derive it from `coordinatesRepository.observeDistance()`, so it can't disagree with the map, the same way the hints follow `MapSituation`.
    - **UI:** a FAB in the bottom-right column, above Show chart, sharing the rail offset. Icon `Icons.AutoMirrored.Filled.Undo`.
      - New string for its label (`AccessibilityKonsistTest`). Show the English and Spanish for approval, then translate ca/fr/it/pt from Spanish and de from English.
    - Check that the hints follow, for example `ADD_OR_FINISH` returning after undo.
    - Tests:
      - both modes
      - undo while tapping, after a long press, and after a search
      - down to empty
      - on a loaded distance
      - that the saved distance is untouched
    - Check: a GIF of tap, tap, long press, undo, undo, undo in both modes, then your long-press check.

## Group 6: Polish, Greek and Romanian

Polish and Greek are translated from the approved English, and Romanian from the approved Spanish. You check only English and Spanish, so these three have no native check. Say so in the report for each language.

22. **App strings**, one commit per language (`values-pl`, `values-el`, `values-ro`).
    - About 136 strings in 11 modules, plus the new Undo label.
    - Check `plurals` for Polish's one/few/many forms and Romanian's few form.
    - Check: no missing translations (lint `MissingTranslation`), and screenshots of the map, Settings, FAQ and Show info in each language (`cmd locale set-app-locales`).
23. **Locale wiring.**
    - `localeFilters` in `app/build.gradle.kts:51`.
    - The supported-locales line in `CLAUDE.md`.
    - In `RELEASING.md` step 6: the locale count ("all 11 locales" → 14) and the translation sources.
24. **Play listing texts.**
    - `fastlane/metadata/android/` folders under Play's exact codes (check `pl-PL`, `el-GR`, `ro`), with title, short and full description.
    - Add the new locales to `StoreListingKonsistTest`.
    - Run `upload_store_listing.sh --validate-only` (I ask first). You run the real upload.
25. **Screenshots** for the three languages on the three devices.
    - `take_store_screenshots.sh` takes its language list from the listing folders. `store_screenshots.py` finds controls by their translated text, so add the pl/el/ro labels.
    - It runs in the background, and I report only the unfinished sets.
    - The new FABs change the map screen, so the other languages' sets are retaken at the next release (RELEASING step 9).

## Closing

26. **Docs and memory.**
    - `CLAUDE.md`: the Known issues bullet goes, plus the locales and toolchain lines.
    - The README test counts and `BRANCH_COVERAGE_REPORT.md`, if coverage moved.
    - Memory: this plan's progress, and remove the FAB, translation and toolchain "future" notes.

## Verification

- Per step: as listed above.
- End of the plan:
  - `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug`, compared with a baseline taken before step 1
  - `assembleRelease -x uploadCrashlyticsMappingFileRelease`, plus a Crashlytics-off release smoke run on API 37 and 34
  - LeakCanary clean after the dark-mode-at-launch case
  - a smoke run of both modes, search, a saved distance, Show info, Settings, rail on phone and tablet, and Undo and My location in every state, in en, es and one new language
  - your long-press pass over the [long-press] steps (11, 21)

## Left out

- **Not chosen now:** the map bugs:
  - the unit not refreshing on a drawn distance
  - 999.999 m shown as "1,000.00 m"
  - the offline toast on recreation, and the stashed `configChanges` step (`stash@{0}`, left as it is)
  - the Room error crash
  - Show info's double load
  - `setList`
  - the Elevation 4xx
- **Not chosen now:** the missing tests (Room transaction, the `onLoadDistancesClick` catch, Compose UI tests), CI, and Kover.
- **Yours:** chart visibility, Back with the chart open, and the MainActivity relays.
- **Kept as decided:** no backup rules. Arabic is not added.
- **Still open, needs your hardware:** the source of the stray second press (touchpad or the Pixel).
