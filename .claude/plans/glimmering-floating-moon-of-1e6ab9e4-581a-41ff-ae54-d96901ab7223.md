# Plan: five new features (adaptive layout and back, project a point, move a point, area and perimeter, line of sight)

## Context

This came out of a conversation about what to add so the app shines and reflects the author's work. Four features were picked, and a fifth (moving a point) was added while reviewing the plan. They were narrowed down with these decisions:

- **Area and perimeter:** a "Close shape" button with 3 or more points. A closed shape is not saved as closed: no Room migration, and a saved distance reopens as an open line.
- **Line of sight:** only for paths of exactly 2 points, fixed heights (observer 1.7 m, target 0 m), no new settings.
- **Project a point:** a button on the map, visible with at least one point. It opens a dialog with a distance and a bearing.
- **Move a point:** long press a marker and drag it. The path, distance, elevation and shape follow.
- **Adaptive layout and back gesture:**
  - Show info stays within 600 dp.
  - The map hint moves into the top bar, because it is already mutually exclusive with search (`MainScreen.kt:219` hides it while searching).
  - Folding or unfolding does not recreate `MainActivity`.
  - The back gesture shows progress.
  - **Out of scope:** a side panel for saved distances, and capping the width of the chart, the licence detail and Settings.

Each step is its own commit on `develop`. Each report comes with before and after reproduction steps, before and after screenshots, and the diff in the reply.

## How each step is run

- This plan file is committed alone, before step 1.
- Before the first edit of a step, say what it changes and how it is checked. Don't start the next step before committing the current one.
- Every step with new user-facing text ships translations for the 10 locales. Write English and Spanish first, for the author to approve. Then ca, fr, it, pt and ro come from the approved Spanish, and de, pl and el from the English.
- Every new file starts with the Apache 2.0 header. Every new UseCase, Repository, Mapper, Formatter or ViewModel gets a test.
- Build, stop the Gradle daemons, then start the emulator (API 36). Check swap first.
- After each step run the touched module's `testDebugUnitTest` and `./gradlew :tools:konsist:test`.

## Steps

### 0. Commit the plan
Only this file.

### 1. Show info within 600 dp
- `features/show-info/.../ShowInfoScreen.kt` (the column at lines ~173-181): centre it and cap it with `Modifier.widthIn(max = ContentMaxWidth)`, as `AboutScreen.kt:103` does. The top bar stays full width.
- Reuse `ContentMaxWidth` from `:core:design-system`.
- Check the light and dark previews, and a 1280×720 dp emulator.

### 2. Map hint in the top bar
- `app/.../components/TransparentSearchBar.kt`: the `title` slot is only used while searching, so when search is inactive it shows the hint (white text, at most 2 lines, with its close button). The bar takes the hint and `onHintClose`.
- `app/.../screen/MainScreen.kt`: remove `MapHint` from the top `Column` (lines ~218-225) and pass the hint to the bar.
- `onboarding/presentation/components/MapHintBanner.kt`: replace the card with a one- or two-line variant for the bar. Keep the close button's existing accessibility string.
- Risk: long texts in German and Greek. Check all 10 locales on phone portrait, phone landscape and tablet.

### 3. Fold without recreating the Activity
- `app/src/main/AndroidManifest.xml:63`: add `smallestScreenSize|screenLayout` to `MainActivity`'s `configChanges`. `ActivityKonsistTest` already exempts `MainActivity`.
- Check by changing `wm size` on the emulator: before, the Activity is recreated and the chart closes; after, it is not.

### 4. Back gesture with progress
- `MainScreen.kt:159`, the `BackHandler(enabled = isRailExpanded)`: a handler with progress that drives `railTransition` and the scrim.
- `TransparentSearchBar.kt:78`: the active search field fades and scales with the progress.
- **Before writing code**, confirm the API against the sources of `activity-compose` 1.12.4 and `navigationevent` 1.0.2 (`PredictiveBackHandler` or `NavigationBackHandler`).
- Check on the API 36 emulator: rail, search, licence detail (shared-element transition) and the Google map. How the map reacts is unknown.

### 5. Project a point: domain
- `core/coordinates/.../DistanceCalculator.kt`: `calculateDestination(start: Coordinates, distanceInMetres: Double, bearingInDegrees: Double): Coordinates`, the spherical destination formula with the same radius. The radius is private today (line 82), so make it public, to reuse it in step 13. Longitude normalised to [-180, 180).
- `core/units/.../UnitConverter.kt`: `toMetres(value, system)` in the system's large unit (km or mi).
- Tests in `DistanceCalculatorTest` (zero distance, 90° along the equator, due north, crossing the antimeridian, round trip with `calculateDistance`) and `UnitConverterTest`.

### 6. Project a point: screen
- `MainViewModel`: `onProjectPoint(distanceInMetres, bearing)`. It starts from the last point in `CoordinatesRepository`, or from the current location in "from my position" mode (same logic as `finishPath`, lines ~372-403). It appends the point and finishes the path, like a long press.
- The button's visibility is derived like `isUndoAvailable` (lines ~111-115). In "any point" mode with no points it is hidden.
- No new ViewModel dependency (`DistanceCalculator` is already injected), so `AppModule.kt:66` keeps its `get()` count.
- New `ProjectPointDialog.kt` in `app/.../components/`. `SaveDistanceDialog.kt` is internal to `:features:show-info`, so copy its pattern rather than reuse it.
- Fields: distance in km or mi by the unit setting (decimal comma or point by locale) and a bearing from 0 to 360, with inline errors.
- New button in the FAB column at `MainScreen.kt:301-345`, with a `stringResource` description. Smaller in low windows. The column then holds up to five buttons (chart, close shape, project, undo, my location), and each one only shows when it makes sense.
- Tests in `MainViewModelTest`: appends the point, no points, location mode without a location.

### 7. Move a point: repository and ViewModel
- `CoordinatesRepository`, `BaseCoordinatesRepository`, `CoordinatesMemoryDataSource`: `replaceAt(index, coordinates)`. Update the three test classes.
- `MainViewModel`:
  - `onMarkerDrag(index, position)`: rebuilds only the polylines (cheap, so the line follows the finger).
  - `onMarkerDragEnd(index, position)`: `replaceAt`, then if the path is finished, `plotDistances` with `CameraAnimation.None`. That recomputes the distance, marker info and the elevation trigger (`triggerElevationUpdate`), so the elevation chart and line of sight refresh. If the user is still selecting points, only the markers are redrawn.
  - A path loaded from the database becomes a manual, unnamed path once edited (green line), since it no longer matches what was saved.
  - In "from my position" mode the first point (the device location) is not movable.
- Moving a point doesn't change Undo: it still removes the last point, and moved points stay where they are.
- Tests in `MainViewModelTest`: move an intermediate point, move the last point, move while selecting, location start stays put, loaded path turns manual.

### 8. Move a point: markers on the map
- Today only the first (any-point or loaded) and last points have markers once a path is drawn (`MapStateMapper.createMarkers`, lines 55-78), so the middle points can't be grabbed. Show every point of a finished path: ends keep their pin, middle points get a small dot marker (a new small drawable as a `BitmapDescriptor`).
- `MarkerData` gains `index` and `isDraggable`. Markers are keyed by position today (`MapContent.kt:156`), which would recreate a marker as it moves, so key them by index.
- `MapContent.kt`: `Marker(draggable = ...)`. Observe the `MarkerState` (`position`, `isDragging`, both confirmed in maps-compose 9.0.1) to call `onMarkerDrag` while dragging and `onMarkerDragEnd` on release. Hide the info window while dragging, and show it again after the redraw (the existing effect at `MapContent.kt:172` needs a key that changes with the new distance).
- `MapStateMapperTest`: markers for middle points, draggable flags, no marker or drag for the location start.
- Check on the emulator: long press a middle point, drag, release. Distance, polylines and the elevation chart update. A plain tap on the info window still opens Show info.
- Known limit: dragging a marker isn't reachable with TalkBack. Undo and the long press on the map remain the accessible ways to edit.

### 9. Move a point: hint
- New `MapHint.ADJUST_POINTS` ("Long press a point and drag it to move it"), shown on a drawn distance after `OPEN_DETAILS`. `MapHintProcessor.toHint` returns the candidates in order and the first one not yet seen wins (`observeHint`, line ~25).
- New `MapHintEvent.PointMoved` retires it. Update `MapHintText.kt:24-31` and add the string.
- Tests in `MapHintProcessorTest`. Hints are stored by name, so adding one shows nothing old again.

### 10. Area and perimeter: domain
- `DistanceCalculator.calculatePerimeter(points)` (sum of legs plus the closing leg) and `calculateArea(points): Double` in m². It is a spherical polygon with the longitude difference normalised, valid for small and medium shapes. It doesn't cover a shape that contains a pole, and a self-crossing shape sums signed areas.
- `UnitConverter.convertArea(squareMetres, system): Pair<Double, String>`:
  - Metric: m² below 10,000 m², ha up to 1 km², km² above.
  - Imperial: ft² below 1 acre, ac up to 1 mi², mi² above.
- `UnitFormatter.formatArea`, the same pattern as `formatDistance`.
- Tests: a small rectangle against width times height, a known large shape, and two points or fewer return 0.

### 11. Area and perimeter: state, map and button
- `CoordinatesRepository` and its data source: `observeClosed(): StateFlow<Boolean>` and `setClosed(Boolean)`. Any change of points (`append`, `removeLast`, `replaceAll`, `replaceAt`, `clear`) reopens it.
- `MapUiState` and `MapStateMapper`: a new `PolygonData`, and the last marker's info window shows perimeter and area. `MapContent.kt` draws a `Polygon` (`Polygon.kt` exists in maps-compose 9.0.1). While a point is dragged, the polygon follows with the polylines.
- A "Close shape" button with 3 or more points. Undo on a closed shape reopens it without removing a point.
- Saving a closed shape saves the open path. A loaded distance reopens as open.
- Tests: `MainViewModelTest`, `MapStateMapperTest`, and the repository and data source tests.

### 12. Area and perimeter: Show info
- `ShowInfoViewModel.onStart` (lines ~75-98): when the shape is closed, compute and show area and perimeter. The share text doesn't change.
- New rows in `ShowInfoScreen.kt`, with strings in the module.

### 13. Line of sight: calculator
- `features/elevation/.../domain/LineOfSightCalculator.kt`, a pure class with no Android. It isn't a `UseCase`, because `UseCaseKonsistTest` requires `suspend` or `Flow`. Inputs: samples in metres, total distance, observer and target heights. Earth curvature with an effective radius for standard refraction (k = 0.13). Reuse the radius made public in step 5.
- Result: `sealed interface LineOfSight` in `domain/model` with `Clear(clearance)` and `Blocked(obstacleIndex, obstacleDistance)`. Both carry `sightLine`, the height of the line at each sample, curvature included.
- Tests: flat clear terrain, a hill that blocks, curvature over long distances, greater heights that clear, and fewer than 2 samples.

### 14. Line of sight: ViewModel and UI model
- `ElevationViewModel.onCoordinatesSelected`: on `Found` with exactly 2 coordinates, compute the line of sight with the samples in metres. Today the ViewModel converts them to display units first (`showChart`, lines ~72-83), so compute before converting.
- The total distance comes from `DistanceCalculator` (`:core:coordinates`, already a dependency of the module). The constructor gains two dependencies, so update the `get()` calls in `ElevationModule.kt:29-35` and `ElevationViewModelTest`.
- `ElevationUiModel` gains `lineOfSight: LineOfSightUiModel?` (`isClear`, formatted `obstacleDistance`, `obstacleIndex`, `sightLine` in display units). No domain models in the UI, and `ImmutableList`.
- With a path that isn't 2 points, or with no elevation data, nothing is shown. Elevation errors stay silent, as today.

### 15. Line of sight: chart
- `ElevationChart.kt`: draw a dashed sight line in `ProfileLine` (green if clear, red if blocked) with a dot at the obstacle, and a status line under the title: "Clear line of sight" or "Blocked after X km".
- `ElevationAxis` and `ElevationRange`: the range includes the line. Update the accessibility description with the result.
- Strings in `features/elevation/.../strings.xml` and the 9 translations.
- Light and dark previews. Chart visibility is the author's decision and doesn't change.
- Limit to document: with 100 samples, over long distances a narrow obstacle can be missed.

### 16. Documentation and final verification
- `CLAUDE.md`: `:core:coordinates` (destination, area, perimeter, closed shape, `replaceAt`), `:core:units` (areas), the hint in the top bar, draggable markers, and line of sight. Also `README.md`, and `BRANCH_COVERAGE_REPORT.md` if coverage changes noticeably.
- Note that the store screenshots must be retaken at the next release, because the top bar, the button column and the markers change. `scripts/store_screenshots.py` finds controls by text, so check that it still finds the hint and the buttons.
- Full pass: `./gradlew testDebugUnitTest`, `:tools:konsist:test`, `lint`, and a walk through all five features on the emulator.

## Critical files

- `core/coordinates/.../domain/DistanceCalculator.kt`, `CoordinatesRepository.kt`, `CoordinatesMemoryDataSource.kt`
- `core/units/.../UnitConverter.kt`, `presentation/UnitFormatter.kt`
- `app/.../main/presentation/MainViewModel.kt`, `screen/MainScreen.kt`, `components/MapContent.kt`, `components/TransparentSearchBar.kt`, `mapper/MapStateMapper.kt`, `model/MapUiState.kt`
- `app/.../onboarding/domain/MapHintProcessor.kt`, `domain/model/MapHint.kt`, `presentation/MapHintText.kt`, `presentation/components/MapHintBanner.kt`
- `app/src/main/AndroidManifest.xml`
- `features/show-info/.../ShowInfoScreen.kt`, `ShowInfoViewModel.kt`
- `features/elevation/.../ElevationViewModel.kt`, `components/ElevationChart.kt`, `domain/LineOfSightCalculator.kt` (new)

## End-to-end verification

- Unit tests per module and Konsist after each step (commands in `CLAUDE.md`).
- API 36 emulator, with before and after screenshots of each visible change, sent to the author:
  - Tablet at 1280×720 dp: Show info centred.
  - Phone portrait and landscape: the hint in the bar, in all 10 locales.
  - Changing `wm size`: `MainActivity` is not recreated.
  - Back gesture over the rail, search, licences and the map.
  - Project: 3 km at 45° from a point. The distance measured to the new point is 3 km.
  - Move a point: drag a middle point. The line, distance, elevation and shape update, and a tap on the info window still opens Show info.
  - Close shape: a known square gives the expected area and perimeter, in metric and imperial.
  - Line of sight: two points with a hill between them show "Blocked", and two points on flat ground show "Clear".
