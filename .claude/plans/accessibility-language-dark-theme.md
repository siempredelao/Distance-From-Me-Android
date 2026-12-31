# Seventh plan: accessibility, per-app language, dark theme

## Context

You asked me to run the Android and Compose skills again and plan improvements. Plans one to six have already fixed most of what earlier audits found, so this time I read the code (develop at e9fc4788) for what is still open, against:
- **Compose:** jetpack-compose-audit, compose-agent, material-3 (theming, accessibility), chrisbanes compose-state-and-effects.
- **Android:** adaptive (state, desktop tooltips), testing-setup, jetpack-compose-performance (baseline profiles), migrate-xml-views-to-jetpack-compose, edge-to-edge.

I did not repeat the security, permissions, intent, ANR, R8 and Play-policy audits. Plans 1 to 4 covered them with no open finding, and that code hasn't changed since. No Gradle run yet: plan mode allows no build, so step 0 runs it.

You chose four groups: **1 accessibility**, **2 per-app language**, **3 dark theme** and **4 Compose hygiene** (added after the first draft). For the dark theme you chose to keep the brand green, with no dynamic colour. The other findings are listed at the end.

## How each step is worked

- One step at a time. Before the first edit I explain what changes and how it is checked. Commits happen only when you ask.
- Each step ends with before/after steps to reproduce, screenshots (or a recording when it moves), and the diff.
- Build first, stop the Gradle daemons, then start the emulator. Never both at once. Check swap first.
- New strings go into all 10 locales: ca/fr/it/pt/ro from the Spanish once you approve it, de/pl/el from English. You review en and es.
- **[long-press]** marks step 12, the only one that changes how the map is drawn (`MainScreen`/`MapContent`). It needs your manual long-press check with logcat on `MainViewModel` `onMapClick`/`onMapLongClick`; scripted presses prove nothing there. The other steps don't touch the map.

## Step 0: baseline (no commit)

- `testDebugUnitTest`, `:tools:konsist:test` and `lint`. Save the counts in the scratchpad for the final comparison. Expected: 453 unit tests + 51 Konsist; lint at the sixth plan's baseline.
- Before screenshots of every screen on the API 37 emulator, in light and dark mode (`cmd uimode night yes`): map with rail, search, a distance and its chart, hint, load dialog, address suggestions, Show info + save dialog, Settings + unit dialog, About, FAQ, licences list and detail, rate fallback dialog. Today dark mode should look the same as light.
- A TalkBack pass over the items in group 1, recorded (setup from the emulator notes: `adb root`, TalkBack preferences).

## Group 1: accessibility

### 1. Rail labels read twice (dropped 2026-12-01: false finding)
- **Result of checking before coding:** `NavigationRailItem` (material3 1.4.0, `NavigationRail.kt:223`) already clears the icon's semantics when a label is shown, and a `uiautomator dump` of the expanded rail shows the icon without a description and the label as text. Nothing is read twice, so no change was made. The text below is the original, wrong finding.
- **Finding:** `AppNavigationRail.kt` gives every `NavigationRailItem` icon `contentDescription = label`, and while the rail is expanded it also shows that label as text, so TalkBack reads "Settings, Settings". The header toggle is fine.
- **Change:** pass the label as `contentDescription` only when `isExpanded` is false. When expanded, the icon gets `null` and the visible label names the item. The debug "Crash" item gets the same change.
- **Check:** TalkBack on the expanded and the collapsed rail (phone and 1600x2560), plus `uiautomator dump` before/after.

### 2. Elevation chart: close button size and a description
- **Finding:** in `ElevationChart.kt` the close button is a 25dp `Image` with `clickable`, below material-3's 48dp minimum touch target. The `Canvas` profile is invisible to TalkBack.
- **Change:**
  - Wrap the button in `minimumInteractiveComponentSize()` so the touch target is 48dp and the icon stays 25dp.
  - Give the profile `semantics { contentDescription = … }` with the lowest and highest elevation, formatted like the axis labels (`ElevationAxis`). One new string, for example "Elevation from %1$s to %2$s %3$s".
  - Add a JVM test for the text, if it goes through a formatter function.
- **Check:** before/after screenshots look identical; the bounds in `uiautomator dump` grow to 48dp; TalkBack reads the range. The emulator chart needs the Elevation API, which has a quota of 150 a day, so keep runs few.

### 3. FAQ cards don't say whether they are open
- **Finding:** in `FaqScreen.kt`, `FaqCard` toggles its answer on click, but nothing tells TalkBack (or a sighted user) that it expands.
- **Change:** an expand/collapse chevron (`Icons.Default.ExpandMore`, rotated while open, `contentDescription = null`), plus `semantics { stateDescription = expanded/collapsed }`. Two new strings.
- **Check:** before/after screenshots, closed and open; TalkBack reads "collapsed"/"expanded".

### 4. The search's loading animation is silent
- **Finding:** `LottieProgress.kt` shows the hand animation while an address search runs, but TalkBack users get nothing.
- **Change:** give the overlay a `contentDescription` ("Searching…") and `liveRegion = Polite`, so it is announced when it appears. One new string.
- **Check:** TalkBack with netem 3000 ms on the emulator, so the overlay stays long enough to hear. Remove the netem rule afterwards.

### 5. Save dialog: field without a label, no Cancel
- **Finding:** in `SaveDistanceDialog.kt` the `OutlinedTextField` has no `label`, so TalkBack only says "edit box". The dialog has no dismiss button (only tapping outside or Back closes it), and the keyboard's action key does nothing.
- **Change:**
  - A `label` on the field (new string "Name").
  - A `dismissButton` that calls `onDismiss` (new string "Cancel" in show-info).
  - `ImeAction.Done` that confirms, like the Save button.
  - The field takes focus when the dialog opens.
- **Check:** screenshots before/after; save with the keyboard key, cancel with the button; the saved distance appears in Load.

### 6. Section titles aren't headings
- **Finding:** no composable uses `semantics { heading() }`, so TalkBack's heading navigation skips the About card titles and Show info's "Origin"/"Destination" titles.
- **Change:** add `Modifier.semantics { heading() }` to those titles. No visual change.
- **Check:** TalkBack's heading navigation on About and Show info.

## Group 2: per-app language

### 7. Language choice in Android's settings
- **Finding:** the app has 10 languages, but without a locale config Android 13+ doesn't list it under Settings › Apps › Language. Your users in Poland, Greece and Romania often have their phones in another language.
- **Change:**
  - `androidResources.generateLocaleConfig = true` in `app/build.gradle.kts`, plus `app/src/main/res/resources.properties` with `unqualifiedResLocale=en-US`.
  - If AGP also takes locales from libraries (Play Services, Firebase), I'll write `res/xml/locales_config.xml` by hand instead, and extend `StoreListingKonsistTest` so the file has to match `localeFilters`.
  - No in-app picker. Android 12 and older keep following the system language.
- **Check:**
  - The generated `locale_config` in the merged manifest/resources lists exactly the 10 locales.
  - On API 37: Settings › Apps › Distance From Me › Language shows them; pick Polski and the map, Settings and About appear in Polish; `cmd locale get-app-locales gc.david.dfm`.
  - Reset afterwards; lint is the same as before.

## Group 3: dark theme (brand green, no dynamic colour)

### 8. A dark colour scheme
- **Finding:** `DfmTheme.kt` only has `lightColorScheme`, with a "migrate to Material 3" TODO. The app stays light when the system is dark. Material-3 theming says to provide `lightColorScheme`/`darkColorScheme`.
- **Change:**
  - `DfmTheme(darkTheme: Boolean = isSystemInDarkTheme(), …)` with a `darkColorScheme` built from the green.
  - `primary` stays `DfmGreen` and `onPrimary` white, so the green top bars (and their white status bar icons) look the same in both modes.
  - Dark `background`/`surface`; `primaryContainer = DfmGreenDark` with a light `onPrimaryContainer`. New colours go in `Color.kt`.
  - The TODO goes.
- **Check:** screenshots of the Compose screens in dark mode (About, FAQ, licences, Show info, dialogs, rail); light mode identical to step 0's screenshots.

### 9. XML theme and system bars follow the mode
- **Finding:**
  - `CustomActionBarTheme` has `Theme.AppCompat.Light.NoActionBar` as parent, so Settings' preference list and the window background stay white in dark mode.
  - About, FAQ, licences, Show info and Settings fix the navigation bar to `SystemBarStyle.light`, which would give dark icons on a dark screen.
- **Change:**
  - Parent → `Theme.AppCompat.DayNight.NoActionBar`. The colours are kept, so the Settings toolbar stays green.
  - The navigation bar becomes `SystemBarStyle.auto(TRANSPARENT, TRANSPARENT)` on those five screens. The status bar stays `dark`, over the green bar, and the "always light" comments are updated.
  - The map screen stays as it is: it is drawn over a satellite map.
- **Check:** Settings (list and unit dialog), every screen's bars in both modes, three-button navigation in landscape (the step 9 setup from the sixth plan), and no white flash when opening Settings in dark mode.

### 10. Content that hard-codes light colours
- **Finding:** some colours assume a light background:
  - Show info's green `BackgroundGradient`.
  - The rate row in the load dialog (white button on green, which works in both modes).
  - The hint banner's `Surface`, which turns dark over the map.
  - Anything else the step 8–9 screenshots show.
- **Change:** fix only what the screenshots show is unreadable or off-brand, each one shown to you first. The search bar and the chart over the map stay as they are.
- **Check:** before/after screenshots of each changed spot in both modes.

### 11. Previews and a guard
- `@PreviewLightDark` on the screen previews that have a theme: About, FAQ, Show info, the hint banner and the rate dialog.
- A Konsist rule, if you want one: activities other than `MainActivity` don't hard-code `SystemBarStyle.light`. CLAUDE.md says every new convention gets a guard.

## Group 4: Compose hygiene (minor)

These come from the jetpack-compose-audit and compose-agent passes. Users won't notice any of them; each step needs measured or visual evidence before it is kept.

### 12. Map settings and polyline points rebuilt on every recomposition [long-press]
- **Finding:**
  - `MainScreen.kt` builds a new `MapProperties` and `MapUiSettings` for `MapContent` on every recomposition.
  - In `MapContent.kt`, `Polylines` builds a new `listOf(start, end)` for every `Polyline` each time.
  - Under strong skipping an unstable `List` parameter is compared by instance, so a fresh list always makes that `Polyline` recompose. `MapProperties`/`MapUiSettings` were not listed as unstable in the fourth plan's report, so for them this is probably only allocation.
- **Change:**
  - `remember(isMyLocationEnabled) { MapProperties(…) }`.
  - `MapUiSettings` as a private top-level `val`, since it never changes.
  - `remember(polylineData) { listOf(…) }` inside `Polylines`.
- **Check:**
  - The Compose compiler reports (jetpack-compose-audit's init script, release build) show whether these parameters are stable.
  - Temporary recomposition counters (as in the fourth plan's step 18; removed before the commit) on `Polyline`/`MapContent` while drawing a distance and opening the rail, before and after.
  - If nothing changes, the step becomes an allocation clean-up or is dropped, whichever you prefer.
  - The map looks identical in screenshots.

### 13. Address suggestions without list keys
- **Finding:** `AddressSuggestionsDialog.kt` calls `items(addresses)` with no `key`. The audit asks for keys. A key also has to be unique, or `LazyColumn` crashes, and Google can return two equal results: the entity has only the formatted address and the location, no `place_id`.
- **Change:**
  - Make the suggestions distinct where `AddressViewModel` maps them, since two identical choices are useless. The test for this comes first.
  - Key by the `AddressUiModel` itself (a data class), with `contentType` left out because there is only one row type.
- **Check:** the new `AddressViewModelTest` case (red, then green). The "Springfield" search still shows its list, and picking a row draws it. Keep runs few: Geocoding has a quota of 250 a day.

### 14. `lastHint` and `lastElevationData` written during composition
- **Finding:** `MapHint` (`MainScreen.kt`) and `ElevationChart` (`ElevationChart.kt`) keep the last non-null value so their exit animation still has something to show. They do it by writing a `mutableStateOf` in the composable body, which the audit counts as a backwards write: state that the same composition reads is changed while it composes.
- **Change:** use `AnimatedContent` keyed on the value (`hint`, and `elevationData.takeIf { isVisible }`). Its exit animation keeps the old content by itself. The enter and exit transitions stay as today's (fade + expand from top, fade + shrink to top).
  - One visible difference: a hint that turns into another hint would cross-fade instead of swapping at once. I'll show it, and you decide.
  - If you'd rather keep today's look exactly, the fallback holds the last value in a plain remembered holder, which isn't observable, so the write invalidates nothing.
- **Check:** screenshots with `animator_duration_scale 10`, before/after: a hint appears, changes and is closed; the chart opens and closes, and a new profile arrives while it's open.

### 15. OpenSource's string routes
- **Finding:** `OpenSourceLicensesActivity.kt` navigates with `"list"` and `"detail/{index}"` strings and parses the index by hand (`?.toIntOrNull() ?: return@composable`). Since 2.8, navigation-compose (2.9.7 here) offers type-safe routes.
- **Change:**
  - `@Serializable data object LicenseList` and `@Serializable data class LicenseDetail(val index: Int)`, private to the feature; `composable<LicenseDetail>` with `toRoute()`.
  - The kotlin-serialization plugin (already in the catalog) goes in `:features:opensource`'s build file.
  - The shared-element transition is kept.
- **Check:** licences list → detail → back, with the shared-element animation (screenshots with slowed animations); detail survives rotation and "Don't keep activities". Release smoke run, so R8 keeps the route classes.

## Step 16: docs

- CLAUDE.md: `:core:design-system` holds "the Compose theme (light and dark)", and the per-app language setup goes in the locales line.
- README if it lists features. The coverage report only changes if step 2 adds a tested formatter or step 13 changes `AddressViewModel`'s branches.

## Verification

- Same commands as step 0. Tests rise only by the new formatter test(s); Konsist rises by the new rule; lint has no new warnings.
- `assembleDebug`, `assembleRelease -x uploadCrashlyticsMappingFileRelease` and `assembleScreenshots`.
- Smoke run in light and dark, in en and pl (the latter picked through Android's language setting): search, distance, chart, Show info + save + load, Settings + unit dialog, About, licences, FAQ, rate dialog. No FATAL in logcat.
- A TalkBack pass over steps 1 to 6.
- Your long-press pass for step 12, and the licences detail on the release build for step 15.

## Left out (found, not chosen)

- **Settings screen:**
  - the unit and centre options don't show the current choice (`useSimpleSummaryProvider`)
  - moving Settings, the last XML/Fragment screen, to Compose (migrate-xml-views skill), which would remove preference, material-components and viewBinding
- **Tests:**
  - Compose Preview Screenshot Testing over the existing previews, with dark and 1.5 font-scale variants (testing-setup step 8)
  - Compose UI behaviour tests (none exist)
- **Performance:** a baseline profile for cold start and the map, with Macrobenchmark (jetpack-compose-performance).
- **Large screens:** tooltips on icon-only buttons (adaptive step 7); the 600dp content width for Show info, whose `Arrangement.Center` also does nothing inside `verticalScroll`.
- **Kept as decided before:** chart visibility and the MainActivity relays (yours), the stashed `configChanges`, the bitmap splash icon, no backup rules, one-tap delete, the FAB offset read in composition, the geocoding provider choice.
