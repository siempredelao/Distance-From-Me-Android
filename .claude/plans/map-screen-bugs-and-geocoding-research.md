# Sixth plan: map and screen bugs, toolbar titles, and the geocoding research

## Context

The leftovers plan is done. These are the items it left out, plus three ideas you asked me to note. They are worked in this plan:
- the toolbar shows the app name
- `MainUiState.showChart`
- the empty strip in Settings
- the offline toast
- the Room crash
- Show info's double load
- `setList`
- Elevation errors
- the geocoding API

Your decisions (2026-12-01):
- Geocoding: research only. You choose a provider, and its implementation is planned afterwards.
- `showChart`: keep today's chart behaviour exactly. Chart visibility stays yours.
- Offline toast: fix the toast only. `stash@{0}` (removing `configChanges` from MainActivity) stays as it is.

Not in this plan:
- 999.999 m shown as "1,000.00 m"
- the missing tests (Room transaction, `onLoadDistancesClick` catch, Compose UI)
- CI and Kover
- Back with the chart open, and the MainActivity relays
- the camera under the search bar
- the map's late redraw

## How each step is worked

- One step at a time. Before the first edit I say what the step changes and how it's checked. At the end I report before/after repro steps, visual evidence where there is something to see, and the diff. I commit only when you ask.
- Bugs: a unit test that is red on today's code, then the fix.
- Checks per step: the touched modules' `testDebugUnitTest`, plus `:tools:konsist:test` and `lint` compared with the baseline taken before step 1.
- Emulator: `ANDROID_SERIAL=emulator-5554`, AVDs `Pixel_4a_API_36` and `_API_37`, SDK at `/home/david/bin/android-sdk`.
  - Build first, stop the Gradle daemons, check swap, then start the emulator.
  - Make few Geocoding and Elevation calls.
- New strings in all 10 locales. You approve the English and Spanish first. ca/fr/it/pt/ro are translated from the Spanish, de/pl/el from the English.

## Steps

### 1. The Room error crash
- **Finding:** `MainViewModel.observeStoredDistances()` (`app/.../main/presentation/MainViewModel.kt:179`) is `launchIn(viewModelScope)` with no `catch`. A Room failure on that flow crashes the app at launch.
- **Fix:** add `.catch { logUnexpectedFailure(TAG, it) }` (`:support:coroutines`). The "Load distance" item then stays hidden.
- **Test:** `MainViewModelTest`, where `getDistancesUseCase()` returns a flow that throws. The ViewModel must not fail and `showLoadMenuItem` must stay false.
- **Device repro:** on the debug build, raise the database's `user_version` above the app's, so Room refuses the downgrade (`run-as`, if `sqlite3` is on the AVD). Before: a crash at launch. After: the map opens without the menu item. If the AVD has no `sqlite3`, the unit test is the evidence.

### 2. `setList` becomes an atomic `replaceAll`
- **Finding:** the private `CoordinatesRepository.setList` extension (`MainViewModel.kt:542`) is `clear()` plus one `append` per point. Observers such as `isUndoAvailable` see an empty list and then each partial path.
- **Fix:**
  - `CoordinatesRepository.replaceAll(list)` → `BaseCoordinatesRepository` → `CoordinatesMemoryDataSource.replaceAll`, which sets the value once.
  - The extension is removed, and `onDistanceToShowSelected` calls `replaceAll`.
- **Tests:** `CoordinatesMemoryDataSourceTest` (one emission, the new list) and `BaseCoordinatesRepositoryTest` (delegation).
- Nothing changes on screen. A loaded distance is checked on the emulator once.

### 3. Show info loads twice
- **Finding:** `ShowInfoViewModel.load` (`features/show-info/.../ShowInfoViewModel.kt`) launches with no job of its own. Refresh while a load runs starts a second pair of reverse-geocoding calls, and the slower one wins.
- **Fix:** keep `loadJob: Job?`. `onRefresh` does nothing while it is active, which saves API calls compared with cancel-and-restart.
- **Test:** `ShowInfoViewModelTest`: two refreshes while the use case is suspended make one call per address.
- **Device repro:** netem delay plus two quick Refresh taps. Logcat shows 4 geocode URLs before the fix and 2 after.

### 4. Elevation (and Geocoding) errors sent as HTTP 4xx
- **Finding (checked 2026-12-01 with curl, no key):**
  - Google answers `INVALID_REQUEST` with **HTTP 400 and the usual JSON body**, `{"status": "INVALID_REQUEST", "error_message": …}`, for both Elevation and Geocoding. `REQUEST_DENIED` still comes with 200.
  - `getGoogleApiJson` (`core/geocoding/.../data/GoogleApiRequest.kt`) throws `HttpException(code)` on any non-2xx without reading the body.
  - So the modelled `Rejected` status is lost. It is logged as an unexpected non-fatal ("HTTP 400") instead of `ElevationRejectedException` / `GeocodingRejectedException`.
- **Fix:** on a non-2xx response, try to decode the body as `T`. If it isn't valid JSON (an HTML 503, for example), throw `HttpException(code)` as today. Update the KDoc.
- **Tests:**
  - `ElevationRemoteDataSourceTest`: 400 with a JSON body gives the entity with `INVALID_REQUEST`, and 503 with HTML still throws.
  - The same pair for `AddressRemoteDataSource`, in a new test with the same fake-interceptor pattern.
- No device check: the app can't send an invalid request by itself. The tests and the curl output are the evidence.

### 5. The offline toast on recreation
- **Finding:** `MainViewModel.onStart()` runs from `MainActivity.onCreate`, so every recreation shows "No internet connection" again: dark mode, locale, font scale, resizing.
- **Fix:** check the connection once per ViewModel, in `init` or behind a flag like `isObservingStoredDistances`. `stash@{0}` is not touched.
- **Test:** offline, two `onStart()` calls with `onConnectionIssueShown()` between them raise the issue only once.
- **Device repro:** with Wi-Fi and data off, open the app and run `cmd uimode night yes`. Before: a second toast. After: none.

### 6. Remove `MainUiState.showChart`
- **First:** record today's chart behaviour on the emulator (screen recording). Draw a distance with a profile: does the chart stay open, or close and leave only the FAB? Then open it with the FAB, draw again, and close it.
- **Change:**
  - Remove `MainUiState.showChart`, its reset in `resetMap()` and `onShowChartHandled()`.
  - Rewrite MainActivity's `LaunchedEffect(elevationUiState.showChart, mainUiState.showChart)` so that it does exactly what it does today, with the always-false field gone. Add a comment that chart visibility is still open.
- **Tests:** update the `MainViewModelTest` cases that read the field.
- **Evidence:** the same recording after the change, frame for frame the same behaviour.

### 8. Toolbar titles for Settings and Show info
- **Finding:**
  - `SettingsActivity` has no `android:label`.
  - Show info uses `@string/app_name` both in its manifest and in `ShowInfoScreen.kt:118`.
- **Change:**
  - New `settings_title` in `:features:settings`, using the rail's wording ("Settings", "Preferencias"…), as the activity label.
  - New Show info title string as its label and `TopAppBar` title. I propose "Distance details" / "Detalles de la distancia" for your approval.
  - Both strings in all 10 locales.
- **Evidence:** screenshots of both screens before and after, in en and es, and one in pl.

### 9. The empty strip in Settings on Android 17
- **First:** reproduce on the API 36 and API 37 AVDs, in portrait and landscape.
- **Likely cause:** the edge-to-edge forced by targetSdk 35+ combined with `android:fitsSystemWindows="true"` on the root `LinearLayout` (`activity_settings.xml`). The status bar area shows the window background instead of the green toolbar.
- **Fix:**
  - `enableEdgeToEdge(SystemBarStyle.dark(TRANSPARENT))`, as the other screens do, and drop `fitsSystemWindows`.
  - The toolbar takes the status-bar and side insets as padding, so its colour runs under the status bar.
  - The preference container takes the navigation-bar insets.
- **Evidence:** screenshots before and after on both AVDs, in portrait and landscape, with the unit dialog open.

### 10. Geocoding replacement: research only
- **Output:** a read-only comparison, with no code. It covers:
  - Android's `Geocoder` (on-device API, the async API from 33, behaviour without Play Services)
  - Google Places API (New)
  - Mapbox, HERE, Geoapify, LocationIQ, OpenCage, and Photon/Nominatim (public usage policy)
- **Criteria:**
  - reliability and error model
  - free quota and price at our volume
  - licence terms for showing results on a Google map and for saving the coordinates
  - quality of address search for the top countries (Poland, Spain…)
  - languages
  - effort to plug into `AddressRepository`, which stays the seam
- **End:** you pick a provider, and its implementation is planned then. Elevation is out of scope unless you widen it.

## Closing
- Docs:
  - CLAUDE.md, if a convention changed (for example `replaceAll`, or the error-body handling of `getGoogleApiJson`)
  - `BRANCH_COVERAGE_REPORT.md` and the README test counts, if coverage moves noticeably
- Memory:
  - this plan's progress
  - delete the `toolbar-shows-app-name` note and the `showChart` line in `map-behaviour-decisions`
  - update `replace-geocoding-api` with the research result

## Verification (end of the plan)
- `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug`, compared with the pre-plan baseline.
- `assembleRelease -x uploadCrashlyticsMappingFileRelease`.
- Smoke run on API 37 (debug) and a release smoke run on the `screenshots` build. It covers:
  - drawing in both modes, a unit switch with a distance and its chart, and load and Undo on a loaded distance
  - Show info with Refresh, Settings and its title, in en, es and pl
  - offline launch and a dark-mode toggle
