# Branch Coverage Report
**Project**: Distance From Me Android

**Method**: JaCoCo 0.8.14 over `./gradlew testDebugUnitTest`, measured on 2026-12-08. The build doesn't run JaCoCo, so these numbers only change when someone measures again. "Tests" counts each case of a parameterized test.

JaCoCo counts branches in the bytecode, so some belong to code the compiler adds, for example for coroutines, and a test may not be able to reach them. "none" means a class has no branches.

## Summary
| Component | Classes | With tests | Tests | Branches | Lines |
|---|---|---|---|---|---|
| UseCases | 9 | 9 | 25 | 4/4 (100%) | 21/21 (100%) |
| Repositories | 9 | 9 | 50 | 19/20 (95%) | 95/98 (96%) |
| Mappers | 11 | 11 | 56 | 60/60 (100%) | 161/162 (99%) |
| Formatters | 3 | 3 | 19 | 6/6 (100%) | 17/17 (100%) |
| ViewModels | 7 | 7 | 144 | 126/136 (92%) | 528/543 (97%) |
| Other domain classes | 3 | 3 | 75 | 49/54 (90%) | 60/62 (96%) |
| **Total** | **42** | **42** | **369** | **264/280 (94%)** | **882/903 (97%)** |

## UseCases
| Class | Tests | Branches | Lines |
|---|---|---|---|
| ClearDistancesUseCase | 2 | none | 2/2 (100%) |
| GetAddressCoordinatesByNameUseCase | 3 | none | 2/2 (100%) |
| GetAddressNameByCoordinatesUseCase | 3 | none | 2/2 (100%) |
| GetDistancesUseCase | 2 | none | 2/2 (100%) |
| GetElevationByCoordinatesUseCase | 6 | 4/4 (100%) | 4/4 (100%) |
| GetOpenSourceLibrariesUseCase | 2 | none | 2/2 (100%) |
| GetPositionListUseCase | 3 | none | 2/2 (100%) |
| GetStoredDistancesUseCase | 2 | none | 3/3 (100%) |
| SaveDistanceUseCase | 2 | none | 2/2 (100%) |

## Repositories
| Class | Tests | Branches | Lines |
|---|---|---|---|
| BaseAddressRepository | 3 | 2/2 (100%) | 9/9 (100%) |
| BaseCoordinatesRepository | 12 | none | 7/7 (100%) |
| BaseDistanceModeRepository | 2 | none | 5/5 (100%) |
| BaseDistanceRepository | 5 | 2/2 (100%) | 10/10 (100%) |
| BaseElevationRepository | 2 | 1/2 (50%) | 6/7 (85%) |
| BaseHintRepository | 5 | 2/2 (100%) | 9/9 (100%) |
| BaseLocationRepository | 7 | 4/4 (100%) | 27/29 (93%) |
| BaseOpenSourceRepository | 1 | none | 5/5 (100%) |
| BaseSettingsRepository | 13 | 8/8 (100%) | 17/17 (100%) |

## Mappers
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AddressCollectionEntityDataMapper | 8 | 8/8 (100%) | 12/12 (100%) |
| DistanceEntityMapper | 4 | 2/2 (100%) | 7/7 (100%) |
| ElevationEntityDataMapper | 8 | 9/9 (100%) | 11/11 (100%) |
| GeocodingErrorMessageMapper | 6 | 5/5 (100%) | 9/9 (100%) |
| LicenseMapper | 5 | 4/4 (100%) | 7/7 (100%) |
| LoadDistancesMapper | 2 | 2/2 (100%) | 18/18 (100%) |
| MapStateMapper | 9 | 30/30 (100%) | 56/56 (100%) |
| OpenSourceLibraryMapper | 7 | none | 11/11 (100%) |
| OpenSourceLibraryUiMapper | 1 | none | 13/14 (92%) |
| PositionEntityMapper | 3 | none | 5/5 (100%) |
| ShareInfoMessageMapper | 3 | none | 12/12 (100%) |

## Formatters
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AddressFormatter | 4 | 2/2 (100%) | 3/3 (100%) |
| ElevationRange | 5 | 4/4 (100%) | 7/7 (100%) |
| UnitFormatter | 10 | none | 7/7 (100%) |

## ViewModels
| Class | Tests | Branches | Lines |
|---|---|---|---|
| AddressViewModel | 11 | 10/10 (100%) | 43/51 (84%) |
| ElevationViewModel | 16 | 12/12 (100%) | 32/32 (100%) |
| MainViewModel | 83 | 63/72 (87%) | 279/284 (98%) |
| OpenSourceViewModel | 5 | 8/8 (100%) | 18/18 (100%) |
| SaveDistanceViewModel | 5 | 4/4 (100%) | 33/33 (100%) |
| SettingsViewModel | 2 | none | 12/14 (85%) |
| ShowInfoViewModel | 22 | 29/30 (96%) | 111/111 (100%) |

## Other domain classes
| Class | Tests | Branches | Lines |
|---|---|---|---|
| MapHintProcessor | 27 | 31/34 (91%) | 26/28 (92%) |
| UnitConverter | 25 | 14/16 (87%) | 12/12 (100%) |
| DistanceCalculator | 23 | 4/4 (100%) | 22/22 (100%) |

## Missed branches
- `MainViewModel` (9): one or two branches on each of 8 lines, mostly `when` guards and `&&` conditions whose other outcomes are covered.
- `MapHintProcessor` (3), `UnitConverter` (2) and `ShowInfoViewModel` (1): each is one branch of a line whose others are covered.
- `BaseElevationRepository` (1): a rejected answer, which is only logged; logging has no tests.
