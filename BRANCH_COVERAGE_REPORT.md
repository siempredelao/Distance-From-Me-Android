# Branch Coverage Report
**Project**: Distance From Me Android

**Method**: JaCoCo 0.8.14 over `./gradlew testDebugUnitTest`, measured on 2026-12-17. The build doesn't run JaCoCo, so these numbers only change when someone measures again. "Tests" counts each case of a parameterized test.

JaCoCo counts branches in the bytecode, so some belong to code the compiler adds, for example for coroutines, and a test may not be able to reach them. "none" means a class has no branches.

"Other classes" holds the logic outside the five kinds above it: `DistanceCalculator`, `LineOfSightCalculator`, `LocationTracker`, `MapHintProcessor`, `PathEditor`, `StoredDistancesLoader` and `UnitConverter`.

## Summary
| Component | Classes | With tests | Tests | Branches | Lines |
|---|---|---|---|---|---|
| UseCases | 14 | 14 | 42 | 18/18 (100%) | 61/62 (98%) |
| Repositories | 11 | 11 | 53 | 21/28 (75%) | 112/119 (94%) |
| Mappers | 13 | 13 | 78 | 81/81 (100%) | 202/203 (99%) |
| Formatters | 3 | 3 | 23 | 6/6 (100%) | 21/21 (100%) |
| ViewModels | 9 | 9 | 169 | 133/136 (97%) | 524/540 (97%) |
| Other classes | 7 | 7 | 261 | 171/180 (95%) | 372/374 (99%) |
| **Total** | **57** | **57** | **626** | **430/449 (95%)** | **1292/1319 (97%)** |

## UseCases
| Class | Tests | Branches | Lines |
|---|---|---|---|
| ClearDistancesUseCase | 2 | none | 2/2 (100%) |
| CompleteAppUpdateUseCase | 1 | none | 2/2 (100%) |
| GetAddressCoordinatesByNameUseCase | 6 | 2/2 (100%) | 10/10 (100%) |
| GetAddressNameByCoordinatesUseCase | 4 | 2/2 (100%) | 7/7 (100%) |
| GetDistancesUseCase | 2 | none | 2/2 (100%) |
| GetElevationByCoordinatesUseCase | 7 | 6/6 (100%) | 9/9 (100%) |
| GetOpenSourceLibrariesUseCase | 2 | none | 2/2 (100%) |
| GetPositionListUseCase | 3 | none | 2/2 (100%) |
| GetStoredDistancesUseCase | 2 | none | 3/3 (100%) |
| IsGoogleApiEnabledUseCase | 2 | none | 2/2 (100%) |
| IsVideoTutorialEnabledUseCase | 2 | none | 2/2 (100%) |
| ObserveAppUpdateUseCase | 6 | 8/8 (100%) | 12/13 (92%) |
| RefuseAppUpdateUseCase | 1 | none | 4/4 (100%) |
| SaveDistanceUseCase | 2 | none | 2/2 (100%) |

## Repositories
| Class | Tests | Branches | Lines |
|---|---|---|---|
| BaseAddressRepository | 3 | 2/2 (100%) | 9/9 (100%) |
| BaseAppUpdateRepository | 2 | none | 5/5 (100%) |
| BaseCoordinatesRepository | 10 | none | 10/10 (100%) |
| BaseDistanceModeRepository | 2 | none | 5/5 (100%) |
| BaseDistanceRepository | 5 | 2/2 (100%) | 10/10 (100%) |
| BaseElevationRepository | 2 | 1/2 (50%) | 6/7 (85%) |
| BaseHintRepository | 5 | 2/2 (100%) | 9/9 (100%) |
| BaseLocationRepository | 7 | 4/10 (40%) | 33/39 (84%) |
| BaseOpenSourceRepository | 1 | none | 5/5 (100%) |
| BaseSettingsRepository | 13 | 8/8 (100%) | 17/17 (100%) |
| BaseUpdateRefusalRepository | 3 | 2/2 (100%) | 3/3 (100%) |

## Mappers
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AddressCollectionEntityDataMapper | 8 | 8/8 (100%) | 12/12 (100%) |
| AppUpdateStatusMapper | 7 | 18/18 (100%) | 19/19 (100%) |
| DistanceEntityMapper | 4 | 2/2 (100%) | 7/7 (100%) |
| ElevationEntityDataMapper | 8 | 9/9 (100%) | 11/11 (100%) |
| GeocodingErrorMessageMapper | 7 | 6/6 (100%) | 10/10 (100%) |
| LicenseMapper | 5 | 4/4 (100%) | 7/7 (100%) |
| LoadDistancesMapper | 2 | 2/2 (100%) | 18/18 (100%) |
| MapLabelsMapper | 5 | none | 13/13 (100%) |
| MapStateMapper | 17 | 32/32 (100%) | 63/63 (100%) |
| OpenSourceLibraryMapper | 7 | none | 11/11 (100%) |
| OpenSourceLibraryUiMapper | 1 | none | 13/14 (92%) |
| PositionEntityMapper | 3 | none | 5/5 (100%) |
| ShareInfoMessageMapper | 4 | none | 13/13 (100%) |

## Formatters
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AddressFormatter | 4 | 2/2 (100%) | 3/3 (100%) |
| ElevationRange | 5 | 4/4 (100%) | 7/7 (100%) |
| UnitFormatter | 14 | none | 11/11 (100%) |

## ViewModels
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AboutViewModel | 4 | 2/2 (100%) | 9/9 (100%) |
| AddressViewModel | 9 | 10/10 (100%) | 43/51 (84%) |
| AppUpdateViewModel | 7 | 4/4 (100%) | 26/26 (100%) |
| ElevationViewModel | 24 | 22/22 (100%) | 52/52 (100%) |
| MainViewModel | 88 | 50/52 (96%) | 200/206 (97%) |
| OpenSourceViewModel | 5 | 8/8 (100%) | 18/18 (100%) |
| SaveDistanceViewModel | 5 | 4/4 (100%) | 33/33 (100%) |
| SettingsViewModel | 2 | none | 12/14 (85%) |
| ShowInfoViewModel | 25 | 33/34 (97%) | 131/131 (100%) |

## Other classes
| Class | Tests | Branches | Lines |
|---|---|---|---|
| DistanceCalculator | 58 | 12/12 (100%) | 49/49 (100%) |
| LineOfSightCalculator | 12 | 20/22 (90%) | 41/41 (100%) |
| LocationTracker | 9 | 4/4 (100%) | 20/20 (100%) |
| MapHintProcessor | 38 | 29/32 (90%) | 31/33 (93%) |
| PathEditor | 76 | 76/78 (97%) | 180/180 (100%) |
| StoredDistancesLoader | 8 | 2/2 (100%) | 21/21 (100%) |
| UnitConverter | 60 | 28/30 (93%) | 30/30 (100%) |

## Missed branches
- `BaseLocationRepository` (6): choosing how to log a failure to read the last location; logging has no tests.
- `MapHintProcessor` (3), `LineOfSightCalculator` (2), `MainViewModel` (2), `PathEditor` (2), `UnitConverter` (2) and `ShowInfoViewModel` (1): each is one branch of a line whose others are covered.
- `BaseElevationRepository` (1): a rejected answer, which is only logged; logging has no tests.
