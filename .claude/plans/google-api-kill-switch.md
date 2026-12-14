# Twelfth plan: a remote kill switch for the Geocoding and Elevation calls

## Context
- Geocoding and Elevation requests can cost money. The user wants to stop them at will, without publishing a new version, and have the app answer with a default value, `KILL_SWITCHED`.
- The pieces exist: `:support:remote-config` (`RemoteFlags`), and both APIs already answer with a `Rejected(error)` value that every caller handles.
- Limits of a switch inside the app:
  - Only versions that include it obey. 4.3.0 and older keep calling.
  - It doesn't protect the API key if someone extracts it from the APK.
  - A change arrives at the next app start that fetches (at most once an hour), so a running app keeps calling until then.
  - What stops every caller at once is in Google Cloud: the daily quotas (Elevation 150, Geocoding 250, both inside the free tier when last checked) or disabling the APIs.

## Design
- One boolean parameter, `google_api_kill_switch`. `true` stops both APIs.
  - The default is `false`, so a first start, or Firebase being unreachable, leaves the app working.
- `GoogleApiKillSwitch` in `:core:geocoding` (`domain/`): owns the key, `fun isOn(): Boolean`, reads `RemoteFlags`. `:core:geocoding` gains a dependency on `:support:remote-config`.
- `BaseAddressRepository` and `BaseElevationRepository` ask it before each call. When on, they return `Rejected(KILL_SWITCHED)` without calling the data source.
  - In the repository: one place per API, next to the call. The screenshot build replaces the repositories, so it isn't affected.
  - Not reported to Crashlytics, unlike a real rejection: it is intended.
- `GeocodingError.KILL_SWITCHED` and `ElevationError.KILL_SWITCHED`; update their KDoc, which says the values are API statuses.
- What the user sees:
  - Search: a toast, "Addresses are temporarily unavailable." (`geocoding_error_kill_switched`, 10 locales).
  - Show info: the same text in place of each address, with the coordinates. Sharing leaves the address out, as for any failed lookup.
  - Elevation: no chart and no message, as `ElevationViewModel` already does with a rejection.

## Steps
One step at a time, each explained before its first edit, shown with its diff and committed only after the user's approval.

### 0. Commit this plan
- This file alone.

### 1. The switch and Geocoding
- `GoogleApiKillSwitch`, its Koin definition and test.
- `GeocodingError.KILL_SWITCHED`, the check in `BaseAddressRepository` (and its `get()` count in `coreAddressModule`), the branch in `GeocodingErrorMessageMapper`, the strings (ca, fr, it, pt, ro from the Spanish; de, pl, el from the English).
- Tests: switched on, the data source is never called and the result is `Rejected(KILL_SWITCHED)`; switched off, as before; the mapper's new branch.
- Check: `:core:geocoding` and `:core:address` tests and lint, `:tools:konsist:test`, `assembleDebug`.

### 2. Elevation
- `ElevationError.KILL_SWITCHED` and the check in `BaseElevationRepository` (and `elevationModule`), with the same tests.
- Check: `:features:elevation` tests and lint, `:tools:konsist:test`, `assembleDebug`.

### 3. Firebase parameter and emulator check
- The user creates `google_api_kill_switch` in the Firebase console, default `false`, and publishes it.
- Debug and release are the same Firebase app, so a plain `true` would reach users of a released version with the switch. To test, add a condition "app version contains `-dev`" with value `true`, and remove it afterwards.
- Emulator, debug build (build, stop the daemons, then the emulator), before/after screenshots of search, Show info and the elevation chart, in English and Spanish. Logcat shows no request to `maps.googleapis.com/maps/api` while on.

### 4. Docs, memory, final check
- `CLAUDE.md`: the switch in `:core:geocoding`, and that a flag is off until downloaded, so a kill switch is named for what `true` turns off.
- Memory: this plan's progress; in `next-release-notes`, create the parameter before promoting.
- Final check: `./gradlew testDebugUnitTest :tools:konsist:test lint assembleDebug`.
- No new library, and the privacy policy's Remote Config paragraph already covers it.

## Out of scope
- Real-time updates (`addOnConfigUpdateListener`), which would reach running apps within seconds, at the price of a connection while the app is open and a change to the privacy policy.
- Separate switches per API.
- The map itself (Maps SDK), Google Cloud settings, and the release.
