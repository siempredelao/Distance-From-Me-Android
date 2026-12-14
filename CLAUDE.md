# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

*Distance From Me* is an Android app (package `gc.david.dfm`) for calculating straight-line distances on a Google Map, with geocoding search, elevation profiles, and saved distances. Kotlin, Jetpack Compose, Coroutines/Flow, Koin, and Room. It is a multi-module Gradle project organised by feature and follows MVVM + Clean architecture.

## Commands

```bash
./gradlew assembleDebug                      # build debug APK (versionNameSuffix "-dev")
./gradlew installDebug                       # install on a connected device or emulator
./gradlew testDebugUnitTest                  # all unit tests, all modules (JVM modules alias it to `test`)
./gradlew :features:address:testDebugUnitTest # one Android module (JVM modules: ./gradlew :core:units:test)
./gradlew :app:testDebugUnitTest --tests "gc.david.dfm.main.presentation.MainViewModelTest"          # one class
./gradlew :app:testDebugUnitTest --tests "gc.david.dfm.main.presentation.MainViewModelTest.someTest*" # one method (pattern)
./gradlew :tools:konsist:test                # Konsist architecture and convention guards (JVM module, not part of testDebugUnitTest)
./gradlew lint                               # Android lint (app/lint.xml is empty, so defaults apply)
```

Build types are `debug`, `release` and `screenshots` (only for the Play Store screenshots, see below). `release` and `screenshots` are signed with the key in `keystore.properties` at the repo root. It is gitignored and holds `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Without it, debug builds, tests and lint still work, and a build that packages `release` or `screenshots` stops at once with a message.

API keys live in gitignored `other.xml` string resources: `maps_api_key` in `app/src/main/res/values/other.xml`, and `maps_geocode_api_key` in `core/geocoding/src/{main,debug,release}/res/values/other.xml`. A fresh clone won't build until these exist.

SDK levels, app `versionCode`/`versionName`, and all dependency versions are in `gradle/libs.versions.toml`. A release bump means editing `appVersionCode` and `appVersionName` there.

Shared build setup lives in the `build-logic/` included build. Every module applies these convention plugins instead of configuring them itself; `BuildConventionsKonsistTest` keeps it that way:
- `dfm.android.application`, `dfm.android.library`: AGP with its built-in Kotlin, SDK levels and Java 17, which also sets the Kotlin JVM target.
- `dfm.android.compose`: the Compose compiler, `buildFeatures.compose`, the Compose BOM and preview tooling.
- `dfm.jvm.library`: a plain Kotlin JVM module with the same targets and JUnit 5, plus a `testDebugUnitTest` task that runs `test`.
- `dfm.unit-test`: JUnit 5, Mockito, `kotlinx-coroutines-test`, and `:support:test` in Android modules.

## Architecture

### Module graph
Modules are grouped by role, and each group may only depend inwards. `ModuleGroupsKonsistTest` checks both imports and `project(...)` dependencies:

| Group | Holds | May depend on |
|---|---|---|
| `:features:*` | screens and their ViewModels | `:core`, `:support` (never another feature) |
| `:core:*` | domain and data shared by features | `:core`, `:support` |
| `:support:*` | technical helpers with no app domain | `:support` |
| `:tools:*` | build-time checks | nothing |

`:app` sits outside the groups and depends on all of them. It owns `MainActivity` (the Compose map screen), `LauncherActivity` (checks Play Services, then opens the map; launchers see it under its former name through an `activity-alias`), the map hints in `onboarding`, `AppNavigator`, the location and distance-mode code, `PermissionChecker` and `BuildConfigProvider`.

- Features: `:features:about`, `:features:address` (only the search `AddressViewModel`), `:features:app-update`, `:features:elevation`, `:features:faq`, `:features:feedback`, `:features:opensource`, `:features:settings`, `:features:show-info`.
- `:features:app-update`: offers a new version with the Play In-App Updates API, as a flexible update (downloaded while the app is in use). It has no screen: `MainActivity` opens Google's dialog with `AppUpdateStarter`, never over the location permission dialogs, and shows the "Restart" snackbar for a downloaded update. `ObserveAppUpdateUseCase` holds the rules of the offer: Play has known about the version for 3 days, and the user hasn't refused one in the last 7. Play only answers a build installed from it: to see the flow elsewhere, bind a `FakeAppUpdateManager` in place of the manager in `appUpdateModule` for that one build (it doesn't draw the dialog), and check the real flow with internal app sharing.
- `:core:address`: geocoding and reverse geocoding (remote data source, repository, use cases, `GeocodingResult`) and `GeocodingErrorMessageMapper` with its strings. Used by `:features:address`, `:features:show-info` and `:app`.
- `:core:coordinates` (JVM): `Coordinates`, `DistanceCalculator` (distance, destination from a distance and bearing, perimeter, area of a spherical polygon, and `canEnclose`, the rule for when points can close into a shape), and the `CoordinatesRepository` backed by one in-memory list of points, which the map writes and Show info reads. The repository also holds whether the points are a closed shape: any change of points reopens it, except `replaceAt`, which moves one point and keeps it closed. A saved distance is always the open path.
- `:core:design-system`: the Compose theme (light and dark, both on the brand green, without dynamic colour), shared UI pieces and the launcher icon (orange in `src/main`, overridden by the green one in `src/release`).
- `:core:distances`: the Room database (`DFMDatabase`) plus the distance and position use cases. Room schemas are exported to `core/distances/schemas/`. Commit the new schema JSON when you change entities.
- `:core:geocoding`: the client for the Google Maps web services (Geocoding and Elevation): the `GOOGLE_API_CLIENT` `OkHttpClient`, whose interceptors measure each request (`:support:performance`) and add the API key, plus `getGoogleApiJson`, `googleApiJson`, `HttpException` and `toPlainString` for query values. Its key provider, `GeocodeApiKeyProvider`, is internal. Those requests can cost money, so `IsGoogleApiEnabledUseCase` (flag `google_api_enabled`, on by default) can stop them remotely: the address and elevation use cases ask it and, when it is off, return `Rejected(KILL_SWITCHED)` without calling the repository. A new use case that calls these APIs must ask it too.
- `:core:settings`: the settings repository (`SettingsRepository`, backed by the default `SharedPreferences`) that the map, elevation and Show info screens read. `:features:settings` is only the screen that edits those preferences, through `res/xml/settings.xml`, so keys changed on one side must change on the other.
- `:core:units` (JVM): `UnitSystem`, `UnitConverter` (distances, altitudes and areas, with `toMetres` for typed distances) and `UnitFormatter`.
- `:support:android`: thin wrappers over the Android framework: `ResourceProvider`, `ConnectionManager`, `tryStartActivity`, `collectOnStarted`, `UiUtils` and their toast strings, and `AppVersionProvider`.
- `:support:coroutines`: `launchCatching`, `suspendRunCatching`, `logUnexpectedFailure` and the IO `CoroutineDispatcher` binding.
- `:support:navigation`: `Navigator` and `Route` (see Navigation).
- `:support:performance`: Firebase Performance Monitoring. `PerformanceInterceptor` is an OkHttp interceptor that measures requests, without the query of their URL. `PerformanceTracer` times custom traces: `MainActivity` uses it for `map_load`, from its creation to the first load of the map (a recreated Activity isn't timed). The Firebase Gradle plugin isn't applied, because it doesn't instrument the `okhttp3` packages, where the app's calls are made. The manifests of `debug` and `screenshots` deactivate collection, so only `release` sends data. To see what the SDK does in logcat, add the meta-data `firebase_performance_logcat_enabled` = `true` for that one build.
- `:support:remote-config`: switches that turn a feature on or off without a release, the boolean parameters of Firebase Remote Config. `RemoteFlags.isEnabled(key, default)` reads the last activated value, and every caller gives the `default` it has until one has been downloaded; `RemoteConfigInitializer` in `:app` calls `refresh()` at start, at most once an hour (every start in `debug`). To add a gate, write a `*UseCase` that owns the key, in the module whose behaviour it switches, and create the parameter in the Firebase console. There are two: `about_video_tutorial_enabled` (`:features:about`, the link to the video tutorial, off by default) and `google_api_enabled` (`:core:geocoding`). `debug` and `release` share the parameters: to give `debug` another value, add a condition on an app version containing `-dev`.
- `:support:test`: `CoroutineExtension`, the JUnit 5 extension that swaps `Dispatchers.Main`.
- `:tools:konsist`: a plain Kotlin JVM module whose tests use Konsist to parse every module's sources and enforce the conventions in this file: module groups, build conventions, layer dependencies, UI models (no domain models, immutable collections, no `var`), use case and ViewModel shape (at most 12 constructor parameters), composables with at most 15 parameters, repository naming, Koin registration and navigator scope, Activity `open` functions, no light system bars in dark mode, previews of themed screens in light and dark, accessibility labels, license headers, no performance data from `debug` and `screenshots` builds, and test presence. When you add a convention, add a guard there too.

A new module that only needs Kotlin, the JDK, coroutines or Koin core is a JVM module (`dfm.jvm.library`, with `libs.coroutines.core` rather than the Android `libs.coroutines`). Anything that touches the Android framework, resources, ViewModels or Compose is an Android library (`dfm.android.library`). A JVM module can't depend on an Android library.

### Navigation
Each screen is its own Activity, launched through a `companion object { fun open(activity) }`. Only the open source licences Activity uses Navigation Compose, inside itself: a `NavHost` from its list to a licence's detail, with `@Serializable` routes.

Screens in another module are opened through `:support:navigation`, so features never import each other:
- `Route` is a sealed interface of destinations (`About`, `Faq`, `OpenSourceLicenses`, `Settings`, `ShowInfo`); a destination that needs arguments becomes a data class.
- `navigator.navigate(Route.Settings)`; the caller gets its navigator with `private val navigator: Navigator by inject { parametersOf(this) }`.
- `:app`'s `AppNavigator(activity)` maps each route to its Activity's `open`, so a new route doesn't compile until it has a branch there.
- Koin creates a navigator per Activity (`factory`), because it holds that Activity. `DependencyInjectionKonsistTest` forbids binding it as a `single`.
- If the routes grow well beyond a handful, reconsider this setup (see the comment on `Route`).

### The map screen's pieces
`MainViewModel` and `MainScreen` are split so that neither grows into one class that does everything:
- `MainViewModel` stays one ViewModel and delegates to collaborators in `:app`'s `main/presentation`: `PathEditor` (`path/`, the points and the shape: taps, long press, search, undo, reset, drag, close the shape, project a point, with its `PathState`), `LocationTracker` (`location/`), `StoredDistancesLoader` (`distances/`, the saved distances for the load dialog and the rail) and `MapLabelsMapper` (`mapper/`, the labels of distances, areas and projected points; it takes the measures and the `UnitSystem`, never a repository). It combines their state into `uiState` and exposes `buttons` (`MapButtonsUiState`: undo, close shape, project a point, my location).
- `MainScreen` only lays out the `Scaffold`, the map and the top column. Its parts are composables in `components/` (`MapContent`, `MapFabColumn`, `MainDialogs`, `MainRailHost`), and `MainRailState`, from `rememberMainRailState()`, holds whether the rail is expanded, its seekable transition and the back gesture.
- What the user does goes in `@Immutable` groups of lambdas, each defined by the component that uses it (`MapActions`, `ButtonActions`, `DialogActions`, `RailActions` in `components/`, so `components` never imports from `screen/`). `MainScreenActions` in `screen/` holds them with `TopActions`, and `MainActivity` builds it inside a `remember`. The screen's state arrives as `MapUiState`, `MapButtonsUiState`, `MapChartUiState` and `MainDialogsUiState`.

### Editing the path on the map
- Every point of a drawn distance has a marker: the ends keep their pin and the middle points are dots (`MarkerData.index`, `isDraggable`). A long press and a drag moves one, `MainViewModel.onMarkerDrag` redraws the lines while the finger moves and `onMarkerDragEnd` stores the point (`replaceAt`) and recomputes the distance and elevation. In current position mode the first point, the device's location, can't be moved. A loaded distance becomes a manual one once it is edited.
- A button in the FAB column (with at least one point) opens a dialog to project a point from the last one by distance and bearing (`calculateDestination`). With three or more points, another closes the path into a shape that shows its area and perimeter on the map and in Show info, in place of the distance. Dragging doesn't reopen the shape, and undo reopens it without removing a point.

### Map hints
The hints on the map live in `:app`'s `onboarding` package:
- `MapHintProcessor` (domain) picks the hint from the current `MapSituation`, so a hint can't disagree with what is on the map. `MainViewModel` passes it the situation as a `Flow` and exposes the result as `hint`; `TransparentSearchBar` shows it as its title, in a `MapHintPill` that holds the text and its close button.
- Events (`MapHintProcessor.onEvent` with a `MapHintEvent`) only retire hints: a hint the user closed, or whose advice they followed, isn't shown again. `WAITING_FOR_LOCATION` is never retired (`isShownOnce = false`).
- `HintRepository` stores the names of the retired `MapHint`s, so renaming one shows its hint again.
- A hint about something only `MainActivity` knows takes it from there: `LINE_OF_SIGHT` is about the eye switch of the elevation chart, so `MainActivity` reports whether the chart is open with it (`onLineOfSightSwitchVisibilityChanged`), and the hint shows only while it is, before the others.

### Layering inside a feature module
Packages are `data/` → `domain/` → `presentation/` → `di/`:
- `data/`: `*RemoteDataSource` (OkHttp calls to Google Geocoding/Elevation APIs, parsed with kotlinx.serialization using the shared `googleApiJson` from `:core:geocoding`, on the injected IO `CoroutineDispatcher`) or `*DiskDataSource`. `Base*Repository` implements the domain `*Repository` interface. `data/mapper/*EntityDataMapper` turns entities into domain models.
- `domain/`: repository interface, domain models, and `*UseCase` classes with a single `operator fun invoke(...)`, either `suspend` and returning a value, or non-suspending and returning a `Flow` or a value that is quick to read. Model outcomes the caller is expected to handle as a domain sealed type (for example `GeocodingResult` in `:core:address`) rather than `kotlin.Result`. Let unexpected failures (network, parsing, bugs) propagate: ViewModels launch with `launchCatching` from `:support:coroutines`, and `suspendRunCatching` is only for turning a failure into a value where it must not cancel sibling calls. Never swallow `CancellationException`: rethrow it from any broad catch.
- `presentation/`: a `ViewModel` that exposes `StateFlow<*UiState>`, UI mappers, and Compose `screen/`. `:features:settings` still uses a preference `Fragment`. `:features:elevation` has no screen: its `ElevationChart` composable draws the profile on a `Canvas`, and `:app` shows it on the map. For a path of exactly two points the chart can also draw the line of sight (`LineOfSightCalculator`, from eyes at 1.7 m to the ground at the other end, with the Earth's curvature and standard refraction). When the terrain is in the way it tells where the line first goes under it, and how far the observer sees along the path, which can be short of the crest of a hill that is seen from below. It is computed from the terrain alone, so buildings and trees are not in it, and with the 100 samples of the Elevation API a narrow obstacle between two samples can be missed. An eye button on the chart turns it on and off (off by default, and `ElevationViewModel` remembers the choice until the app is closed; it is not a setting). What is drawn over the map has a dark halo, because the map can be any colour.
  - UI models (`presentation/model`) hold no domain models: map them to a UI model first (`CoordinatesUiModel`, `AddressUiModel`). Domain modules don't run the Compose compiler, so Compose treats their classes as unstable. `ArchitectureKonsistTest` lists the few exceptions.
  - UI models and composable parameters use `ImmutableList`, `ImmutableSet` or `ImmutableMap` (`kotlinx-collections-immutable`) instead of `List`, `Set` or `Map`, and UI models have no `var` (`ComposeStabilityKonsistTest`).
  - A sealed type is a sealed class in `presentation/model`, so that Compose infers it as stable, and a sealed interface in `domain/model`.
- `di/`: a Koin `module { }` (for example `addressModule`). **Every new Koin module has to be added to `startKoin { modules(...) }` in `app/.../DFMApplication.kt`.** Constructor injection uses positional `get()` calls, so a changed constructor signature means updating the matching `get()` count in the module.

App startup work (Firebase, Timber, Maps SDK, default unit) goes through `Initializer`s, which are registered in `appModule` and run from `DFMApplication.onCreate`.

## Testing conventions
- JUnit 5 (Jupiter) on every module via `useJUnitPlatform()`, with Mockito + mockito-kotlin (`mock<>()`, `whenever`) and `kotlinx-coroutines-test` (`runTest`).
- ViewModel tests register `@JvmField @RegisterExtension val coroutineExtension = CoroutineExtension()`.
- A module with unit tests applies the `dfm.unit-test` convention plugin, which adds JUnit 5, Mockito and `kotlinx-coroutines-test`, plus `:support:test` in Android modules. JVM modules can't use `:support:test`, an Android library, and have no Main dispatcher to swap.
- The project aims for a test for every UseCase, Repository, Mapper, Formatter, and ViewModel. `BRANCH_COVERAGE_REPORT.md` and the Testing section of `README.md` record a JaCoCo measurement, which the build doesn't run, so update them when coverage changes significantly.

## Prepare for release
When the user asks to prepare a release, or to tag and merge one after its Play Store upload, read [RELEASING.md](RELEASING.md) first and follow its steps in order. Don't start either phase unasked.

Play Store work lives in `scripts/` (the fastlane uploads of a release and of the listing, and the screenshots), `fastlane/metadata/` (the listing texts and release notes, see `fastlane/README.md`) and `art/` (the pictures, git-ignored, see `art/README.md`). The screenshots use the `screenshots` build type (`app/src/screenshots`): release with canned addresses and elevation, never uploaded.

## Known issues
- A release build uploads its mapping file to Firebase. Exclude `uploadCrashlyticsMappingFileRelease` for local builds that aren't a release, and remember that running such a build reports to the production Crashlytics and Performance Monitoring projects.

## Conventions
- Every source file starts with the Apache 2.0 license header, "Copyright (c) 2026 David Aguiar Gonzalez".
- Code style follows `code-style/settings.jar` (Android Studio code style export).
- Commit messages follow the style at https://chris.beams.io/posts/git-commit/ (imperative subject line). Work happens on `develop` and is merged into `master` for releases.
- Supported locales are en, ca, de, el, es, fr, it, pl, pt, and ro (`localeFilters` in `app/build.gradle.kts`). New user-facing strings need translations for all of them.
- Android 13+ users can pick the app's language apart from the phone's. AGP builds the list from `localeFilters` (`generateLocaleConfig`, with the default locale in `app/src/main/res/resources.properties`), so a new locale only needs adding to `localeFilters`.
