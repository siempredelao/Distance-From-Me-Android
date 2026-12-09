# Map recomposition investigation

**Measured on 2026-12-08** with Kotlin 2.4.21 and the Compose compiler that ships with it, on the API 37 emulator. **Outcome:** no code change. The map doesn't recompose more than it needs to.

## The suspicion

The jetpack-compose-audit and compose-agent passes flagged two places that build new objects on every recomposition:

- `MainScreen.kt` passes `MapContent` a new `MapProperties(isMyLocationEnabled = …, mapType = MapType.HYBRID)` and a new `MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false, mapToolbarEnabled = false)`.
- `MapContent.kt`'s `Polylines` passes each `Polyline` a new `listOf(start.toLatLng(), end.toLatLng())`.

Under strong skipping, an unstable parameter is compared by instance. The concern was that a fresh list would make every existing segment redraw, and fresh settings would make the whole map redraw.

The proposed fix:

- `remember(isMyLocationEnabled) { MapProperties(…) }`
- `MapUiSettings` as a private top-level `val`
- `remember(polylineData) { listOf(…) }` inside `Polylines`

## How it was measured

1. **Compiler reports.** Run the jetpack-compose-audit init script with `--rerun -Pkotlin.incremental=false`. An incremental compile only reports the files it recompiled. The report is `app/build/compose_audit/app-composables.txt`.
2. **Bytecode.** Run `javap -c` on `MapContentKt` from `app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes/`. The classes under `build/tmp` can be stale.
3. **Temporary recomposition counters.** Each counter is a `SideEffect` that logs under the tag `RECOMP`. There is one in `MapContent`, one in `Polylines`, and one in a wrapper around each `Polyline` that logs the segment's start latitude. Marker lines in logcat separate the phases. The counters were removed afterwards.

The scenario:

1. Start the app.
2. Search for Las Palmas, which draws a distance from the current location (one segment).
3. Search for Telde, which extends the distance (a second segment).
4. Open the navigation rail.
5. Close the navigation rail.

## Results

| Phase | `MapContent` | `Polylines` | `Polyline` |
|---|---|---|---|
| App start | 2 | 1 (empty) | – |
| First search (1 segment) | 5 | 1 | 1, the new segment |
| Second search (2 segments) | 3 | 1 | **1, only the new segment** |
| Open rail | **0** | 0 | 0 |
| Close rail | **0** | 0 | 0 |

When the second segment was added, the first segment didn't recompose, although it got a new list. Opening and closing the rail didn't recompose the map at all.

## Why

- The compiler report puts `List<LatLng>`, `MapProperties` and `MapUiSettings` in the runtime-stability group. Their stability isn't known at compile time.
- For a runtime-stable parameter, the generated code calls `Composer.changed(Object)`, which compares with `equals`. It calls `changedInstance` only when the caller sets the unstable bit. The `javap` output shows `changed` for the points list.
- `listOf(a, b)` equals another `listOf(a, b)` with the same points, so an unchanged segment skips.
- `MapProperties` and `MapUiSettings` compare by value too, so a new instance with the same values doesn't count as a change.

## What the fix would still save

- Two small objects, `MapProperties` and `MapUiSettings`, each time `MainScreen` recomposes.
- One two-point list per segment each time the lines change.

Neither is measurable. The fix would also touch how the map is drawn, so it would need the manual long-press check, which gestures sent by a script can't replace. The step was dropped.

## Look again if

- A Kotlin or Compose compiler upgrade changes how runtime-stable parameters are compared. Rerun the counters if the generated code switches to `changedInstance`.
- A segment gains a field that isn't compared by value, or `MapContent` starts taking a parameter that recomposes on every frame.
