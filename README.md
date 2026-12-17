![Distance From Me](art/social-preview.png)

## What is it?
*Distance From Me* is an Android application whose objective is to calculate straight-line distances.
Code is organised by features in a multi-module Gradle project, following MVVM + Clean architecture.

## Features
* Searches places by name or address.
* Calculates multi-points distances.
* Calculates distances from current position or from any position.
* Allows to show elevation profile, and whether the terrain blocks the line of sight between two points (the terrain only, not buildings or trees).
* Moves the points of a distance by dragging them, and projects a point from a distance and a bearing.
* Closes a path into a shape and shows its area and perimeter.
* Loads and saves distances.
* Shares distances with friends.
* Rates the app without leaving it, with Google Play's in-app review.
* Some FAQ.
* Follows the phone's dark theme.
* Languages: English, Spanish, French, German, Italian, Portuguese, Catalan, Polish, Greek and Romanian, and on Android 13+ the app's language can be picked apart from the phone's.

## Modules
Modules are grouped by role, and each group only depends inwards: features on core and support, core on core and support, support on support. Features never depend on each other. Konsist guards enforce this.

| Module | Description |
|---|---|
| `:app` | Main application module: the map screen and its hints, the launcher and the navigator that opens every screen |
| **Features** | |
| `:features:about` | About screen and app information |
| `:features:address` | Address search ViewModel |
| `:features:app-update` | Offer of new versions from Google Play |
| `:features:elevation` | Elevation profile feature |
| `:features:faq` | FAQ / Help & Feedback feature |
| `:features:feedback` | In-app review dialog |
| `:features:opensource` | Open source licenses screen |
| `:features:settings` | Settings screen that edits the preferences |
| `:features:show-info` | Distance detail and sharing screen |
| **Core** | |
| `:core:address` | Geocoding and reverse geocoding, with their error messages |
| `:core:coordinates` | Coordinates, distance calculation and the points the map and Show info share (plain Kotlin) |
| `:core:design-system` | Compose theme, shared UI components and the launcher icon |
| `:core:distances` | Room database and distance domain |
| `:core:geocoding` | Google Maps web services client (Geocoding and Elevation APIs) and its API key |
| `:core:settings` | Settings repository (unit system, camera animation and elevation chart preferences) |
| `:core:units` | Unit systems, unit conversion and distance formatting (plain Kotlin) |
| **Support** | |
| `:support:android` | Thin wrappers over the Android framework (resources, connectivity, toasts) |
| `:support:coroutines` | Coroutine error handling and the IO dispatcher |
| `:support:navigation` | Routes and the navigator interface for opening screens in other modules |
| `:support:performance` | Firebase Performance Monitoring of network requests |
| `:support:remote-config` | Switches that turn features on or off remotely, with Firebase Remote Config |
| `:support:test` | Shared test utilities |
| **Tools** | |
| `:tools:konsist` | Konsist guards that enforce architecture and code conventions |

Shared Gradle setup lives in the `build-logic/` convention plugins.

## Main libraries used
* [Jetpack Compose](https://developer.android.com/jetpack/compose)
* [Kotlin Coroutines & Flow](https://github.com/Kotlin/kotlinx.coroutines)
* [Koin](https://github.com/InsertKoinIO/koin)
* [Room](https://developer.android.com/topic/libraries/architecture/room)
* [Maps Compose](https://github.com/googlemaps/android-maps-compose) (Google Maps)
* [OkHttp](https://square.github.io/okhttp/)
* [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)
* [kotlinx.collections.immutable](https://github.com/Kotlin/kotlinx.collections.immutable)
* [Material Components](https://github.com/material-components/material-components-android)
* [Lottie](https://github.com/airbnb/lottie-android)
* [Timber](https://github.com/JakeWharton/timber)
* [LeakCanary](https://github.com/square/leakcanary)
* [Firebase Crashlytics](https://firebase.google.com/docs/crashlytics)
* [Firebase Performance Monitoring](https://firebase.google.com/docs/perf-mon)
* [Firebase Remote Config](https://firebase.google.com/docs/remote-config)
* [Play In-App Updates](https://developer.android.com/guide/playcore/in-app-updates)
* [Play In-App Review](https://developer.android.com/guide/playcore/in-app-review)
* [Mockito](https://site.mockito.org/)
* [Konsist](https://docs.konsist.lemonappdev.com/)

## Testing

- **File coverage: 100%** - All ViewModels, Mappers, Repositories, Formatters, and UseCases have unit tests
- **Branch coverage: 95%** - Measured with JaCoCo over those classes and the other logic listed in the report, such as `PathEditor` and `MapHintProcessor`

For detailed branch coverage analysis, see [BRANCH_COVERAGE_REPORT.md](BRANCH_COVERAGE_REPORT.md).

### Run all unit tests

```bash
# Run all module tests with visual progress feedback, from the root of the repository
printf "=== RUNNING ALL UNIT TESTS ===\n\n" && for module in core:address core:coordinates core:distances core:geocoding core:settings core:units features:about features:address features:app-update features:elevation features:opensource features:settings features:show-info support:android support:coroutines support:performance support:remote-config app; do printf "📦 Testing: %s\n" "$module"; ./gradlew :"$module":testDebugUnitTest --quiet 2>&1 > /dev/null && printf "✅ PASSED\n\n" || printf "❌ FAILED\n\n"; done && printf "=== TESTS COMPLETED ===\n"

# Or run tests for all modules at once (debug variant; plain Kotlin modules run their `test` task)
./gradlew testDebugUnitTest

# Run tests for specific module
./gradlew :core:address:testDebugUnitTest
./gradlew :core:coordinates:test
./gradlew :core:distances:testDebugUnitTest
./gradlew :core:geocoding:testDebugUnitTest
./gradlew :core:settings:testDebugUnitTest
./gradlew :core:units:test
./gradlew :features:about:testDebugUnitTest
./gradlew :features:address:testDebugUnitTest
./gradlew :features:app-update:testDebugUnitTest
./gradlew :features:elevation:testDebugUnitTest
./gradlew :features:opensource:testDebugUnitTest
./gradlew :features:settings:testDebugUnitTest
./gradlew :features:show-info:testDebugUnitTest
./gradlew :support:android:testDebugUnitTest
./gradlew :support:coroutines:testDebugUnitTest
./gradlew :support:performance:testDebugUnitTest
./gradlew :support:remote-config:testDebugUnitTest
./gradlew :app:testDebugUnitTest

# Run the Konsist architecture and convention guards
./gradlew :tools:konsist:test
```

### Test Coverage Summary

| Component | Classes with tests | Branches covered |
|---|---|---|
| UseCases | 14/14 | 18/18 (100%) |
| Repositories | 11/11 | 21/28 (75%) |
| Mappers | 13/13 | 81/81 (100%) |
| Formatters | 3/3 | 6/6 (100%) |
| ViewModels | 9/9 | 133/136 (97%) |
| Other classes | 7/7 | 171/180 (95%) |
| **Total** | **57/57** | **430/449 (95%)** |

See the detailed analysis in [BRANCH_COVERAGE_REPORT.md](BRANCH_COVERAGE_REPORT.md).

## Contributions
Contributions are welcome. Please read the [contributions guide](CONTRIBUTING.md) for more information. 

## Download
[![Get it on Google Play](https://developer.android.com/images/brand/en_generic_rgb_wo_60.png)](https://play.google.com/store/apps/details?id=gc.david.dfm)

## Releases
Releases go to Google Play through fastlane: see [RELEASING.md](RELEASING.md), [fastlane/README.md](fastlane/README.md) for the listing and [art/README.md](art/README.md) for the screenshots.

## Privacy
See the [privacy policy](PRIVACY_POLICY.md).

## License
```
   Copyright (c) 2026 David Aguiar Gonzalez

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
```