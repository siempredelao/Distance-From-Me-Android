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

package gc.david.dfm.main.presentation.path

import gc.david.dfm.core.coordinates.domain.CoordinatesRepository
import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.distance.domain.DistanceModeRepository
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.main.presentation.mapper.MapLabelsMapper
import gc.david.dfm.main.presentation.mapper.MapStateMapper
import gc.david.dfm.main.presentation.mapper.toUiModel
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.DrawDistanceUiModel
import gc.david.dfm.main.presentation.model.MarkerData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Edits the path that the user measures on the map: it places, finishes, moves and closes its points and undoes them,
 * keeps the stored points and the map's drawing of them in step, and tells when the elevation must be measured again.
 * There is one per screen, so the path starts again with it.
 *
 * It knows nothing of the device's location or the hints: whoever calls it passes the location, and tells the hints.
 */
class PathEditor(
    private val coordinatesRepository: CoordinatesRepository,
    private val distanceModeRepository: DistanceModeRepository,
    private val distanceCalculator: DistanceCalculator,
    private val settingsRepository: SettingsRepository,
    private val unitFormatter: UnitFormatter,
    private val mapStateMapper: MapStateMapper,
    private val mapLabelsMapper: MapLabelsMapper
) {

    /** How a path that the user finished came out. */
    enum class FinishResult {
        FINISHED,

        /** In any position mode, the path has no first point to start from yet. */
        NEEDS_FIRST_POINT,

        /** In current position mode, there is no location to start from yet. */
        NEEDS_LOCATION
    }

    private val _state = MutableStateFlow(PathState())
    val state: StateFlow<PathState> = _state.asStateFlow()

    private val points get() = coordinatesRepository.observeDistance().value

    /** Whether the points are a closed shape. */
    private val isShapeClosed get() = coordinatesRepository.observeClosed().value

    private val isDistanceDrawn get() = _state.value.mapState.polylines.isNotEmpty()

    private val unitSystem get() = settingsRepository.getUnitSystemPreference()

    // Determines whether a multi-point distance is being marked on the map
    private var isUserSelectingPoints: Boolean = false

    // Whether the path's first point is the device's location, which the app adds and the user never placed
    private var pathStartsAtLocation = false

    /** Triggered when the user taps the map at [coordinates]. [location] is the device's location, if it is known. */
    fun onMapClick(coordinates: Coordinates, location: Coordinates?) {
        val origin = when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT -> null
            DistanceMode.FROM_CURRENT_POINT -> location ?: run {
                isUserSelectingPoints = false
                return // Without current location, we cannot calculate any distance
            }
        }

        if (!isUserSelectingPoints) {
            clearDrawing()
        }
        isUserSelectingPoints = true

        // To calculate the distance from the current position,
        // we effectively need the current position ;)
        if (points.isEmpty()) {
            pathStartsAtLocation = origin != null
            origin?.let(coordinatesRepository::append)
        }
        coordinatesRepository.append(coordinates)

        val markers = points.toMarkers()
        _state.update { it.copy(mapState = it.mapState.copy(markers = markers)) }
    }

    /** Triggered when a place that the user searched for is found at [coordinates]. */
    fun onPositionByNameResolved(coordinates: Coordinates, location: Coordinates?): FinishResult {
        return when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT if points.isEmpty() -> {
                // The place starts a path, so the next tap adds to it instead of clearing it
                isUserSelectingPoints = true
                pathStartsAtLocation = false
                coordinatesRepository.append(coordinates)
                val markers = points.toMarkers()
                _state.update {
                    it.copy(
                        mapState = it.mapState.copy(
                            markers = markers,
                            cameraUpdate = CameraUpdate.MoveTo(coordinates.toUiModel())
                        )
                    )
                }
                FinishResult.FINISHED
            }

            // Without a current location there is no distance to draw yet, so just show the place
            DistanceMode.FROM_CURRENT_POINT if location == null -> {
                updateCamera(CameraUpdate.MoveTo(coordinates.toUiModel()))
                FinishResult.NEEDS_LOCATION
            }

            DistanceMode.FROM_ANY_POINT, DistanceMode.FROM_CURRENT_POINT -> finishPath(coordinates, location)
        }
    }

    /**
     * Finishes the path at [coordinates] and draws its distance, as a long press does. [location] is the device's
     * location, if it is known.
     */
    fun finishPath(coordinates: Coordinates, location: Coordinates?): FinishResult {
        isUserSelectingPoints = true

        when (distanceModeRepository.getDistanceMode()) {
            DistanceMode.FROM_ANY_POINT -> {
                if (points.isEmpty()) {
                    return FinishResult.NEEDS_FIRST_POINT
                }
            }

            DistanceMode.FROM_CURRENT_POINT -> {
                val origin = location ?: run {
                    isUserSelectingPoints = false
                    return FinishResult.NEEDS_LOCATION // Without current location, we cannot calculate any distance
                }

                // To calculate the distance from the current position,
                // we effectively need the current position ;)
                if (points.isEmpty()) {
                    pathStartsAtLocation = true
                    coordinatesRepository.append(origin)
                }
            }
        }

        coordinatesRepository.append(coordinates)

        plotDistances(points, "", DrawDistanceUiModel.Source.MANUAL)

        isUserSelectingPoints = false
        return FinishResult.FINISHED
    }

    /**
     * Replaces the path with a distance that was stored, which is drawn under [name]. Every point of it is the
     * user's, even one that was their location back then.
     */
    fun showStoredPath(path: List<Coordinates>, name: String) {
        coordinatesRepository.replaceAll(path)
        pathStartsAtLocation = false

        plotDistances(path, name, DrawDistanceUiModel.Source.DATABASE)
    }

    fun onProjectPointClick() {
        _state.update { it.copy(projectPointDialog = mapLabelsMapper.toProjectPointDialog(unitSystem)) }
    }

    fun onProjectPointDismiss() {
        _state.update { it.copy(projectPointDialog = null) }
    }

    /**
     * Triggered when the user asks to project a point: it goes [distance] away from the path's last point, or from
     * the device's [location] when the path is still empty, on [bearingInDegrees], and finishes the path there, as a
     * long press would. [distance] is in the unit that the dialog showed, which follows the unit setting. Closes the
     * dialog, and tells whether there was a point to start from, so a point was projected.
     */
    fun projectPoint(distance: Double, bearingInDegrees: Double, location: Coordinates?): Boolean {
        _state.update { it.copy(projectPointDialog = null) }

        val start = points.lastOrNull()
            ?: location.takeIf { distanceModeRepository.getDistanceMode() == DistanceMode.FROM_CURRENT_POINT }
            ?: return false
        val destination = distanceCalculator.calculateDestination(
            start,
            unitFormatter.toMetres(distance, unitSystem),
            bearingInDegrees
        )

        return finishPath(destination, location) == FinishResult.FINISHED
    }

    /**
     * Triggered while the user drags the marker of the point at [index], which is the index in the stored points,
     * to [position]. The lines follow the finger. Nothing is stored until [onMarkerDragEnd], and while the user is
     * still placing points there are no lines to move.
     */
    fun onMarkerDrag(index: Int, position: Coordinates) {
        if (!isPointMovable(index) || !isDistanceDrawn) return

        val moved = points.toMutableList().also { it[index] = position }
        val polylines = mapStateMapper.toPolylines(moved, DrawDistanceUiModel.Source.MANUAL)
        // A closed shape follows the finger as well
        val polygon = if (isShapeClosed) mapStateMapper.toPolygon(
            moved,
            DrawDistanceUiModel.Source.MANUAL
        ) else null
        _state.update {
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
     * database no longer matches what was saved, so it becomes a manual one. Tells whether the point could be moved.
     */
    fun onMarkerDragEnd(index: Int, position: Coordinates): Boolean {
        if (!isPointMovable(index)) return false

        val wasDistanceDrawn = isDistanceDrawn
        coordinatesRepository.replaceAt(index, position)

        if (wasDistanceDrawn) {
            plotDistances(points, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
        } else {
            val markers = points.toMarkers()
            _state.update { it.copy(mapState = it.mapState.copy(markers = markers)) }
        }
        return true
    }

    /**
     * Triggered when the user closes the path into a shape. It is drawn with its area and perimeter, and the camera
     * stays where it is. A distance loaded from the database becomes a manual one, since it no longer is what was
     * saved. The next tap starts a new path, as it does after a long press.
     */
    fun onCloseShapeClick() {
        if (!distanceCalculator.canEnclose(points)) return

        coordinatesRepository.setClosed(true)
        isUserSelectingPoints = false
        plotDistances(points, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
    }

    fun onUndoClick() {
        // Undoing a closed shape opens it again, with all its points
        if (isShapeClosed) {
            coordinatesRepository.setClosed(false)
            plotDistances(points, "", DrawDistanceUiModel.Source.MANUAL, CameraAnimation.None)
            return
        }

        coordinatesRepository.removeLast()

        // The device's location only starts a path, so it goes with the last point the user placed
        val userPointCount = points.size - if (pathStartsAtLocation) 1 else 0
        if (userPointCount <= 0) {
            reset()
            return
        }

        isUserSelectingPoints = true
        val markers = points.toMarkers()
        _state.update {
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

    /** Forgets the path and clears the map. */
    fun reset() {
        isUserSelectingPoints = false
        clearDrawing()
    }

    fun updateCamera(cameraUpdate: CameraUpdate) {
        _state.update { it.copy(mapState = it.mapState.copy(cameraUpdate = cameraUpdate)) }
    }

    fun onCameraUpdateHandled() {
        _state.update { it.copy(mapState = it.mapState.copy(cameraUpdate = null)) }
    }

    fun onMapClearHandled() {
        _state.update { it.copy(mapState = it.mapState.copy(clearMap = false)) }
    }

    fun onElevationUpdateHandled() {
        _state.update { it.copy(triggerElevationUpdate = null) }
    }

    private fun clearDrawing() {
        coordinatesRepository.clear()
        _state.update {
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

    // The device's location only starts a path, so there is no point of the user's to move there
    private fun isPointMovable(index: Int) =
        index in points.indices && !(pathStartsAtLocation && index == 0)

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
        path: List<Coordinates>,
        distanceName: String,
        source: DrawDistanceUiModel.Source,
        cameraAnimation: CameraAnimation = settingsRepository.getCameraAnimation()
    ) {
        val unitSystem = unitSystem
        val model = DrawDistanceUiModel(
            path,
            distanceName,
            mapLabelsMapper.toDistanceLabel(distanceCalculator.calculateTotalDistance(path), unitSystem),
            source,
            pathStartsAtLocation,
            cameraAnimation,
            closedShape = if (isShapeClosed) {
                mapLabelsMapper.toClosedShape(
                    distanceCalculator.calculateArea(path),
                    distanceCalculator.calculatePerimeter(path),
                    unitSystem
                )
            } else {
                null
            }
        )
        val newMapState = mapStateMapper.toMapUiState(model)
        _state.update { state ->
            state.copy(
                mapState = newMapState,
                triggerElevationUpdate = path
            )
        }
    }
}
