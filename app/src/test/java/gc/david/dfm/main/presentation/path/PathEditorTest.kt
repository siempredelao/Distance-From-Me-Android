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

import android.content.Context
import android.content.res.Resources
import gc.david.dfm.R
import gc.david.dfm.core.coordinates.data.BaseCoordinatesRepository
import gc.david.dfm.core.coordinates.data.CoordinatesMemoryDataSource
import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.core.units.domain.UnitConverter
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.distance.data.BaseDistanceModeRepository
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.main.presentation.mapper.MapLabelsMapper
import gc.david.dfm.main.presentation.mapper.MapStateMapper
import gc.david.dfm.main.presentation.mapper.toUiModel
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolylineData
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel
import gc.david.dfm.main.presentation.path.PathEditor.FinishResult
import gc.david.dfm.support.android.presentation.ResourceProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.anyVararg
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.Locale

class PathEditorTest {

    private val coordinatesRepository = BaseCoordinatesRepository(CoordinatesMemoryDataSource())
    private val distanceModeRepository = BaseDistanceModeRepository()
    private val settingsRepository = mock<SettingsRepository>()
    private val resourceProvider = mock<ResourceProvider>()
    private val context = mock<Context>()
    private val resources = mock<Resources>()
    private val defaultLocale = Locale.getDefault()

    private val editor = PathEditor(
        coordinatesRepository,
        distanceModeRepository,
        DistanceCalculator(),
        settingsRepository,
        UnitFormatter(UnitConverter()),
        MapStateMapper(context),
        MapLabelsMapper(UnitFormatter(UnitConverter()), resourceProvider)
    )

    // The device's location, which the tests pass to the editor as the ViewModel does: null until it is known
    private var location: Coordinates? = null

    // The points of the path, which the repository keeps between calls
    private val storedPath get() = coordinatesRepository.observeDistance().value

    private val mapState get() = editor.state.value.mapState

    // The path as the map draws it
    private val drawnPath
        get() = mapState.polylines.let { lines ->
            lines.take(1).map(PolylineData::start) + lines.map(PolylineData::end)
        }.map { Coordinates(it.latitude, it.longitude) }
    private val markers get() = mapState.markers
    private val polygonPoints
        get() = mapState.polygon?.points?.map { Coordinates(it.latitude, it.longitude) }

    @BeforeEach
    fun setup() {
        // The label's separators follow the locale
        Locale.setDefault(Locale.US)
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.METRIC)
        whenever(settingsRepository.getCameraAnimation()).thenReturn(CameraAnimation.None)
        whenever(context.resources).thenReturn(resources)
    }

    @AfterEach
    fun tearDown() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `starts with an empty map and no elevation to measure`() {
        assertTrue(markers.isEmpty())
        assertTrue(mapState.polylines.isEmpty())
        assertNull(mapState.polygon)
        assertNull(editor.state.value.triggerElevationUpdate)
    }

    // Taps

    @Test
    fun `a tap adds its point in any position mode`() {
        givenAnyPositionMode()

        editor.onMapClick(POINT_A, location)

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(listOf(MarkerData(POINT_A.toUiModel(), 0)), markers)
    }

    @Test
    fun `a tap does nothing without a location in current position mode`() {
        editor.onMapClick(POINT_A, location)

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertTrue(markers.isEmpty())
    }

    @Test
    fun `a tap starts the path at the location in current position mode`() {
        givenLocation(LONDON)

        editor.onMapClick(POINT_A, location)

        assertEquals(listOf(LONDON, POINT_A), storedPath)
        assertEquals(listOf(false, true), markers.map { it.isDraggable })
    }

    @Test
    fun `a tap after a search keeps the searched place as the start in any position mode`() {
        givenAnyPositionMode()
        editor.onPositionByNameResolved(POINT_A, location)

        editor.onMapClick(POINT_B, location)

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(listOf(MarkerData(POINT_A.toUiModel(), 0), MarkerData(POINT_B.toUiModel(), 1)), markers)
    }

    @Test
    fun `taps add points that a long press joins into one path`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        editor.finishPath(POINT_C, location)

        assertEquals(listOf(POINT_A, POINT_B, POINT_C), drawnPath)
        assertEquals(MarkerData.InfoWindow.Visible("222.39 km"), markers.last().infoWindow)
    }

    @Test
    fun `a tap after a drawn distance starts a new path`() {
        givenDistanceDrawn()

        editor.onMapClick(POINT_C, location)

        assertEquals(listOf(POINT_C), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(MarkerData(POINT_C.toUiModel(), 0)), markers)
    }

    @Test
    fun `a tap after a drawn distance clears the map and drops its elevation profile`() {
        givenDistanceDrawn()
        editor.onElevationUpdateHandled()

        editor.onMapClick(POINT_C, location)

        assertEquals(emptyList<Coordinates>(), editor.state.value.triggerElevationUpdate)
        assertTrue(mapState.clearMap)
    }

    @Test
    fun `every tapped point has a draggable marker with the index of its point`() {
        givenAnyPositionMode()

        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        assertEquals(listOf(0, 1), markers.map { it.index })
        assertEquals(listOf(true, true), markers.map { it.isDraggable })
    }

    @Test
    fun `the marker of the device's location can't be dragged in current position mode`() {
        givenLocation(LONDON)

        editor.onMapClick(POINT_A, location)

        assertEquals(listOf(0, 1), markers.map { it.index })
        assertEquals(listOf(false, true), markers.map { it.isDraggable })
    }

    @Test
    fun `a finished path marks its ends with a pin and the points in between with a dot`() {
        givenThreePointsDrawn()

        assertEquals(listOf(0, 1, 2), markers.map { it.index })
        assertEquals(
            listOf(MarkerData.Icon.PIN, MarkerData.Icon.DOT, MarkerData.Icon.PIN),
            markers.map { it.icon }
        )
    }

    // Searches

    @Test
    fun `a search appends its place as the first point and moves the camera in any position mode`() {
        givenAnyPositionMode()

        val result = editor.onPositionByNameResolved(POINT_A, location)

        assertEquals(FinishResult.FINISHED, result)
        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(CameraUpdate.MoveTo(POINT_A.toUiModel()), mapState.cameraUpdate)
    }

    @Test
    fun `a search without a location in current position mode only moves the camera`() {
        val result = editor.onPositionByNameResolved(POINT_A, location)

        assertEquals(FinishResult.NEEDS_LOCATION, result)
        assertEquals(CameraUpdate.MoveTo(POINT_A.toUiModel()), mapState.cameraUpdate)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `a search draws the distance from the location in current position mode`() {
        givenLocation(LONDON)

        val result = editor.onPositionByNameResolved(POINT_A, location)

        assertEquals(FinishResult.FINISHED, result)
        assertEquals(listOf(LONDON, POINT_A), drawnPath)
    }

    @Test
    fun `a search after the first point finishes the path in any position mode`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        val result = editor.onPositionByNameResolved(POINT_B, location)

        assertEquals(FinishResult.FINISHED, result)
        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
    }

    // Long presses

    @Test
    fun `a long press draws the distance from the tapped point in any position mode`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        val result = editor.finishPath(POINT_B, location)

        assertEquals(FinishResult.FINISHED, result)
        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
        assertEquals(
            listOf(
                MarkerData(POINT_A.toUiModel(), 0),
                MarkerData(POINT_B.toUiModel(), 1, MarkerData.InfoWindow.Visible("111.19 km")),
            ),
            markers
        )
        assertEquals(storedPath, editor.state.value.triggerElevationUpdate)
    }

    @Test
    fun `a long press draws the distance from the current location in current position mode`() {
        givenLocation(POINT_A)

        editor.finishPath(POINT_B, location)

        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
        assertEquals(listOf(MarkerData(POINT_B.toUiModel(), 1, MarkerData.InfoWindow.Visible("111.19 km"))), markers)
    }

    @Test
    fun `a long press needs a first point in any position mode`() {
        givenAnyPositionMode()

        val result = editor.finishPath(POINT_A, location)

        assertEquals(FinishResult.NEEDS_FIRST_POINT, result)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `a long press needs a location in current position mode`() {
        val result = editor.finishPath(POINT_A, location)

        assertEquals(FinishResult.NEEDS_LOCATION, result)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `a long press writes the distance in the unit system of the setting`() {
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.IMPERIAL)
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        editor.finishPath(POINT_B, location)

        assertEquals(
            MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath, UnitSystem.IMPERIAL)),
            markers.last().infoWindow
        )
    }

    @Test
    fun `a long press moves the camera as the setting says`() {
        whenever(settingsRepository.getCameraAnimation()).thenReturn(CameraAnimation.Animate.Centre)
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        editor.finishPath(POINT_B, location)

        assertNotNull(mapState.cameraUpdate)
    }

    // Stored distances

    @Test
    fun `a stored distance replaces the drawing and fills the elevation`() {
        givenDistanceDrawn()

        editor.showStoredPath(listOf(POINT_B, POINT_C), "Home")

        assertEquals(listOf(POINT_B, POINT_C), storedPath)
        assertEquals(listOf(POINT_B, POINT_C), drawnPath)
        assertEquals(storedPath, editor.state.value.triggerElevationUpdate)
        assertEquals(PolylineData.LineColor.YELLOW, mapState.polylines.first().color)
    }

    // Undo

    @Test
    fun `undo removes the last tapped point`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        editor.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(1, markers.size)
    }

    @Test
    fun `undo after a long press reopens the path without its distance`() {
        givenDistanceDrawn()

        editor.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(MarkerData.InfoWindow.None), markers.map(MarkerData::infoWindow))
        assertEquals(emptyList<Coordinates>(), editor.state.value.triggerElevationUpdate)
    }

    @Test
    fun `a tap after undo adds to the reopened path`() {
        givenDistanceDrawn()
        editor.onUndoClick()

        editor.onMapClick(POINT_C, location)

        assertEquals(listOf(POINT_A, POINT_C), storedPath)
    }

    @Test
    fun `a long press after undo finishes the reopened path`() {
        givenDistanceDrawn()
        editor.onUndoClick()

        editor.finishPath(POINT_C, location)

        assertEquals(listOf(POINT_A, POINT_C), drawnPath)
    }

    @Test
    fun `undoing the last point clears the map in any position mode`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        editor.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertEquals(0, markers.size)
    }

    @Test
    fun `undo removes a searched starting point in any position mode`() {
        givenAnyPositionMode()
        editor.onPositionByNameResolved(POINT_A, location)

        editor.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `undo keeps the location as the start in current position mode`() {
        givenLocation(LONDON)
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        editor.onUndoClick()

        assertEquals(listOf(LONDON, POINT_A), storedPath)
        assertEquals(2, markers.size)
    }

    @Test
    fun `undoing the only point after a long press clears the map in current position mode`() {
        givenLocation(LONDON)
        editor.finishPath(POINT_A, location)

        editor.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertEquals(0, markers.size)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `undoing a searched place clears the map in current position mode`() {
        givenLocation(LONDON)
        editor.onPositionByNameResolved(POINT_A, location)

        editor.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `undo treats every point of a loaded distance as the user's`() {
        givenLocation(LONDON)
        editor.finishPath(POINT_C, location)
        editor.showStoredPath(listOf(POINT_A, POINT_B), "Home")

        editor.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `undo on a loaded distance leaves the stored distance whole`() {
        val stored = listOf(POINT_A, POINT_B)
        editor.showStoredPath(stored, "Home")
        editor.onUndoClick()

        editor.showStoredPath(stored, "Home")

        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
    }

    @Test
    fun `undo after a point was moved removes the last point and keeps the moved one`() {
        givenThreePointsDrawn()
        editor.onMarkerDragEnd(1, MOVED)

        editor.onUndoClick()

        assertEquals(listOf(POINT_A, MOVED), storedPath)
    }

    // Reset

    @Test
    fun `reset forgets the path and clears the map and the elevation`() {
        givenDistanceDrawn()

        editor.reset()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertTrue(markers.isEmpty())
        assertTrue(mapState.polylines.isEmpty())
        assertTrue(mapState.clearMap)
        // An empty profile is what hides the chart
        assertEquals(emptyList<Coordinates>(), editor.state.value.triggerElevationUpdate)
    }

    @Test
    fun `a tap after a reset starts a new path`() {
        givenDistanceDrawn()
        editor.reset()

        editor.onMapClick(POINT_C, location)

        assertEquals(listOf(POINT_C), storedPath)
    }

    // Moving points

    @Test
    fun `dropping an intermediate marker moves its point and measures the distance again`() {
        givenThreePointsDrawn()

        editor.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED, POINT_C), storedPath)
        assertEquals(storedPath, drawnPath)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
        assertEquals(storedPath, editor.state.value.triggerElevationUpdate)
    }

    @Test
    fun `dropping the last marker moves the last point of a drawn distance`() {
        givenDistanceDrawn()

        editor.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED), storedPath)
        assertEquals(storedPath, drawnPath)
        assertEquals(MovedUiModel, markers.last().position)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
    }

    @Test
    fun `dropping the first marker moves the first point of a drawn distance in any position mode`() {
        givenDistanceDrawn()

        editor.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_B), storedPath)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `dropping a marker keeps the camera where it is`() {
        whenever(settingsRepository.getCameraAnimation()).thenReturn(CameraAnimation.Animate.Centre)
        givenDistanceDrawn()
        assertNotNull(mapState.cameraUpdate)

        editor.onMarkerDragEnd(1, MOVED)

        assertNull(mapState.cameraUpdate)
    }

    @Test
    fun `dropping a marker only redraws the markers while the user is still placing points`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)
        val elevationBefore = editor.state.value.triggerElevationUpdate

        editor.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_B), storedPath)
        assertEquals(listOf(MovedUiModel, POINT_B.toUiModel()), markers.map { it.position })
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(elevationBefore, editor.state.value.triggerElevationUpdate)
        // The next tap goes on with the same path
        editor.onMapClick(POINT_C, location)
        assertEquals(listOf(MOVED, POINT_B, POINT_C), storedPath)
    }

    @Test
    fun `dropping a marker turns a distance loaded from the database into a manual one`() {
        editor.showStoredPath(listOf(POINT_B, POINT_C), "Home")

        editor.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_C), storedPath)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
        assertTrue(mapState.polylines.all { it.color == PolylineData.LineColor.GREEN })
    }

    @Test
    fun `a loaded distance keeps its first marker after a point is moved`() {
        editor.showStoredPath(listOf(POINT_B, POINT_C), "Home")

        editor.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(0, 1), markers.map { it.index })
        assertEquals(listOf(POINT_B, MOVED), storedPath)
    }

    @Test
    fun `dropping a marker moves a point that the user placed in current position mode`() {
        givenLocation(LONDON)
        editor.onMapClick(POINT_A, location)
        editor.finishPath(POINT_B, location)

        editor.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(LONDON, MOVED, POINT_B), storedPath)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `the device's location stays where it is in current position mode`() {
        givenLocation(LONDON)
        editor.onMapClick(POINT_A, location)
        editor.finishPath(POINT_B, location)
        val before = mapState

        val moved = editor.onMarkerDragEnd(0, MOVED)
        editor.onMarkerDrag(0, MOVED)

        assertFalse(moved)
        assertEquals(listOf(LONDON, POINT_A, POINT_B), storedPath)
        assertEquals(before, mapState)
    }

    @Test
    fun `a marker for a point that is not there is ignored`() {
        givenDistanceDrawn()
        val before = mapState

        val movedAfter = editor.onMarkerDragEnd(2, MOVED)
        val movedBefore = editor.onMarkerDragEnd(-1, MOVED)

        assertFalse(movedAfter)
        assertFalse(movedBefore)
        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(before, mapState)
    }

    @Test
    fun `dropping a marker does nothing when there are no points`() {
        val moved = editor.onMarkerDragEnd(0, MOVED)

        assertFalse(moved)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `dragging a marker moves only the lines while the finger is down`() {
        givenDistanceDrawn()
        val markersBefore = markers
        val elevationBefore = editor.state.value.triggerElevationUpdate

        editor.onMarkerDrag(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED), drawnPath)
        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(markersBefore, markers)
        assertEquals(elevationBefore, editor.state.value.triggerElevationUpdate)
    }

    @Test
    fun `dragging a marker draws no lines while the user is still placing points`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        editor.onMarkerDrag(1, MOVED)

        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(POINT_A, POINT_B), storedPath)
    }

    @Test
    fun `dragging the marker of a point that is not there is ignored`() {
        givenDistanceDrawn()
        val before = mapState

        editor.onMarkerDrag(5, MOVED)

        assertEquals(before, mapState)
    }

    // Closing a shape

    @Test
    fun `closing the path draws the shape with its area and perimeter and leaves the camera and the points`() {
        givenShapeLabels()
        givenTriangleDrawn()
        val camera = mapState.cameraUpdate

        editor.onCloseShapeClick()

        assertEquals(TRIANGLE, storedPath)
        assertEquals(TRIANGLE, polygonPoints)
        assertEquals(PolylineData.LineColor.GREEN, mapState.polygon?.color)
        assertEquals(
            MarkerData.InfoWindow.Visible(title = areaLabelOf(TRIANGLE), snippet = perimeterLabelOf(TRIANGLE)),
            markers.last().infoWindow
        )
        assertEquals(camera, mapState.cameraUpdate)
    }

    @Test
    fun `closing the path does nothing with fewer than three points`() {
        givenDistanceDrawn()
        val before = mapState

        editor.onCloseShapeClick()

        assertNull(mapState.polygon)
        assertEquals(before, mapState)
    }

    @Test
    fun `closing the path draws the lines too when the points are still being placed`() {
        givenShapeLabels()
        givenAnyPositionMode()
        TRIANGLE.forEach { editor.onMapClick(it, location) }
        assertEquals(emptyList<Coordinates>(), drawnPath)

        editor.onCloseShapeClick()

        assertEquals(TRIANGLE, drawnPath)
        assertNotNull(mapState.polygon)
    }

    @Test
    fun `undoing a closed shape opens it again and keeps all its points`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()

        editor.onUndoClick()

        assertEquals(TRIANGLE, storedPath)
        assertEquals(TRIANGLE, drawnPath)
        assertNull(mapState.polygon)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(TRIANGLE)), markers.last().infoWindow)
    }

    @Test
    fun `undo after reopening a shape removes the last point`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()
        editor.onUndoClick()

        editor.onUndoClick()

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
    }

    @Test
    fun `a long press on a closed shape adds a point and opens it`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()

        editor.finishPath(POINT_C, location)

        assertEquals(TRIANGLE + POINT_C, storedPath)
        assertNull(mapState.polygon)
    }

    @Test
    fun `a tap after closing a shape starts a new path`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()

        editor.onMapClick(POINT_C, location)

        assertEquals(listOf(POINT_C), storedPath)
        assertNull(mapState.polygon)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `the shape follows a dragged corner and stays closed once it is dropped`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()
        val moved = listOf(POINT_A, POINT_B, MOVED)

        editor.onMarkerDrag(2, MOVED)
        assertEquals(moved, polygonPoints)

        editor.onMarkerDragEnd(2, MOVED)

        assertEquals(moved, storedPath)
        assertEquals(moved, polygonPoints)
        assertEquals(
            MarkerData.InfoWindow.Visible(title = areaLabelOf(moved), snippet = perimeterLabelOf(moved)),
            markers.last().infoWindow
        )
    }

    @Test
    fun `a corner dragged while the shape is open does not close it`() {
        givenTriangleDrawn()

        editor.onMarkerDrag(2, MOVED)

        assertNull(mapState.polygon)
    }

    @Test
    fun `closing a stored distance makes it a manual one`() {
        givenShapeLabels()
        editor.showStoredPath(listOf(POINT_A, POINT_B, APEX), "Home")

        editor.onCloseShapeClick()

        assertEquals(PolylineData.LineColor.GREEN, mapState.polygon?.color)
        assertEquals(PolylineData.LineColor.GREEN, mapState.polylines.first().color)
    }

    @Test
    fun `a stored distance replaces a closed shape and is open`() {
        givenShapeLabels()
        givenTriangleDrawn()
        editor.onCloseShapeClick()

        editor.showStoredPath(listOf(POINT_B, POINT_C, Coordinates(1.0, 2.0)), "Home")

        assertNull(mapState.polygon)
    }

    // Projecting a point

    @Test
    fun `the dialog to project a point asks for kilometres in the metric system`() {
        editor.onProjectPointClick()

        assertEquals(ProjectPointDialogUiModel("km"), editor.state.value.projectPointDialog)
    }

    @Test
    fun `the dialog to project a point asks for miles in the imperial system`() {
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.IMPERIAL)

        editor.onProjectPointClick()

        assertEquals(ProjectPointDialogUiModel("mi"), editor.state.value.projectPointDialog)
    }

    @Test
    fun `dismissing the dialog to project a point closes it`() {
        editor.onProjectPointClick()

        editor.onProjectPointDismiss()

        assertNull(editor.state.value.projectPointDialog)
    }

    @Test
    fun `projecting a point draws the distance to it from the last placed point`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        // A degree of arc along the equator, in kilometres
        val projected = editor.projectPoint(111.194927, 90.0, location)

        assertTrue(projected)
        assertEquals(2, storedPath.size)
        assertEquals(POINT_A, storedPath.first())
        assertEquals(0.0, storedPath.last().latitude, 1e-6)
        assertEquals(1.0, storedPath.last().longitude, 1e-6)
        assertEquals(storedPath, drawnPath)
        assertEquals(
            MarkerData(storedPath.last().toUiModel(), 1, MarkerData.InfoWindow.Visible("111.19 km")),
            markers.last()
        )
    }

    @Test
    fun `projecting a point takes miles in the imperial system`() {
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.IMPERIAL)
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)

        editor.projectPoint(3.0, 0.0, location)

        val destination = storedPath.last()
        assertEquals(
            3 * 1609.344,
            DistanceCalculator().calculateDistance(0.0, 0.0, destination.latitude, destination.longitude),
            1e-3
        )
        assertEquals(0.0, destination.longitude, 1e-6)
        assertEquals("3.00 mi", (markers.last().infoWindow as MarkerData.InfoWindow.Visible).title)
    }

    @Test
    fun `projecting a point closes the dialog`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onProjectPointClick()

        editor.projectPoint(5.0, 45.0, location)

        assertNull(editor.state.value.projectPointDialog)
    }

    @Test
    fun `projecting a point starts from the device's location when the path is empty in current position mode`() {
        givenLocation(LONDON)

        val projected = editor.projectPoint(3.0, 45.0, location)

        assertTrue(projected)
        assertEquals(2, storedPath.size)
        assertEquals(LONDON, storedPath.first())
        val destination = storedPath.last()
        assertEquals(
            3000.0,
            DistanceCalculator().calculateDistance(
                LONDON.latitude,
                LONDON.longitude,
                destination.latitude,
                destination.longitude
            ),
            1e-3
        )
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `projecting a point in current position mode goes on from the last placed point`() {
        givenLocation(POINT_A)
        editor.onMapClick(POINT_B, location)

        editor.projectPoint(111.194927, 90.0, location)

        assertEquals(3, storedPath.size)
        assertEquals(listOf(POINT_A, POINT_B), storedPath.take(2))
        assertEquals(2.0, storedPath.last().longitude, 1e-6)
    }

    @Test
    fun `projecting a point extends a distance that is already drawn from its last point`() {
        givenDistanceDrawn()

        editor.projectPoint(111.194927, 90.0, location)

        assertEquals(3, storedPath.size)
        assertEquals(listOf(POINT_A, POINT_B), storedPath.take(2))
        assertEquals(2.0, storedPath.last().longitude, 1e-6)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `projecting a point can finish a path that has several tapped points`() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)

        editor.projectPoint(111.194927, 90.0, location)

        assertEquals(3, storedPath.size)
        assertEquals(storedPath, drawnPath)
        // The next tap starts a new path, as after a long press
        editor.onMapClick(POINT_C, location)
        assertEquals(listOf(POINT_C), storedPath)
    }

    @Test
    fun `projecting a point does nothing without a point to start from in any position mode`() {
        givenAnyPositionMode()
        editor.onProjectPointClick()

        val projected = editor.projectPoint(5.0, 45.0, location)

        assertFalse(projected)
        assertEquals(emptyList<Coordinates>(), storedPath)
        assertNull(editor.state.value.projectPointDialog)
    }

    @Test
    fun `projecting a point does nothing without a location in current position mode`() {
        val projected = editor.projectPoint(5.0, 45.0, location)

        assertFalse(projected)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    // What the screen handles

    @Test
    fun `the camera moves where it is told until the screen handles it`() {
        editor.updateCamera(CameraUpdate.ZoomTo(LONDON.toUiModel()))
        assertEquals(CameraUpdate.ZoomTo(LONDON.toUiModel()), mapState.cameraUpdate)

        editor.onCameraUpdateHandled()

        assertNull(mapState.cameraUpdate)
    }

    @Test
    fun `the map is cleared until the screen handles it`() {
        givenDistanceDrawn()
        editor.reset()
        assertTrue(mapState.clearMap)

        editor.onMapClearHandled()

        assertFalse(mapState.clearMap)
    }

    @Test
    fun `the elevation is measured until the screen handles it`() {
        givenDistanceDrawn()
        assertNotNull(editor.state.value.triggerElevationUpdate)

        editor.onElevationUpdateHandled()

        assertNull(editor.state.value.triggerElevationUpdate)
    }

    private fun givenAnyPositionMode() {
        distanceModeRepository.setDistanceMode(DistanceMode.FROM_ANY_POINT)
    }

    // The device's location is known, and the mode is the default one, which is measuring from it
    private fun givenLocation(coordinates: Coordinates) {
        location = coordinates
    }

    // Draws POINT_A to POINT_B in any position mode
    private fun givenDistanceDrawn() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.finishPath(POINT_B, location)
    }

    // Draws POINT_A, POINT_B and POINT_C in any position mode
    private fun givenThreePointsDrawn() {
        givenAnyPositionMode()
        editor.onMapClick(POINT_A, location)
        editor.onMapClick(POINT_B, location)
        editor.finishPath(POINT_C, location)
    }

    // Draws a triangle with two taps and a long press in any position mode, which is a path that can be closed
    private fun givenTriangleDrawn() {
        givenAnyPositionMode()
        editor.onMapClick(TRIANGLE[0], location)
        editor.onMapClick(TRIANGLE[1], location)
        editor.finishPath(TRIANGLE[2], location)
    }

    // The labels that tell the area and the perimeter, which the resources would write in the user's language
    private fun givenShapeLabels() {
        whenever(resourceProvider.get(eq(R.string.map_shape_area), anyVararg()))
            .thenAnswer { "Area: ${it.getArgument<Any>(1)}" }
        whenever(resourceProvider.get(eq(R.string.map_shape_perimeter), anyVararg()))
            .thenAnswer { "Perimeter: ${it.getArgument<Any>(1)}" }
    }

    private fun areaLabelOf(shape: List<Coordinates>) =
        "Area: " + UnitFormatter(UnitConverter()).formatArea(DistanceCalculator().calculateArea(shape), UnitSystem.METRIC)

    private fun perimeterLabelOf(shape: List<Coordinates>) =
        "Perimeter: " + UnitFormatter(UnitConverter())
            .formatDistance(DistanceCalculator().calculatePerimeter(shape), UnitSystem.METRIC)

    // The label that the map shows for a path, in the metric system unless told otherwise
    private fun distanceLabelOf(path: List<Coordinates>, unitSystem: UnitSystem = UnitSystem.METRIC) =
        UnitFormatter(UnitConverter()).formatDistance(DistanceCalculator().calculateTotalDistance(path), unitSystem)

    private companion object {

        // One degree apart on the equator, so 111.19 km from one to the next
        val POINT_A = Coordinates(0.0, 0.0)
        val POINT_B = Coordinates(0.0, 1.0)
        val POINT_C = Coordinates(0.0, 2.0)

        // Not in a line, so that they enclose some area
        val APEX = Coordinates(1.0, 0.5)
        val TRIANGLE = listOf(POINT_A, POINT_B, APEX)
        val LONDON = Coordinates(51.5074, -0.1278)

        // A degree north of POINT_B, where a point is dropped after it was dragged
        val MOVED = Coordinates(1.0, 1.0)
        val MovedUiModel = MOVED.toUiModel()
    }
}
