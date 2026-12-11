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
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.distance.domain.DistanceModeRepository
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.main.domain.GetStoredDistancesUseCase
import gc.david.dfm.main.presentation.location.LocationTracker
import gc.david.dfm.main.presentation.mapper.LoadDistancesMapper
import gc.david.dfm.main.presentation.mapper.MapLabelsMapper
import gc.david.dfm.main.presentation.mapper.toUiModel
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.MainUiState
import gc.david.dfm.main.presentation.model.MapButtonsUiState
import gc.david.dfm.main.presentation.model.SideNavigationItemId
import gc.david.dfm.main.presentation.path.PathEditor
import gc.david.dfm.onboarding.domain.MapHintProcessor
import gc.david.dfm.onboarding.domain.model.MapHint
import gc.david.dfm.onboarding.domain.model.MapHintEvent
import gc.david.dfm.onboarding.domain.model.MapSituation
import gc.david.dfm.support.android.domain.ConnectionManager
import gc.david.dfm.support.android.presentation.ResourceProvider
import gc.david.dfm.support.coroutines.launchCatching
import gc.david.dfm.support.coroutines.logUnexpectedFailure
import gc.david.dfm.toCoordinates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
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
    private val locationTracker: LocationTracker,
    private val coordinatesRepository: CoordinatesRepository,
    private val distanceCalculator: DistanceCalculator,
    private val unitFormatter: UnitFormatter,
    private val buildConfigProvider: BuildConfigProvider,
    private val mapLabelsMapper: MapLabelsMapper,
    private val pathEditor: PathEditor,
    private val loadDistancesMapper: LoadDistancesMapper,
    private val mapHintProcessor: MapHintProcessor
) : ViewModel() {

    // Everything on the screen but what the map draws of the path, which the path editor keeps
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> =
        combine(_uiState, pathEditor.state) { state, path ->
            state.copy(mapState = path.mapState, triggerElevationUpdate = path.triggerElevationUpdate)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = MainUiState())

    private val coordinates get() = coordinatesRepository.observeDistance().value
    private val unitSystem: UnitSystem
        get() = settingsRepository.getUnitSystemPreference()

    // The device's last known position, or null until the first location arrives
    private val currentLocation: StateFlow<Coordinates?> = locationTracker.currentLocation

    // Whether the elevation chart is on the screen with the switch for its line of sight
    private val isLineOfSightSwitchVisible = MutableStateFlow(false)

    /** What the map can tell the user about its next step, or null when there is nothing to say. */
    val hint: StateFlow<MapHint?> =
        mapHintProcessor
            .observeHint(
                combine(
                    uiState,
                    currentLocation,
                    isLineOfSightSwitchVisible
                ) { state, location, isSwitchVisible ->
                    state.toMapSituation(location, isSwitchVisible)
                }
            )
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /**
     * Which of the buttons over the map are shown. They follow the stored points, which the map draws exactly, so the
     * two can't disagree. In any position mode there is nothing to project from until a point is placed, and in
     * current position mode the device's location starts the path.
     */
    val buttons: StateFlow<MapButtonsUiState> =
        combine(
            coordinatesRepository.observeDistance(),
            coordinatesRepository.observeClosed(),
            _uiState.map { it.distanceMode }.distinctUntilChanged(),
            locationTracker.isPermissionGranted,
            currentLocation
        ) { points, isClosed, mode, isGranted, location ->
            MapButtonsUiState(
                canUndo = points.isNotEmpty(),
                canCloseShape = distanceCalculator.canEnclose(points) && !isClosed,
                canProjectPoint = points.isNotEmpty() || (mode == DistanceMode.FROM_CURRENT_POINT && location != null),
                showMyLocation = isGranted && location != null
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = MapButtonsUiState())

    // The situation that the user is acting on
    private val currentSituation
        get() = uiState.value.toMapSituation(
            currentLocation.value,
            isLineOfSightSwitchVisible.value
        )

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

        locationTracker.isPermissionGranted
            .onEach { granted -> _uiState.update { it.copy(isLocationPermissionGranted = granted) } }
            .launchIn(viewModelScope)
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
            !locationTracker.isPermissionCurrentlyGranted()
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
                    pathEditor.showStoredPath(result.positions.toCoordinates(), name)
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
        pathEditor.reset()
        if (!locationTracker.isPermissionCurrentlyGranted()) {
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
        pathEditor.reset()
    }

    fun onMyLocationButtonClick() {
        val coordinates = currentLocation.value ?: return
        pathEditor.updateCamera(CameraUpdate.MoveTo(coordinates.toUiModel()))
    }

    /**
     * Follows the device's location while location access is granted. The caller chooses how long: MainActivity runs
     * it while the screen is started, so location updates stop in the background.
     */
    suspend fun trackLocation() {
        // Moves to the current position if the app has just started
        locationTracker.track { coordinates ->
            Timber.tag(TAG).d("onLocationChanged appHasJustStarted")

            pathEditor.updateCamera(CameraUpdate.ZoomTo(coordinates.toUiModel()))
        }
    }

    fun onMapClick(coordinates: Coordinates) {
        Timber.tag(TAG).d("onMapClick $coordinates")
        mapHintProcessor.onEvent(MapHintEvent.MapTapped(currentSituation))

        pathEditor.onMapClick(coordinates, currentLocation.value)
    }

    fun onPositionByNameResolved(coordinates: Coordinates) {
        pathEditor.onPositionByNameResolved(coordinates, currentLocation.value).tellIfFirstPointIsNeeded()
    }

    fun onMapLongClick(coordinates: Coordinates) {
        Timber.tag(TAG).d("onMapLongClick $coordinates")
        mapHintProcessor.onEvent(MapHintEvent.MapLongPressed(currentSituation))
        pathEditor.finishPath(coordinates, currentLocation.value).tellIfFirstPointIsNeeded()
    }

    private fun PathEditor.FinishResult.tellIfFirstPointIsNeeded() {
        if (this == PathEditor.FinishResult.NEEDS_FIRST_POINT) {
            _uiState.update { it.copy(errorMessage = resourceProvider.get(R.string.toast_first_point_needed)) }
        }
    }

    fun onProjectPointClick() {
        _uiState.update { it.copy(projectPointDialog = mapLabelsMapper.toProjectPointDialog(unitSystem)) }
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
        pathEditor.finishPath(destination, currentLocation.value).tellIfFirstPointIsNeeded()
    }

    /**
     * Triggered while the user drags the marker of the point at [index], which is the index in the stored points,
     * to [position].
     */
    fun onMarkerDrag(index: Int, position: Coordinates) {
        pathEditor.onMarkerDrag(index, position)
    }

    /** Triggered when the user drops the marker of the point at [index] on [position]. */
    fun onMarkerDragEnd(index: Int, position: Coordinates) {
        if (pathEditor.onMarkerDragEnd(index, position)) {
            mapHintProcessor.onEvent(MapHintEvent.PointMoved)
        }
    }

    fun onCloseShapeClick() {
        pathEditor.onCloseShapeClick()
    }

    fun onUndoClick() {
        pathEditor.onUndoClick()
    }

    fun onAddressSearch(query: String) {
        Timber.tag(TAG).d("onAddressSearch $query")

        _uiState.update { it.copy(searchAddress = query) }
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
        pathEditor.onCameraUpdateHandled()
    }

    fun onSearchAddressHandled() {
        _uiState.update { it.copy(searchAddress = null) }
    }

    fun onMapClearHandled() {
        pathEditor.onMapClearHandled()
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
        pathEditor.onElevationUpdateHandled()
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
        locationTracker.refreshPermission()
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

    companion object {

        private const val TAG = "MainViewModel"
    }
}
