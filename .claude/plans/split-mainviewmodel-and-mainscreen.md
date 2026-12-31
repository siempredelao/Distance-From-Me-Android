# Plan: split MainViewModel and MainScreen

## Context

Both files grew with the eighth plan (adaptive layout, project a point, move a point, closed shapes, line of sight) and the author calls them a code smell (noted 2026-12-10 in `future-plan-ideas`):

- `MainViewModel.kt`: 754 lines, 16 constructor parameters, about 45 functions, and `MainViewModelTest` has 1,683 lines and 133 tests. It mixes six concerns: location and permissions, editing the path (tap, long press, search, project, drag, close, undo, reset), stored distances, the side rail and distance mode, the hint, and about ten `on...Handled` one-shot callbacks. The label formatting (`plotDistances`, `toClosedShape`, the unit of the dialog) sits in it too.
- `MainScreen.kt`: 468 lines and 44 parameters, 30 of them `on...` lambdas. It holds the rail (state, transition, back gesture, scrim), the FAB column and the dialogs.
- `MainActivity.kt` (371 lines) builds all those lambdas inline and collects `uiState`, `hint`, `isUndoAvailable`, `canCloseShape` and `canProjectPoint` as five separate flows.

Decisions made by the author (2026-12-11):

- **ViewModel:** collaborators inside one `MainViewModel`, which stays the only ViewModel. No new ViewModels, so `MainActivity` keeps its glue and the zoom to the first location doesn't cross ViewModels.
- **Screen:** split it into composables per area and group the `on...` lambdas into a stable `MainScreenActions` class built by `MainActivity`.
- **Not in scope:** the `on...Handled` one-shot flags (they follow Google's state-consumed pattern, and changing them to events risks losing them over a configuration change); splitting `MainActivity.setContent` into a `MainRoute`; `AppNavigationRail`, `MapContent` and `TransparentSearchBar`.

This is a behaviour-preserving refactor: nothing visible changes. The 133 `MainViewModelTest` cases are the safety net, so every step must leave them green (moved, not weakened).

Targets at the end: `MainViewModel` about 300 lines and at most 12 constructor parameters, `MainScreen` about 150 lines and at most 12 parameters.

## How each step is run

- This plan file is committed alone, before step 1.
- Before the first edit of a step, say what it changes and how it is checked. Don't start the next step before committing the current one. Chat in Spanish, code, comments and commits in English.
- Every step ends with its diff in the reply (a diff block, not a pointer), before and after reproduction steps, and the commit only after the author says so.
- A step that moves code moves its tests with it. New files start with the Apache 2.0 header. Every new Mapper gets a test (Konsist).
- After each step: `./gradlew :app:testDebugUnitTest`, `./gradlew :tools:konsist:test`, and for UI steps `assembleDebug` plus the emulator check below. Build, stop the Gradle daemons, then start the emulator (API 36, `-no-snapshot`), and never both at once.
- Constructor changes mean updating the positional `get()` calls in `AppModule.kt:66` (`viewModel { MainViewModel(get(), ...) }`) and `createViewModel()` in `MainViewModelTest.kt:1420`. New collaborators are Koin `factory`s in `appModule`, created per ViewModel.

## Steps

### 0. Commit the plan
Only this file.

### 1. Labels out of the ViewModel: `MapLabelsMapper`
- New `app/.../main/presentation/mapper/MapLabelsMapper.kt` (test `MapLabelsMapperTest`), with the formatting that `MainViewModel` does today: the distance label (`unitFormatter.formatDistance` in `plotDistances`, line ~720), the closed-shape labels (`toClosedShape`, line ~735, with `calculateArea`, `calculatePerimeter` and the two `map_shape_*` strings) and the project dialog model (`ProjectPointDialogUiModel(unitFormatter.getLargeDistanceUnitLabel(...))`, line ~450). The typed distance to metres (`unitFormatter.toMetres`, line ~471) is a conversion, not a label: it stays in the ViewModel and moves to `PathEditor` in step 4b.
- It depends only on `UnitFormatter` and `ResourceProvider`, not on a repository or `DistanceCalculator`: it receives the measures already calculated and the `UnitSystem` as parameters (decided 2026-12-11, so mappers don't depend on repositories). The caller reads the unit setting on every call, so the ViewModel keeps its `unitSystem` getter until `PathEditor` takes `plotDistances` in step 4a.
- `MainViewModel` keeps `unitFormatter` only for `toMetres` until step 4b (17 constructor parameters meanwhile, one more than before); `resourceProvider` stays for the first-point error.
- Check: the existing `MainViewModelTest` labels tests pass unchanged except for how the mapper is built.

### 2. One state for the buttons
- `isUndoAvailable`, `canCloseShape` and `canProjectPoint` are three separate flows, plus `isMyLocationButtonVisible` in `MainUiState`. Replace the four with one `MapButtonsUiState(canUndo, canCloseShape, canProjectPoint, showMyLocation)` (a data class in `presentation/model`, no `var`) exposed as `val buttons: StateFlow<MapButtonsUiState>` and built from `coordinatesRepository`, the distance mode and the location, as today.
- `MainActivity` collects one flow instead of four and passes the fields to `MainScreen`. This answers the author's question about `canProjectPoint`: it doesn't go inside `MainUiState` because it derives from the repository, not from the UI state.
- Check: tests for each flag move into one group; `MainScreen` previews and behaviour unchanged.

### 3. Location and permissions: `LocationTracker`
- New plain class in `app/.../main/presentation/location/`: owns `currentLocation: StateFlow<Coordinates?>`, `isPermissionGranted: StateFlow<Boolean>`, `appHasJustStarted`, `trackLocation()` (today's `trackLocation` and `onLocationChanged`) and `refreshPermission()` (`onLocationPermissionChanged`). Dependencies: `LocationRepository`, `PermissionChecker`.
- `MainViewModel` keeps the handlers that talk to the UI (`onLocationPermissionDenied`, the snackbar and request flags, `onMyLocationButtonClick`) and the first-fix `ZoomTo` of the camera, using the tracker's flows. It loses `locationRepository` and `permissionChecker`.
- The `isLocationPermissionGranted` field of `MainUiState` becomes a derived value, still collected by the ViewModel so `MainActivity` doesn't change.
- New `LocationTrackerTest`. Check: the location tests of `MainViewModelTest` (given `givenLocationTracked`) keep passing.

### 4a. The path editor: taps, long press, search, undo, reset, move and close
- New `PathEditor` in `app/.../main/presentation/path/` (Koin `factory`), owner of the path-drawing state that is not UI: `isUserSelectingPoints`, `pathStartsAtLocation`, and of the `mapState` slice: markers, polylines, polygon, `clearMap`, camera, plus `triggerElevationUpdate`. It exposes them as one `StateFlow<PathState>` (so the two change together) that `MainViewModel` combines with the rest into `MainUiState`, so `MainActivity` still reads `mainUiState.mapState`.
- Moves in: `onMapClick`, `onPositionByNameResolved`, `finishPath`, `onUndoClick`, `resetMap`, `plotDistances`, `toMarkers`, `isDistanceDrawn`, `isPointMovable`, and (changed from the first version of this plan, where they were 4b) `onMarkerDrag`, `onMarkerDragEnd` and `onCloseShapeClick`: they only need the editor's inside, so leaving them in the ViewModel would have meant making six members public for one commit. The camera updates and the `...Handled` flags of the map move in too, because the editor owns that slice.
- The editor takes what it needs as arguments, so it doesn't depend on `LocationTracker` or the hint: `onMapClick(coordinates, location)`. The hint events (`MapTapped`, `MapLongPressed`, `PointMoved`) and the `currentSituation` stay in `MainViewModel`, which calls the editor after sending them. The first-point error is returned as a `FinishResult` and the ViewModel turns it into `errorMessage`.
- Dependencies that leave the ViewModel for the editor: `mapStateMapper`; the editor takes `coordinatesRepository`, `distanceModeRepository`, `distanceCalculator`, `settingsRepository`, `mapStateMapper` and `MapLabelsMapper`. The ViewModel keeps what project a point and the buttons still use.
- New `PathEditorTest`: the tap, long press, search, undo, reset, drag, shape and marker tests move out of `MainViewModelTest`; the ViewModel keeps one test per delegate that proves the wiring (events sent, state combined, buttons), and the hint and button tests.
- Risk and check: ordering of state updates (the tests read `uiState` right after each call), and the elevation trigger. Emulator: draw 3 points and a long press, drag a middle point, close the shape, undo until empty, switch distance mode.

### 4b. The path editor: project a point
- Move `onProjectPointClick`, `onProjectPointDismiss` and `onProjectPoint` (with `toMetres`, `unitFormatter` and `calculateDestination`) into the editor. The dialog state (`projectPointDialog`) goes to `PathState`, so closing the dialog and drawing the point are one change, and `MainUiState` still carries the field (the ViewModel copies it), so `MainActivity` doesn't change. The editor gets `UnitFormatter` as a dependency and `projectPoint(distance, bearing, location)` returns whether a point was projected.
- The `MapLongPressed` hint event stays in the ViewModel, which takes the situation before calling the editor and sends the event only when a point was projected, as before.
- `MainViewModel` loses `settingsRepository`, `unitFormatter`, `mapLabelsMapper`, the `unitSystem` getter and `coordinates`.
- Tests for projecting move to `PathEditorTest`; the ViewModel keeps two for the wiring and two for the hint.
- Check on the emulator: project 0.1 km at 90°, undo the projected point.

### 5. The stored distances out of MainViewModel
- `StoredDistances` is already a domain model, so the collaborator is `StoredDistancesLoader` (in `presentation/distances`, a `single`, stateless): `observeHasDistances()` (menu item), `loadForSelection()` (the dialog's list, read once) and `findPath(id)` (null when the distance has no positions). It takes the four dependencies (`getDistancesUseCase`, `getStoredDistancesUseCase`, `getPositionListUseCase`, `loadDistancesMapper`), so `MainViewModel` goes from 13 to 10 constructor parameters (target: at most 12).
- Line target: it was an estimate made before reading the block, which is about 40 lines, so `MainViewModel` ends near 440 lines, not 300. What is left is mostly one-line delegations, the `Handled` flags and the permission handlers. Reducing it further would be a separate decision (for example a collaborator for the distance mode and the side rail), not part of this step.
- `StoredDistancesLoaderTest` covers the three functions; `MainViewModelTest` keeps its stored-distance tests as wiring, now with a real loader.
- Check on the emulator: the rail shows "Load distance", the dialog lists the saved distance, choosing it draws it on the map.

### 6. `MainScreenActions` and grouped state
- `MainScreenActions` (`@Immutable`, in `screen/`) holds five groups, so each part of the screen takes only its own: `MapActions` (click, long click, marker click, drag, drag end, camera and clear handled), `ButtonActions` (my location, undo, close shape, project, show chart), `TopActions` (search query, hint close, close chart, line of sight: the search bar, its hint and the chart under it), `RailActions` (item click) and `DialogActions` (distance selection, rate app, address suggestions, project point).
- State follows: `MainScreen` receives `mapState`, `sideNavigationState`, `snackbarHostState`, `isLoading`, `chart` (`MapChartUiState`: profile, visible, button), `buttons` (the existing `MapButtonsUiState`), `dialogs` (`MainDialogsUiState`: project point, distances to load, address suggestions), `isMyLocationEnabled`, `hint` and `actions`: 11 parameters with `modifier`, from 44.
- `MainActivity` builds the actions in `mainScreenActions(...)` inside `remember(mainViewModel, elevationViewModel, addressViewModel)`, so they stay stable across recompositions; the rail's `when` moves to `onNavigationItemClick`. The chart's show and hide are the only lambdas that reach the Activity's `showChart` state, so they come in as two arguments.
- `MapContent` keeps its own lambdas: its `MapActions` would live in `screen/`, which imports `components/`, not the other way round. It is a step 7 decision.
- `MainScreen` has no previews, so there are none to check. Check: Konsist (`ComposeStabilityKonsistTest` only constrains collections) and the unit tests; emulator: every button, the rail items, search with suggestions, load distance, marker drag and the info window still do what they did.

### 7. Buttons and dialogs out of `MainScreen`
- `components/MapFabColumn.kt`: the five buttons, `MapFab` and the low-window rule (the buttons shrink in a window that is not tall enough). The caller passes the alignment and the rail offset in `modifier`, since the offset follows the rail's transition. `components/MainDialogs.kt`: the three dialogs.
- The action groups that a component defines move to `components/`, next to it, so that `components/` never imports from `screen/`: `MapActions` (taken by `MapContent`, which now has 5 parameters instead of 11), `ButtonActions` (taken by `MapFabColumn`) and `DialogActions` (taken by `MainDialogs`). `MainScreenActions`, `TopActions` and `RailActions` stay in `screen/`: no component takes the last two yet, and `RailActions` moves with the rail in step 8.
- Check: tests, Konsist and lint; emulator on a phone portrait, landscape (small buttons, column in place) and a tablet-sized display (permanent rail, normal buttons), with the display settings put back afterwards.

### 8. The rail out of `MainScreen`
- `components/MainRailState.kt`: `MainRailState` (a `@Stable` holder: `isExpanded`, `hasPermanentRail`, `fabOffsetX`, `toggle()`, `collapse()`, the `transition` and a composable `besideRailModifier()`) and `rememberMainRailState()`, which also holds what keeps it alive: the saved flag, the seekable transition, the progress effect for the back gesture and the `NavigationBackHandler`, moved as they are. That differs from the first idea, where the host held them: they belong to the state, not to what it draws.
- `components/MainRailHost.kt`: `BoxScope.MainRailHost(state, sideNavigationState, actions)` draws the scrim and the permanent or sliding rail, with `MainNavigationRail`, moved as it is. It is an extension of `BoxScope` so the rail keeps its `align` and `zIndex` among the other children of the screen's box. `components/RailActions.kt`: `RailActions` moves here, as the other groups did in step 7.
- `MainScreen` is left with the `Scaffold`, the map, the top column and the calls to those pieces: 161 lines and 11 parameters.
- Check on the emulator, with the gesture navigation overlay (tips in `eighth-plan`): the rail opens and closes with the button, the scrim closes it, the back gesture drives it with progress and a gesture returned to the edge cancels it, the rail survives a rotation, and on a tablet-sized display the scrim and the back gesture close it. The navigation mode and the display settings are put back afterwards.

### 9. Guards, docs and memory
- Konsist guards so it doesn't grow back, with the sizes decided at the end of step 8: view models take at most 12 constructor parameters and composables at most 15 parameters, no exceptions listed unless something existing breaks it.
- `CLAUDE.md`: the new collaborators (`LocationTracker`, `PathEditor`, `MapLabelsMapper`), `MapButtonsUiState`, `MainScreenActions` and the rail holder. Update the Testing note if coverage changes.
- Memory: close the two items in `future-plan-ideas` (too many listeners, labels out of `MainViewModel`) and record this plan.
- Final full pass: `./gradlew testDebugUnitTest :tools:konsist:test lint`.

## Critical files

- `app/.../main/presentation/MainViewModel.kt`, `MainActivity.kt`, `screen/MainScreen.kt`, `components/AppNavigationRail.kt`
- `app/.../main/presentation/mapper/MapStateMapper.kt` (reused as is), new `mapper/MapLabelsMapper.kt`, new `location/LocationTracker.kt`, new `path/PathEditor.kt`
- `app/.../main/presentation/model/MainUiState.kt`, `MapUiState.kt`, `DrawDistanceUiModel.kt`, `ProjectPointDialogUiModel.kt`, new `MapButtonsUiState.kt`
- `app/src/main/java/gc/david/dfm/di/AppModule.kt` (line 66 and the new factories)
- `app/src/test/.../main/presentation/MainViewModelTest.kt` (shrinks) and the new test classes
- `tools/konsist/src/test/.../ViewModelKonsistTest.kt`, `ComposeStabilityKonsistTest.kt` (new guards)

Reused as they are: `MapHintProcessor` and its events, `CoordinatesRepository`, `MapStateMapper`, `MapContent`, `AppNavigationRail`.

## Verification

- After every step: `./gradlew :app:testDebugUnitTest :tools:konsist:test`; at the end `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug` with no new lint errors or `MissingTranslation` (no new strings are expected).
- Emulator (API 36, canned elevation if the quota is still out), the same walkthrough before and after each UI step, with screenshots that must look identical: location and zoom to the first fix, tap three points and long press, drag a middle point, close the shape (area and perimeter), project a point, undo (also on a closed shape), load a saved distance, switch distance mode, rail open, closed and back gesture, permission refused, rotation. Check logcat for `FATAL`.
- Sizes at the end: `MainViewModel` about 300 lines, at most 12 constructor parameters; `MainScreen` about 150 lines, at most 12 parameters; `MainViewModelTest` smaller, with no test lost (the total test count only grows).
