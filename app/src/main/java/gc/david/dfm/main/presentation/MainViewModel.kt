/*
 * Copyright (c) 2026 David Aguiar Gonzalez
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package gc.david.dfm.main.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import gc.david.dfm.BuildConfigProvider
import gc.david.dfm.R
import gc.david.dfm.core.coordinates.domain.CoordinatesRepository
import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.distances.domain.GetDistancesUseCase
import gc.david.dfm.core.distances.domain.GetPositionListUseCase
import gc.david.dfm.core.distances.domain.model.PositionListResult
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.distance.domain.DistanceModeRepository
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.location.domain.LocationRepository
import gc.david.dfm.location.domain.PermissionChecker
import gc.david.dfm.main.domain.GetStoredDistancesUseCase
import gc.david.dfm.main.presentation.mapper.LoadDistancesMapper
import gc.david.dfm.main.presentation.mapper.MapStateMapper
import gc.david.dfm.main.presentation.mapper.toUiModel
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.ClosedShapeUiModel
import gc.david.dfm.main.presentation.model.DrawDistanceUiModel
import gc.david.dfm.main.presentation.model.MainUiState
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel
import gc.david.dfm.main.presentation.model.SideNavigationItemId
import gc.david.dfm.onboarding.domain.MapHintProcessor
import gc.david.dfm.onboarding.domain.model.MapHint
import gc.david.dfm.onboarding.domain.model.MapHintEvent
import gc.david.dfm.onboarding.domain.model.MapSituation
import gc.david.dfm.support.android.domain.ConnectionManager
import gc.david.dfm.support.android.presentation.ResourceProvider
import gc.david.dfm.support.coroutines.launchCatching
import gc.david.dfm.support.coroutines.logUnexpectedFailure
import gc.david.dfm.toCoordinates
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import timber.log.Timber

class MainViewModel(
    private val getDistancesUseCase: GetDistancesUseCase,
    private val getStoredDistancesUseCase: GetStoredDistancesUseCase,
    private val getPositionListUseCase: GetPositionListUseCase,
    private val connectionManager: ConnectionManager,
    private val resourceProvider: ResourceProvider,
    private val settingsRepository: SettingsRepository,
    private val distanceModeRepository: DistanceModeRepository,
    private val locationRepository: LocationRepository,
    private val permissionChecker: PermissionChecker,
    private val coordinatesRepository: CoordinatesRepository,
    private val distanceCalculator: DistanceCalculator,
    private val unitFormatter: UnitFormatter,
    private val buildConfigProvider: BuildConfigProvider,
    private val mapStateMapper: MapStateMapper,
    private val loadDistancesMapper: LoadDistancesMapper,
    private val mapHintProcessor: MapHintProcessor
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val coordinates get() = coordinatesRepository.observeDistance().value
    private val unitSystem: UnitSystem
        get() = settingsRepository.getUnitSystemPreference()

    // Moves to current position if app has just started
    private var appHasJustStarted = true

    // The device's last known position, or null until the first location arrives
    private val currentLocation = MutableStateFlow<Coordinates?>(null)

    // Whether the elevation chart is on the screen with the switch for its line of sight
    private val isLineOfSightSwitchVisible = MutableStateFlow(false)

    /** What the map can tell the user about its next step, or null when there is nothing to say. */
    val hint: StateFlow<MapHint?> =
        mapHintProcessor
            .observeHint(
                combine(
                    _uiState,
                    currentLocation,
                    isLineOfSightSwitchVisible
                ) { state, location, isSwitchVisible ->
                    state.toMapSituation(location, isSwitchVisible)
                }
            )
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Whether there is a point to undo. The map draws exactly the stored points, so the two can't disagree. */
    val isUndoAvailable: StateFlow<Boolean> =
        coordinatesRepository
            .observeDistance()
            .map { it.isNotEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** Whether the points are a closed shape. */
    private val isShapeClosed get() = coordinatesRepository.observeClosed().value

    /** Whether the points can be closed into a shape: there are enough of them and it isn't closed yet. */
    val canCloseShape: StateFlow<Boolean> =
        combine(
            coordinatesRepository.observeDistance(),
            coordinatesRepository.observeClosed()
        ) { points, isClosed -> distanceCalculator.canEnclose(points) && !isClosed }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /**
     * Whether a point can be projected: from the last point of the path, or in current position mode from the
     * device's location, which starts the path. In any position mode there is nothing to project from until a point
     * is placed.
     */
    val canProjectPoint: StateFlow<Boolean> =
        combine(
            coordinatesRepository.observeDistance(),
            _uiState.map { it.distanceMode }.distinctUntilChanged(),
            currentLocation
        ) { points, mode, location ->
            points.isNotEmpty() || (mode == DistanceMode.FROM_CURRENT_POINT && location != null)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    // The situation that the user is acting on
    private val currentSituation
        get() = _uiState.value.toMapSituation(
            currentLocation.value,
            isLineOfSightSwitchVisible.value
        )

    // Determines whether a multi-point distance is being marked on the map
    private var isUserSelectingPoints: Boolean = false

    // Whether the path's first point is the device's location, which the app adds and the user never placed
    private var pathStartsAtLocation = false

    // Ask for location at most once per screen, so a refusal can never turn into a prompt loop
    private var hasPromptedForLocationPermission = false

    // onStart runs on every Activity creation, but the screen starts once per ViewModel: a recreation (dark mode,
    // locale, resizing) must not collect the distances twice or tell the user again that they are offline
    private var isStarted = false

    init {
        // The points outlive the screen, but its drawing doesn't: without this, a long press on a reopened map would
        // join the points of a path that is no longer drawn
        coordinatesRepository.clear()

        // Initialize with current distance mode and side navigation state
        val initialDistanceMode = distanceModeRepository.getDistanceMode()
        _uiState.update {
            it.copy(
                distanceMode = initialDistanceMode,
                sideNavigationState = it.sideNavigationState.copy(
                    selectedItemId = when (initialDistanceMode) {
                        DistanceMode.FROM_CURRENT_POINT -> SideNavigationItemId.CURRENT_POSITION
                        DistanceMode.FROM_ANY_POINT -> SideNavigationItemId.ANY_POSITION
                    }
                )
            )
        }
    }

    fun onStart() {
        if (!isStarted) {
            isStarted = true
            observeStoredDistances()
            if (!connectionManager.isOnline()) {
                _uiState.update { it.copy(showConnectionIssue = true) }
            }
        }
        _uiState.update {
            it.copy(
                sideNavigationState = it.sideNavigationState.copy(
                    showDebugOptions = !buildConfigProvider.isReleaseBuild()
                )
            )
        }

        // Request location permission on startup if mode is FROM_CURRENT_POINT
        if (!hasPromptedForLocationPermission &&
            distanceModeRepository.getDistanceMode() == DistanceMode.FROM_CURRENT_POINT &&
            !permissionChecker.isLocationPermissionGranted()
        ) {
            hasPromptedForLocationPermission = true
            _uiState.update { it.copy(requestLocationPermission = true) }
        }
    }

    // Shows the "Show distances" menu item only while there are distances to load
    private fun observeStoredDistances() {
        getDistancesUseCase()
            .map { it.isNotEmpty() }
            .onEach { hasDistances ->
                _uiState.update {
                    it.copy(
                        sideNavigationState = it.sideNavigationState.copy(
                            showLoadMenuItem = hasDistances
                        )
                    )
                }
            }
            // A database that can't be read leaves the item hidden instead of crashing the app
            .catch { logUnexpectedFailure(TAG, it) }
            .launchIn(viewModelScope)
    }

    /**
     * Triggered when the user taps on the "Show distances" menu item.
     */
    fun onLoadDistancesClick() {
        getStoredDistancesUseCase()
            .map(loadDistancesMapper::map)
            .catch { Timber.tag(TAG).e(it) }
            .take(1)
            .onEach {
                _uiState.update { state -> state.copy(selectFromDistancesLoaded = it) }
            }
            .launchIn(viewModelScope)
    }

    /**
     * Triggered when the user selects a distance from the loaded distances dialog.
     */
    fun onDistanceToShowSelected(id: Long, name: String) {
        launchCatching(onError = { logUnexpectedFailure(TAG, it) }) {
            when (val result = getPositionListUseCase(id)) {
                is PositionListResult.Found -> {
                    val coordinates = result.positions.toCoordinates()
                    coordinatesRepository.replaceAll(coordinates)
                    // Every point of a saved distance is the user's, even one that was their location back then
                    pathStartsAtLocation = false

                    plotDistances(coordinates, name, DrawDistanceUiModel.Source.DATABASE)
                }

                // Keep the current drawing instead of clearing the map for a distance with nothing to show
                PositionListResult.NotFound -> Timber.tag(TAG).w("Distance $id has no positions")
            }
        }
    }

    fun onDistanceFromCurrentPositionSet() {
        distanceModeRepository.setDistanceMode(DistanceMode.FROM_CURRENT_POINT)
        _uiState.update {
            it.copy(
                distanceMode = DistanceMode.FROM_CURRENT_POINT,
                sideNavigationState = it.sideNavigationState.copy(
                    selectedItemId = SideNavigationItemId.CURRENT_POSITION
                )
            )
        }
        resetMap()
        if (!permissionChecker.isLocationPermissionGranted()) {
            _uiState.update { it.copy(showLocationPermissionSnackbar = true) }
        }
    }

    fun onDistanceFromAnyPositionSet() {
        distanceModeRepository.setDistanceMode(DistanceMode.FROM_ANY_POINT)
        _uiState.update {
            it.copy(
                distanceMode = DistanceMode.FROM_ANY_POINT,
                sideNavigationState = it.sideNavigationState.copy(
                    selectedItemId = SideNavigationItemId.ANY_POSITION
                )
            )
        }
        resetMap()
    }

    fun onMyLocationButtonClick() {
        val coordinates = currentLocation.value ?: return
        _uiState.update {
            it.copy(mapState = it.mapState.copy(cameraUpdate = CameraUpdate.MoveTo(coordinates.toUiModel())))
        }
    }

    /**
     * Follows the device's location while location access is granted. The caller chooses how long: MainActivity runs
     * it while the screen is started, so location updates stop in the background.
     */
    suspend fun trackLocation() {
        uiState
            .map { it.isLocationPermissionGranted }
            .distinctUntilChanged()
            .collectLatest { granted ->
                if (granted) {
                    locationRepository.observeLocation().collect(::onLocationChanged)
                }
            }
    }

    private fun onLocationChanged(coordinates: Coordinates) {
        currentLocation.value = coordinates
        _uiState.update { it.copy(isMyLocationButtonVisible = it.isLocationPermissionGranted) }

        if (appHasJustStarted) {
            Timber.tag(TAG).d("onLocationChanged appHasJustStarted")

            _uiState.update {
                it.copy(mapState = it.mapState.copy(cameraUpdate = CameraUpdate.ZoomTo(coordinates.toUiModel())))
            }
            appHasJustStarted = false
        }
    }

    fun onMapClick(coordinates: Coordinates) {
        Timber.tag(TAG).d("onMapClick $coordinates")
        mapHintProcessor.onEvent(MapHintEvent.MapTapped(currentSituation))

        val origin = when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT -> null
            DistanceMode.FROM_CURRENT_POINT -> currentLocation.value ?: run {
                isUserSelectingPoints = false
                return // Without current location, we cannot calculate any distance
            }
        }

        if (!isUserSelectingPoints) {
            coordinatesRepository.clear()
            _uiState.update {
                it.copy(
                    mapState = it.mapState.copy(
                        clearMap = true,
                        markers = persistentListOf(),
                        polylines = persistentListOf(),
                        polygon = null
                    ),
                    // No distance, so no profile either
                    triggerElevationUpdate = emptyList()
                )
            }
        }
        isUserSelectingPoints = true

        // To calculate the distance from the current position,
        // we effectively need the current position ;)
        if (this@MainViewModel.coordinates.isEmpty()) {
            pathStartsAtLocation = origin != null
            origin?.let(coordinatesRepository::append)
        }
        coordinatesRepository.append(coordinates)

        val markers = this@MainViewModel.coordinates.toMarkers()
        _uiState.update {
            it.copy(mapState = it.mapState.copy(markers = markers))
        }
    }

    fun onPositionByNameResolved(coordinates: Coordinates) {
        when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT if this@MainViewModel.coordinates.isEmpty() -> {
                // The place starts a path, so the next tap adds to it instead of clearing it
                isUserSelectingPoints = true
                pathStartsAtLocation = false
                coordinatesRepository.append(coordinates)
                val markers = this@MainViewModel.coordinates.toMarkers()
                _uiState.update {
                    it.copy(
                        mapState = it.mapState.copy(
                            markers = markers,
                            cameraUpdate = CameraUpdate.MoveTo(coordinates.toUiModel())
                        )
                    )
                }
            }

            // Without a current location there is no distance to draw yet, so just show the place
            DistanceMode.FROM_CURRENT_POINT if currentLocation.value == null -> _uiState.update {
                it.copy(mapState = it.mapState.copy(cameraUpdate = CameraUpdate.MoveTo(coordinates.toUiModel())))
            }

            DistanceMode.FROM_ANY_POINT, DistanceMode.FROM_CURRENT_POINT -> finishPath(coordinates)
        }
    }

    fun onMapLongClick(coordinates: Coordinates) {
        Timber.tag(TAG).d("onMapLongClick $coordinates")
        mapHintProcessor.onEvent(MapHintEvent.MapLongPressed(currentSituation))
        finishPath(coordinates)
    }

    private fun finishPath(coordinates: Coordinates) {
        isUserSelectingPoints = true

        when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT -> {
                if (this@MainViewModel.coordinates.isEmpty()) {
                    _uiState.update { it.copy(errorMessage = resourceProvider.get(R.string.toast_first_point_needed)) }
                    return
                }
            }

            DistanceMode.FROM_CURRENT_POINT -> {
                val origin = currentLocation.value ?: run {
                    isUserSelectingPoints = false
                    return // Without current location, we cannot calculate any distance
                }

                // To calculate the distance from the current position,
                // we effectively need the current position ;)
                if (this@MainViewModel.coordinates.isEmpty()) {
                    pathStartsAtLocation = true
                    coordinatesRepository.append(origin)
                }
            }
        }

        coordinatesRepository.append(coordinates)

        plotDistances(this@MainViewModel.coordinates, "", DrawDistanceUiModel.Source.MANUAL)

        isUserSelectingPoints = false
    }

    fun onProjectPointClick() {
        val distanceUnit = unitFormatter.getLargeDistanceUnitLabel(unitSystem)
        _uiState.update { it.copy(projectPointDialog = ProjectPointDialogUiModel(distanceUnit)) }
    }

    fun onProjectPointDismiss() {
        _uiState.update { it.copy(projectPointDialog = null) }
    }

    /**
     * Triggered when the user asks to project a point: it goes [distance] away from the path's last point, or from
     * the device's location when the path is still empty, on [bearingInDegrees], and finishes the path there, as a long
     * press would. [distance] is in the unit that the dialog showed, which follows the unit setting.
     */
    fun onProjectPoint(distance: Double, bearingInDegrees: Double) {
        _uiState.update { it.copy(projectPointDialog = null) }

        val start = coordinates.lastOrNull()
            ?: currentLocation.value.takeIf { distanceModeRepository.getDistanceMode() == DistanceMode.FROM_CURRENT_POINT }
            ?: return
        val destination = distanceCalculator.calculateDestination(
            start,
            unitFormatter.toMetres(distance, unitSystem),
            bearingInDegrees
        )

        // Projecting a point finishes the path, which is what the hint to long press asks for
        mapHintProcessor.onEvent(MapHintEvent.MapLongPressed(currentSituation))
        finishPath(destination)
    }

    /**
     * Triggered while the user drags the marker of the point at [index], which is the index in the stored points,
     * to [position]. The lines follow the finger. Nothing is stored until [onMarkerDragEnd], and while the user is
     * still placing points there are no lines to move.
     */
    fun onMarkerDrag(index: Int, position: Coordinates) {
        if (!isPointMovable(index) || !isDistanceDrawn) return

        val moved = coordinates.toMutableList().also { it[index] = position }
        val polylines = mapStateMapper.toPolylines(moved, DrawDistanceUiModel.Source.MANUAL)
        // A closed shape follows the finger as well
        val polygon = if (isShapeClosed) mapStateMapper.toPolygon(
            moved,
            DrawDistanceUiModel.Source.MANUAL
        ) else null
        _uiState.update {
            it.copy(
                mapState = it.mapState.copy(
                    polylines = polylines,
                    polygon = polygon
                )
            )
        }
    }

    /**
     * Triggered when the user drops the marker of the point at [index] on [position]. A distance that is drawn is
     * measured again, with the elevation profile, and the camera stays where it is. A distance loaded from the
     * database no longer matches what was saved, so it becomes a manual one.
     */
    fun onMarkerDragEnd(index: Int, position: Coordinates) {
        if (!isPointMovable(index)) return

        mapHintProcessor.onEvent(MapHintEvent.PointMoved)
        val wasDistanceDrawn = isDistanceDrawn
        coordinatesRepository.replaceAt(index, position)

        if (wasDistanceDrawn) {
            plotDistances(coordinates, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
        } else {
            val markers = coordinates.toMarkers()
            _uiState.update { it.copy(mapState = it.mapState.copy(markers = markers)) }
        }
    }

    /**
     * Triggered when the user closes the path into a shape. It is drawn with its area and perimeter, and the camera
     * stays where it is. A distance loaded from the database becomes a manual one, since it no longer is what was
     * saved. The next tap starts a new path, as it does after a long press.
     */
    fun onCloseShapeClick() {
        if (!distanceCalculator.canEnclose(coordinates)) return

        coordinatesRepository.setClosed(true)
        isUserSelectingPoints = false
        plotDistances(coordinates, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
    }

    // The device's location only starts a path, so there is no point of the user's to move there
    private fun isPointMovable(index: Int) =
        index in coordinates.indices && !(pathStartsAtLocation && index == 0)

    private val isDistanceDrawn get() = _uiState.value.mapState.polylines.isNotEmpty()

    fun onUndoClick() {
        // Undoing a closed shape opens it again, with all its points
        if (isShapeClosed) {
            coordinatesRepository.setClosed(false)
            plotDistances(coordinates, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
            return
        }

        coordinatesRepository.removeLast()

        // The device's location only starts a path, so it goes with the last point the user placed
        val userPointCount = coordinates.size - if (pathStartsAtLocation) 1 else 0
        if (userPointCount <= 0) {
            resetMap()
            return
        }

        isUserSelectingPoints = true
        val markers = coordinates.toMarkers()
        _uiState.update {
            it.copy(
                mapState = it.mapState.copy(
                    markers = markers,
                    polylines = persistentListOf(),
                    polygon = null
                ),
                // No distance, so no profile either
                triggerElevationUpdate = emptyList()
            )
        }
    }

    fun onAddressSearch(query: String) {
        Timber.tag(TAG).d("onAddressSearch $query")

        _uiState.update { it.copy(searchAddress = query) }
    }

    private fun resetMap() {
        isUserSelectingPoints = false
        coordinatesRepository.clear()
        _uiState.update {
            it.copy(
                mapState = it.mapState.copy(
                    clearMap = true,
                    markers = persistentListOf(),
                    polylines = persistentListOf(),
                    polygon = null
                ),
                // No distance, so no profile either
                triggerElevationUpdate = emptyList()
            )
        }
    }

    fun onForceCrashClick() {
        throw RuntimeException("User forced crash")
    }

    fun onConnectionIssueShown() {
        _uiState.update { it.copy(showConnectionIssue = false) }
    }

    fun onErrorMessageShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onDistancesLoadedHandled() {
        _uiState.update { it.copy(selectFromDistancesLoaded = null) }
    }

    fun onCameraUpdateHandled() {
        _uiState.update { it.copy(mapState = it.mapState.copy(cameraUpdate = null)) }
    }

    fun onSearchAddressHandled() {
        _uiState.update { it.copy(searchAddress = null) }
    }

    fun onMapClearHandled() {
        _uiState.update { it.copy(mapState = it.mapState.copy(clearMap = false)) }
    }

    fun onHintClosed(hint: MapHint) {
        mapHintProcessor.onEvent(MapHintEvent.HintClosed(hint))
    }

    fun onLineOfSightSwitchVisibilityChanged(isVisible: Boolean) {
        isLineOfSightSwitchVisible.value = isVisible
    }

    fun onLineOfSightSwitched() {
        mapHintProcessor.onEvent(MapHintEvent.LineOfSightSwitched)
    }

    fun onInfoWindowClick() {
        mapHintProcessor.onEvent(MapHintEvent.DetailsOpened)
        _uiState.update { it.copy(openShowInfo = true) }
    }

    fun onOpenShowInfoHandled() {
        _uiState.update { it.copy(openShowInfo = false) }
    }

    fun onElevationUpdateHandled() {
        _uiState.update { it.copy(triggerElevationUpdate = null) }
    }

    fun onLocationPermissionSnackbarShown() {
        _uiState.update { it.copy(showLocationPermissionSnackbar = false) }
    }

    /**
     * Triggered when the user refuses location access. [permanently] is true when Android will no longer show its
     * permission dialog, so only the app's system settings can grant it.
     */
    fun onLocationPermissionDenied(permanently: Boolean) {
        // Without location, fall back to measuring between any two points, as the rationale dialog's Cancel does
        onDistanceFromAnyPositionSet()
        if (permanently) {
            _uiState.update { it.copy(showLocationPermissionSnackbar = true) }
        }
    }

    /**
     * Triggered when location access may have changed: after the permission dialog, and on every resume, which
     * covers a grant made in the system settings.
     */
    fun onLocationPermissionChanged() {
        val isGranted = permissionChecker.isLocationPermissionGranted()
        _uiState.update {
            it.copy(
                isLocationPermissionGranted = isGranted,
                isMyLocationButtonVisible = isGranted && currentLocation.value != null
            )
        }
    }

    fun onLocationPermissionRequestHandled() {
        _uiState.update { it.copy(requestLocationPermission = false) }
    }

    private fun MainUiState.toMapSituation(
        location: Coordinates?,
        isLineOfSightSwitchVisible: Boolean
    ) =
        MapSituation(
            distanceMode = distanceMode,
            isLocationPermissionGranted = isLocationPermissionGranted,
            hasLocation = location != null,
            hasPoints = mapState.markers.isNotEmpty(),
            isDistanceDrawn = mapState.polylines.isNotEmpty(),
            isLineOfSightSwitchVisible = isLineOfSightSwitchVisible
        )

    // Simple markers, with no distance info yet
    private fun List<Coordinates>.toMarkers() =
        mapIndexed { index, coordinates ->
            MarkerData(
                position = coordinates.toUiModel(),
                index = index,
                // The device's location only starts a path, so it isn't the user's to move
                isDraggable = !(pathStartsAtLocation && index == 0)
            )
        }.toImmutableList()

    private fun plotDistances(
        coordinates: List<Coordinates>,
        distanceName: String,
        source: DrawDistanceUiModel.Source,
        cameraAnimation: CameraAnimation = settingsRepository.getCameraAnimation()
    ) {
        val distanceInMetres = distanceCalculator.calculateTotalDistance(coordinates)
        val model = DrawDistanceUiModel(
            coordinates,
            distanceName,
            unitFormatter.formatDistance(distanceInMetres, unitSystem),
            source,
            pathStartsAtLocation,
            cameraAnimation,
            closedShape = if (isShapeClosed) toClosedShape(coordinates) else null
        )
        val newMapState = mapStateMapper.toMapUiState(model)
        _uiState.update { state ->
            state.copy(
                mapState = newMapState,
                triggerElevationUpdate = coordinates
            )
        }
    }

    private fun toClosedShape(coordinates: List<Coordinates>) =
        ClosedShapeUiModel(
            areaLabel = resourceProvider.get(
                R.string.map_shape_area,
                unitFormatter.formatArea(distanceCalculator.calculateArea(coordinates), unitSystem)
            ),
            perimeterLabel = resourceProvider.get(
                R.string.map_shape_perimeter,
                unitFormatter.formatDistance(
                    distanceCalculator.calculatePerimeter(coordinates),
                    unitSystem
                )
            )
        )

    companion object {

        private const val TAG = "MainViewModel"
    }
}
