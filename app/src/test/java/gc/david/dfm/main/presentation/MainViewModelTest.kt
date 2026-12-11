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

import android.content.Context
import android.content.res.Resources
import gc.david.dfm.BuildConfigProvider
import gc.david.dfm.R
import gc.david.dfm.core.coordinates.data.BaseCoordinatesRepository
import gc.david.dfm.core.coordinates.data.CoordinatesMemoryDataSource
import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.distances.domain.GetDistancesUseCase
import gc.david.dfm.core.distances.domain.GetPositionListUseCase
import gc.david.dfm.core.distances.domain.model.Distance
import gc.david.dfm.core.distances.domain.model.Position
import gc.david.dfm.core.distances.domain.model.PositionListResult
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.settings.domain.model.CameraAnimation
import gc.david.dfm.core.units.domain.UnitConverter
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.distance.data.BaseDistanceModeRepository
import gc.david.dfm.distance.domain.model.DistanceMode
import gc.david.dfm.location.domain.LocationRepository
import gc.david.dfm.location.domain.PermissionChecker
import gc.david.dfm.main.domain.GetStoredDistancesUseCase
import gc.david.dfm.main.domain.model.StoredDistances
import gc.david.dfm.main.presentation.location.LocationTracker
import gc.david.dfm.main.presentation.mapper.LoadDistancesMapper
import gc.david.dfm.main.presentation.mapper.MapLabelsMapper
import gc.david.dfm.main.presentation.mapper.MapStateMapper
import gc.david.dfm.main.presentation.mapper.toUiModel
import gc.david.dfm.main.presentation.model.CameraUpdate
import gc.david.dfm.main.presentation.model.DistanceSelectionUiModel
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.PolylineData
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel
import gc.david.dfm.onboarding.data.BaseHintRepository
import gc.david.dfm.onboarding.data.HintDiskDataSource
import gc.david.dfm.onboarding.domain.MapHintProcessor
import gc.david.dfm.onboarding.domain.model.MapHint
import gc.david.dfm.support.android.domain.ConnectionManager
import gc.david.dfm.support.android.presentation.ResourceProvider
import gc.david.dfm.support.test.CoroutineExtension
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.anyVararg
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @JvmField
    @RegisterExtension
    val coroutineExtension = CoroutineExtension()

    private val getDistancesUseCase = mock<GetDistancesUseCase>()
    private val getStoredDistancesUseCase = mock<GetStoredDistancesUseCase>()
    private val getPositionListUseCase = mock<GetPositionListUseCase>()
    private val connectionManager = mock<ConnectionManager>()
    private val resourceProvider = mock<ResourceProvider>()
    private val settingsRepository = mock<SettingsRepository>()
    private val distanceModeRepository = BaseDistanceModeRepository()
    private val locationRepository = mock<LocationRepository>()
    private val locations = MutableSharedFlow<Coordinates>(extraBufferCapacity = 1)
    private val permissionChecker = mock<PermissionChecker>()
    private val coordinatesRepository = BaseCoordinatesRepository(CoordinatesMemoryDataSource())
    private val hintRepository = BaseHintRepository(mock<HintDiskDataSource>())
    private val buildConfigProvider = mock<BuildConfigProvider>()
    private val context = mock<Context>()
    private val resources = mock<Resources>()
    private val loadDistancesMapper = mock<LoadDistancesMapper>()
    private val defaultLocale = Locale.getDefault()

    // The points of the path, which the repository keeps between calls
    private val storedPath get() = coordinatesRepository.observeDistance().value

    // The path as the map draws it
    private val drawnPath
        get() = viewModel.uiState.value.mapState.polylines.let { lines ->
            lines.take(1).map(PolylineData::start) + lines.map(PolylineData::end)
        }.map { Coordinates(it.latitude, it.longitude) }
    private val markers get() = viewModel.uiState.value.mapState.markers

    private lateinit var viewModel: MainViewModel

    @BeforeEach
    fun setup() {
        // The label's separators follow the locale
        Locale.setDefault(Locale.US)
        whenever(getDistancesUseCase()).thenReturn(flowOf(emptyList()))
        whenever(locationRepository.observeLocation()).thenReturn(locations)
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.METRIC)
        whenever(settingsRepository.getCameraAnimation()).thenReturn(CameraAnimation.None)
        whenever(context.resources).thenReturn(resources)

        viewModel = createViewModel()
    }

    @AfterEach
    fun tearDown() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `a new view model drops the points left by the previous one`() {
        givenDistanceDrawn()

        viewModel = createViewModel()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertEquals(emptyList<MarkerData>(), markers)
    }

    @Test
    fun `a long press on a reopened map asks for a starting point in any position mode`() {
        val message = "Start point needed"
        whenever(resourceProvider.get(R.string.toast_first_point_needed)).thenReturn(message)
        givenDistanceDrawn()
        viewModel = createViewModel()

        viewModel.onMapLongClick(POINT_C)

        assertEquals(message, viewModel.uiState.value.errorMessage)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `does not read stored distances before onStart`() {
        verify(getDistancesUseCase, never()).invoke()
    }

    @Test
    fun `onStart shows the load menu item once distances are stored`() {
        val storedDistances = MutableStateFlow(emptyList<Distance>())
        whenever(getDistancesUseCase()).thenReturn(storedDistances)
        viewModel.onStart()

        storedDistances.value = listOf(Distance(1L, "Home", "3.2 km", java.util.Date(0)))

        assertTrue(viewModel.uiState.value.sideNavigationState.showLoadMenuItem)
    }

    @Test
    fun `onStart hides the load menu item when the stored distances can't be read`() = runTest {
        whenever(getDistancesUseCase()).thenReturn(flow { throw IllegalStateException("Room cannot open the database") })

        viewModel.onStart()

        assertFalse(viewModel.uiState.value.sideNavigationState.showLoadMenuItem)
    }

    @Test
    fun `onStart reads stored distances only once`() {
        viewModel.onStart()
        viewModel.onStart()

        verify(getDistancesUseCase).invoke()
    }

    @Test
    fun `initial state has no connection issue`() {
        assertFalse(viewModel.uiState.value.showConnectionIssue)
    }

    @Test
    fun `initial state does not show debug options`() {
        assertFalse(viewModel.uiState.value.sideNavigationState.showDebugOptions)
    }

    @Test
    fun `initial state does not show location permission snackbar`() {
        assertFalse(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onStart shows connection issue when offline`() {
        whenever(connectionManager.isOnline()).thenReturn(false)
        whenever(buildConfigProvider.isReleaseBuild()).thenReturn(false)

        viewModel.onStart()

        assertTrue(viewModel.uiState.value.showConnectionIssue)
        assertTrue(viewModel.uiState.value.sideNavigationState.showDebugOptions)
    }

    @Test
    fun `onStart shows the connection issue only once when the screen is recreated`() {
        whenever(connectionManager.isOnline()).thenReturn(false)
        viewModel.onStart()
        viewModel.onConnectionIssueShown()

        viewModel.onStart()

        assertFalse(viewModel.uiState.value.showConnectionIssue)
    }

    @Test
    fun `onStart does not show connection issue when online`() {
        whenever(connectionManager.isOnline()).thenReturn(true)
        whenever(buildConfigProvider.isReleaseBuild()).thenReturn(true)

        viewModel.onStart()

        assertFalse(viewModel.uiState.value.showConnectionIssue)
        assertFalse(viewModel.uiState.value.sideNavigationState.showDebugOptions)
    }

    @Test
    fun `onLoadDistancesClick updates selectFromDistancesLoaded with mapped distance list`() = runTest {
        val storedDistances = StoredDistances(
            distances = listOf(Distance(1L, "Home", "3.2 km", Date(0))),
            rateRequest = StoredDistances.RateRequest.NotAvailable
        )
        val expected = persistentListOf<DistanceSelectionUiModel>(
            DistanceSelectionUiModel.Distance(
                id = 1L,
                name = "Home",
                distance = "3.2 km",
                date = "2026-01-01"
            )
        )
        whenever(getStoredDistancesUseCase()).thenReturn(flowOf(storedDistances))
        whenever(loadDistancesMapper.map(storedDistances)).thenReturn(expected)

        viewModel.onLoadDistancesClick()

        assertEquals(expected, viewModel.uiState.value.selectFromDistancesLoaded)
    }

    @Test
    fun `onDistanceToShowSelected replaces the drawn distance with the stored one`() = runTest {
        givenDistanceDrawn()
        val positions = listOf(Position(0.0, 1.0), Position(0.0, 2.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))

        viewModel.onDistanceToShowSelected(1L, "Home")

        assertEquals(listOf(POINT_B, POINT_C), storedPath)
        assertEquals(listOf(POINT_B, POINT_C), drawnPath)
        assertEquals(MarkerData.InfoWindow.Visible(title = "Home", snippet = "111.19 km"), markers.last().infoWindow)
        assertEquals(listOf(POINT_B, POINT_C), viewModel.uiState.value.triggerElevationUpdate)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "  "])
    fun `onDistanceToShowSelected shows only the distance when the stored one has no name`(name: String) = runTest {
        val positions = listOf(Position(0.0, 0.0), Position(0.0, 1.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))

        viewModel.onDistanceToShowSelected(1L, name)

        assertEquals(MarkerData.InfoWindow.Visible("111.19 km"), markers.last().infoWindow)
    }

    @Test
    fun `onDistanceToShowSelected keeps the map when the distance has no positions`() = runTest {
        givenDistanceDrawn()
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.NotFound)
        val mapState = viewModel.uiState.value.mapState

        viewModel.onDistanceToShowSelected(1L, "Home")

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `onDistanceToShowSelected keeps the map when loading the positions fails`() = runTest {
        givenDistanceDrawn()
        whenever(getPositionListUseCase(1L)).thenAnswer { throw IllegalStateException("Database error") }
        val mapState = viewModel.uiState.value.mapState

        viewModel.onDistanceToShowSelected(1L, "Home")

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `onDistanceFromCurrentPositionSet updates distance mode`() {
        givenDistanceDrawn()

        viewModel.onDistanceFromCurrentPositionSet()

        assertEquals(DistanceMode.FROM_CURRENT_POINT, distanceModeRepository.getDistanceMode())
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onDistanceFromCurrentPositionSet shows permission snackbar when permission not granted`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(false)

        viewModel.onDistanceFromCurrentPositionSet()

        assertTrue(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onDistanceFromCurrentPositionSet does not show permission snackbar when permission granted`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)

        viewModel.onDistanceFromCurrentPositionSet()

        assertFalse(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onStart asks for location permission in current position mode without permission`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(false)

        viewModel.onStart()

        assertTrue(viewModel.uiState.value.requestLocationPermission)
    }

    @Test
    fun `onStart asks for location permission only once`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(false)
        viewModel.onStart()
        viewModel.onLocationPermissionRequestHandled()

        viewModel.onStart()

        assertFalse(viewModel.uiState.value.requestLocationPermission)
    }

    @Test
    fun `onLocationPermissionDenied switches to any position mode`() {
        viewModel.onLocationPermissionDenied(permanently = false)

        assertEquals(DistanceMode.FROM_ANY_POINT, distanceModeRepository.getDistanceMode())
        assertEquals(DistanceMode.FROM_ANY_POINT, viewModel.uiState.value.distanceMode)
        assertFalse(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onLocationPermissionDenied permanently points the user to settings`() {
        viewModel.onLocationPermissionDenied(permanently = true)

        assertEquals(DistanceMode.FROM_ANY_POINT, distanceModeRepository.getDistanceMode())
        assertTrue(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onLocationPermissionChanged exposes a grant`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)

        viewModel.onLocationPermissionChanged()

        assertTrue(viewModel.uiState.value.isLocationPermissionGranted)
    }

    @Test
    fun `onLocationPermissionChanged exposes a revocation`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true, false)
        viewModel.onLocationPermissionChanged()

        viewModel.onLocationPermissionChanged()

        assertFalse(viewModel.uiState.value.isLocationPermissionGranted)
    }

    @Test
    fun `onDistanceFromAnyPositionSet updates distance mode`() {
        givenDistanceDrawn()

        viewModel.onDistanceFromAnyPositionSet()

        assertEquals(DistanceMode.FROM_ANY_POINT, distanceModeRepository.getDistanceMode())
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `hides the my location button without location access`() {

        assertFalse(viewModel.buttons.value.showMyLocation)
    }

    @Test
    fun `hides the my location button until the first location arrives`() = runTest {

        givenLocationTracked()

        assertFalse(viewModel.buttons.value.showMyLocation)
    }

    @Test
    fun `shows the my location button once a location arrives`() = runTest {
        givenLocationTracked()

        locations.emit(LONDON)

        assertTrue(viewModel.buttons.value.showMyLocation)
    }

    @Test
    fun `hides the my location button when location access is revoked`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(false)

        viewModel.onLocationPermissionChanged()

        assertFalse(viewModel.buttons.value.showMyLocation)
    }

    @Test
    fun `onMyLocationButtonClick does nothing without a location`() {

        viewModel.onMyLocationButtonClick()

        assertNull(viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `trackLocation does not observe location without permission`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.trackLocation() }

        verify(locationRepository, never()).observeLocation()
    }

    @Test
    fun `trackLocation zooms to the first location once location is granted`() = runTest {
        givenLocationTracked()

        locations.emit(LONDON)

        assertEquals(CameraUpdate.ZoomTo(LONDON.toUiModel()), viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `onMyLocationButtonClick moves to the current location`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onCameraUpdateHandled()

        viewModel.onMyLocationButtonClick()

        assertEquals(CameraUpdate.MoveTo(LONDON.toUiModel()), viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `onMapClick appends coordinates to repository in any position mode`() {
        val coordinates = Coordinates(40.7128, -74.0060)
        viewModel.onDistanceFromAnyPositionSet()

        viewModel.onMapClick(coordinates)

        assertEquals(listOf(coordinates), storedPath)
    }

    @Test
    fun `onMapClick does nothing without a location when mode is current position`() {
        val coordinates = Coordinates(40.7128, -74.0060)

        viewModel.onMapClick(coordinates)

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onPositionByNameResolved appends first point and moves camera in any position mode`() {
        val coordinates = Coordinates(40.0, -3.0)
        viewModel.onDistanceFromAnyPositionSet()

        viewModel.onPositionByNameResolved(coordinates)

        assertEquals(listOf(coordinates), storedPath)
        assertEquals(CameraUpdate.MoveTo(coordinates.toUiModel()), viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `a tap after a search keeps the searched place as the start in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onPositionByNameResolved(POINT_A)

        viewModel.onMapClick(POINT_B)

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(listOf(MarkerData(POINT_A.toUiModel(), 0), MarkerData(POINT_B.toUiModel(), 1)), markers)
    }

    @Test
    fun `onMapLongClick with empty coordinates in any position mode shows missing start point error`() {
        viewModel.onDistanceFromAnyPositionSet()
        val message = "Start point needed"
        whenever(resourceProvider.get(R.string.toast_first_point_needed)).thenReturn(message)

        viewModel.onMapLongClick(Coordinates(40.0, -3.0))

        assertEquals(message, viewModel.uiState.value.errorMessage)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onMapLongClick without a location in current-position mode does nothing`() {
        viewModel.onMapLongClick(Coordinates(40.0, -3.0))

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onAddressSearch records query when current location is available`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)

        viewModel.onAddressSearch("London")

        assertEquals("London", viewModel.uiState.value.searchAddress)
    }

    @Test
    fun `onAddressSearch records query without a current location`() {
        viewModel.onAddressSearch("Madrid")

        assertEquals("Madrid", viewModel.uiState.value.searchAddress)
    }

    @Test
    fun `onPositionByNameResolved without a location in current-position mode moves camera only`() {
        val coordinates = Coordinates(40.4168, -3.7038)

        viewModel.onPositionByNameResolved(coordinates)

        assertEquals(CameraUpdate.MoveTo(coordinates.toUiModel()), viewModel.uiState.value.mapState.cameraUpdate)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `a long press draws the distance from the tapped point in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)

        viewModel.onMapLongClick(POINT_B)

        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
        assertEquals(
            listOf(
                MarkerData(POINT_A.toUiModel(), 0),
                MarkerData(POINT_B.toUiModel(), 1, MarkerData.InfoWindow.Visible("111.19 km")),
            ),
            markers
        )
    }

    @Test
    fun `a long press draws the distance from the current location in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(POINT_A)

        viewModel.onMapLongClick(POINT_B)

        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
        assertEquals(listOf(MarkerData(POINT_B.toUiModel(), 1, MarkerData.InfoWindow.Visible("111.19 km"))), markers)
    }

    @Test
    fun `taps add points that a long press joins into one path`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onMapLongClick(POINT_C)

        assertEquals(listOf(POINT_A, POINT_B, POINT_C), drawnPath)
        assertEquals(MarkerData.InfoWindow.Visible("222.39 km"), markers.last().infoWindow)
    }

    @Test
    fun `a tap after a drawn distance starts a new path`() {
        givenDistanceDrawn()

        viewModel.onMapClick(POINT_C)

        assertEquals(listOf(POINT_C), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(MarkerData(POINT_C.toUiModel(), 0)), markers)
    }

    @Test
    fun `onDistanceFromAnyPositionSet clears map state and hides chart`() {
        givenDistanceDrawn()

        viewModel.onDistanceFromAnyPositionSet()

        assertTrue(viewModel.uiState.value.mapState.clearMap)
        assertTrue(viewModel.uiState.value.mapState.markers.isEmpty())
        assertTrue(viewModel.uiState.value.mapState.polylines.isEmpty())
        // An empty profile is what hides the chart
        assertEquals(emptyList<Coordinates>(), viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `a tap after a drawn distance drops its elevation profile`() {
        givenDistanceDrawn()
        viewModel.onElevationUpdateHandled()

        viewModel.onMapClick(POINT_C)

        assertEquals(emptyList<Coordinates>(), viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `setting the distance mode drops the elevation profile`() {
        givenDistanceDrawn()
        viewModel.onElevationUpdateHandled()

        viewModel.onDistanceFromAnyPositionSet()

        assertEquals(emptyList<Coordinates>(), viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `onConnectionIssueShown clears connection issue`() {
        viewModel.onConnectionIssueShown()

        assertFalse(viewModel.uiState.value.showConnectionIssue)
    }

    @Test
    fun `onErrorMessageShown clears error message`() {
        viewModel.onErrorMessageShown()

        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `undo is unavailable without points`() {

        assertFalse(viewModel.buttons.value.canUndo)
    }

    @Test
    fun `undo removes the last tapped point`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(1, markers.size)
        assertTrue(viewModel.buttons.value.canUndo)
    }

    @Test
    fun `undo after a long press reopens the path without its distance`() {
        givenDistanceDrawn()

        viewModel.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(MarkerData.InfoWindow.None), markers.map(MarkerData::infoWindow))
        assertEquals(emptyList<Coordinates>(), viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `a tap after undo adds to the reopened path`() {
        givenDistanceDrawn()
        viewModel.onUndoClick()

        viewModel.onMapClick(POINT_C)

        assertEquals(listOf(POINT_A, POINT_C), storedPath)
    }

    @Test
    fun `a long press after undo finishes the reopened path`() {
        givenDistanceDrawn()
        viewModel.onUndoClick()

        viewModel.onMapLongClick(POINT_C)

        assertEquals(listOf(POINT_A, POINT_C), drawnPath)
    }

    @Test
    fun `undoing the last point clears the map in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)

        viewModel.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertEquals(0, markers.size)
        assertFalse(viewModel.buttons.value.canUndo)
    }

    @Test
    fun `undo removes a searched starting point in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onPositionByNameResolved(POINT_A)

        viewModel.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `undo keeps the location as the start in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onUndoClick()

        assertEquals(listOf(LONDON, POINT_A), storedPath)
        assertEquals(2, markers.size)
    }

    @Test
    fun `undoing the only point after a long press clears the map in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapLongClick(POINT_A)

        viewModel.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertEquals(0, markers.size)
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertFalse(viewModel.buttons.value.canUndo)
    }

    @Test
    fun `undoing a searched place clears the map in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onPositionByNameResolved(POINT_A)

        viewModel.onUndoClick()

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `undo treats every point of a loaded distance as the user's`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapLongClick(POINT_C)
        val positions = listOf(Position(0.0, 0.0), Position(0.0, 1.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceToShowSelected(1L, "Home")

        viewModel.onUndoClick()

        assertEquals(listOf(POINT_A), storedPath)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `undo on a loaded distance leaves the stored distance whole`() = runTest {
        val positions = listOf(Position(0.0, 0.0), Position(0.0, 1.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceToShowSelected(1L, "Home")
        viewModel.onUndoClick()

        viewModel.onDistanceToShowSelected(1L, "Home")

        assertEquals(listOf(POINT_A, POINT_B), drawnPath)
    }

    @Test
    fun `hints follow the path back after undo`() {
        // A search and a second tap leave the earlier hints for later
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onPositionByNameResolved(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onUndoClick()
        assertEquals(MapHint.ADD_OR_FINISH, viewModel.hint.value)

        viewModel.onUndoClick()
        assertEquals(MapHint.START_ANYWHERE, viewModel.hint.value)
    }

    @Test
    fun `onDistancesLoadedHandled clears selected distance list`() {
        viewModel.onDistancesLoadedHandled()

        assertNull(viewModel.uiState.value.selectFromDistancesLoaded)
    }

    @Test
    fun `onCameraUpdateHandled clears camera update`() {
        viewModel.onCameraUpdateHandled()

        assertNull(viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `onSearchAddressHandled clears searchAddress`() {
        viewModel.onSearchAddressHandled()

        assertNull(viewModel.uiState.value.searchAddress)
    }

    @Test
    fun `onMapClearHandled clears map clear flag`() {
        viewModel.onMapClearHandled()

        assertFalse(viewModel.uiState.value.mapState.clearMap)
    }

    @Test
    fun `onInfoWindowClick toggles info view and handler clears it`() {
        viewModel.onInfoWindowClick()

        assertTrue(viewModel.uiState.value.openShowInfo)
    }

    @Test
    fun `onElevationUpdateHandled clears triggerElevationUpdate`() = runTest {
        viewModel.onElevationUpdateHandled()

        assertNull(viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `onLocationPermissionSnackbarShown clears snackbar`() {
        viewModel.onLocationPermissionSnackbarShown()

        assertFalse(viewModel.uiState.value.showLocationPermissionSnackbar)
    }

    @Test
    fun `onLocationPermissionRequestHandled clears request flag`() {
        viewModel.onLocationPermissionRequestHandled()

        assertFalse(viewModel.uiState.value.requestLocationPermission)
    }

    @Test
    fun `hints follow the path in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        assertEquals(MapHint.START_ANYWHERE, viewModel.hint.value)

        viewModel.onMapClick(POINT_A)
        assertEquals(MapHint.ADD_OR_FINISH, viewModel.hint.value)

        viewModel.onMapLongClick(POINT_B)
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)

        viewModel.onInfoWindowClick()
        assertEquals(MapHint.ADJUST_POINTS, viewModel.hint.value)

        viewModel.onMarkerDragEnd(0, MOVED)
        assertNull(viewModel.hint.value)
    }

    @Test
    fun `hints follow the location in current position mode`() = runTest {
        assertNull(viewModel.hint.value)

        givenLocationTracked()
        assertEquals(MapHint.WAITING_FOR_LOCATION, viewModel.hint.value)

        locations.emit(LONDON)
        assertEquals(MapHint.MEASURE_FROM_LOCATION, viewModel.hint.value)

        viewModel.onMapLongClick(POINT_A)
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)
    }

    @Test
    fun `hints that were followed are not shown again, not even on a reopened map`() = runTest {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapLongClick(POINT_B)

        viewModel = createViewModel()
        viewModel.onDistanceFromAnyPositionSet()
        assertNull(viewModel.hint.value)

        viewModel.onMapClick(POINT_A)
        assertNull(viewModel.hint.value)

        viewModel.onMapLongClick(POINT_B)
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)
    }

    @Test
    fun `a long press in current position mode retires its hint`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapLongClick(POINT_A)

        viewModel.onDistanceFromCurrentPositionSet()

        assertNull(viewModel.hint.value)
    }

    @Test
    fun `a search draws the distance but leaves the long press hint for later`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onPositionByNameResolved(POINT_A)
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)

        viewModel.onDistanceFromCurrentPositionSet()

        assertEquals(MapHint.MEASURE_FROM_LOCATION, viewModel.hint.value)
    }

    @Test
    fun `a search starts a path but leaves the tap hint for later`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onPositionByNameResolved(POINT_A)
        assertEquals(MapHint.ADD_OR_FINISH, viewModel.hint.value)

        viewModel.onDistanceFromAnyPositionSet()

        assertEquals(MapHint.START_ANYWHERE, viewModel.hint.value)
    }

    @Test
    fun `loading a distance leaves the earlier hints for later`() = runTest {
        val positions = listOf(Position(0.0, 0.0), Position(0.0, 1.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onDistanceToShowSelected(1L, "Home")
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)

        viewModel.onDistanceFromAnyPositionSet()

        assertEquals(MapHint.START_ANYWHERE, viewModel.hint.value)
    }

    @Test
    fun `onHintClosed retires the hint`() {
        viewModel.onDistanceFromAnyPositionSet()

        viewModel.onHintClosed(MapHint.START_ANYWHERE)

        assertNull(viewModel.hint.value)
    }

    @Test
    fun `a point can't be projected before there is a point to project from in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()

        assertFalse(viewModel.buttons.value.canProjectPoint)
    }

    @Test
    fun `a point can be projected once a point is placed in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()

        viewModel.onMapClick(POINT_A)

        assertTrue(viewModel.buttons.value.canProjectPoint)
    }

    @Test
    fun `a point can't be projected without a location in current position mode`() {
        assertFalse(viewModel.buttons.value.canProjectPoint)
    }

    @Test
    fun `a point can be projected from the location once it arrives in current position mode`() = runTest {
        givenLocationTracked()

        locations.emit(LONDON)

        assertTrue(viewModel.buttons.value.canProjectPoint)
    }

    @Test
    fun `a point can't be projected after the map is cleared in any position mode`() {
        givenDistanceDrawn()

        viewModel.onDistanceFromAnyPositionSet()

        assertFalse(viewModel.buttons.value.canProjectPoint)
    }

    @Test
    fun `onProjectPointClick opens the dialog in kilometres in the metric system`() {
        viewModel.onProjectPointClick()

        assertEquals(ProjectPointDialogUiModel("km"), viewModel.uiState.value.projectPointDialog)
    }

    @Test
    fun `onProjectPointClick opens the dialog in miles in the imperial system`() {
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.IMPERIAL)

        viewModel.onProjectPointClick()

        assertEquals(ProjectPointDialogUiModel("mi"), viewModel.uiState.value.projectPointDialog)
    }

    @Test
    fun `onProjectPointDismiss closes the dialog`() {
        viewModel.onProjectPointClick()

        viewModel.onProjectPointDismiss()

        assertNull(viewModel.uiState.value.projectPointDialog)
    }

    @Test
    fun `onProjectPoint draws the distance to the projected point from the last placed point`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)

        // A degree of arc along the equator, in kilometres
        viewModel.onProjectPoint(111.194927, 90.0)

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
    fun `onProjectPoint takes miles in the imperial system`() {
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(UnitSystem.IMPERIAL)
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)

        viewModel.onProjectPoint(3.0, 0.0)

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
    fun `onProjectPoint closes the dialog`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onProjectPointClick()

        viewModel.onProjectPoint(5.0, 45.0)

        assertNull(viewModel.uiState.value.projectPointDialog)
    }

    @Test
    fun `onProjectPoint starts from the device's location when the path is empty in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)

        viewModel.onProjectPoint(3.0, 45.0)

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
    fun `onProjectPoint in current position mode goes on from the last placed point`() = runTest {
        givenLocationTracked()
        locations.emit(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onProjectPoint(111.194927, 90.0)

        assertEquals(3, storedPath.size)
        assertEquals(listOf(POINT_A, POINT_B), storedPath.take(2))
        assertEquals(2.0, storedPath.last().longitude, 1e-6)
    }

    @Test
    fun `onProjectPoint extends a distance that is already drawn from its last point`() {
        givenDistanceDrawn()

        viewModel.onProjectPoint(111.194927, 90.0)

        assertEquals(3, storedPath.size)
        assertEquals(listOf(POINT_A, POINT_B), storedPath.take(2))
        assertEquals(2.0, storedPath.last().longitude, 1e-6)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `onProjectPoint can finish a path that has several tapped points`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onProjectPoint(111.194927, 90.0)

        assertEquals(3, storedPath.size)
        assertEquals(storedPath, drawnPath)
        // The next tap starts a new path, as after a long press
        viewModel.onMapClick(POINT_C)
        assertEquals(listOf(POINT_C), storedPath)
    }

    @Test
    fun `onProjectPoint does nothing without a point to start from in any position mode`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onProjectPointClick()

        viewModel.onProjectPoint(5.0, 45.0)

        assertEquals(emptyList<Coordinates>(), storedPath)
        assertNull(viewModel.uiState.value.projectPointDialog)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `onProjectPoint does nothing without a location in current position mode`() {
        viewModel.onProjectPoint(5.0, 45.0)

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onMarkerDragEnd moves an intermediate point of a drawn distance and measures it again`() {
        givenThreePointsDrawn()

        viewModel.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED, POINT_C), storedPath)
        assertEquals(storedPath, drawnPath)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
        assertEquals(storedPath, viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `the hint about the line of sight shows while its switch is on the screen`() {
        givenDistanceDrawn()
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)

        viewModel.onLineOfSightSwitchVisibilityChanged(true)
        assertEquals(MapHint.LINE_OF_SIGHT, viewModel.hint.value)

        viewModel.onLineOfSightSwitchVisibilityChanged(false)
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)
    }

    @Test
    fun `switching the line of sight retires its hint`() {
        givenDistanceDrawn()
        viewModel.onLineOfSightSwitchVisibilityChanged(true)

        viewModel.onLineOfSightSwitched()

        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)
    }

    @Test
    fun `moving a point retires the hint that teaches it, even before the details are opened`() {
        givenThreePointsDrawn()
        assertEquals(MapHint.OPEN_DETAILS, viewModel.hint.value)

        viewModel.onMarkerDragEnd(1, MOVED)
        viewModel.onInfoWindowClick()

        assertNull(viewModel.hint.value)
    }

    @Test
    fun `onMarkerDragEnd moves the last point of a drawn distance`() {
        givenDistanceDrawn()

        viewModel.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED), storedPath)
        assertEquals(storedPath, drawnPath)
        assertEquals(MovedUiModel, markers.last().position)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
    }

    @Test
    fun `onMarkerDragEnd moves the first point of a drawn distance in any position mode`() {
        givenDistanceDrawn()

        viewModel.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_B), storedPath)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `onMarkerDragEnd keeps the camera where it is`() {
        whenever(settingsRepository.getCameraAnimation()).thenReturn(CameraAnimation.Animate.Centre)
        givenDistanceDrawn()
        assertNotNull(viewModel.uiState.value.mapState.cameraUpdate)

        viewModel.onMarkerDragEnd(1, MOVED)

        assertNull(viewModel.uiState.value.mapState.cameraUpdate)
    }

    @Test
    fun `onMarkerDragEnd only redraws the markers while the user is still placing points`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)
        val elevationBefore = viewModel.uiState.value.triggerElevationUpdate

        viewModel.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_B), storedPath)
        assertEquals(listOf(MovedUiModel, POINT_B.toUiModel()), markers.map { it.position })
        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(elevationBefore, viewModel.uiState.value.triggerElevationUpdate)
        // The next tap goes on with the same path
        viewModel.onMapClick(POINT_C)
        assertEquals(listOf(MOVED, POINT_B, POINT_C), storedPath)
    }

    @Test
    fun `onMarkerDragEnd turns a distance loaded from the database into a manual one`() = runTest {
        val positions = listOf(Position(0.0, 1.0), Position(0.0, 2.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceToShowSelected(1L, "Home")

        viewModel.onMarkerDragEnd(0, MOVED)

        assertEquals(listOf(MOVED, POINT_C), storedPath)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(storedPath)), markers.last().infoWindow)
        assertTrue(viewModel.uiState.value.mapState.polylines.all { it.color == PolylineData.LineColor.GREEN })
    }

    @Test
    fun `onMarkerDragEnd moves a point that the user placed in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapClick(POINT_A)
        viewModel.onMapLongClick(POINT_B)

        viewModel.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(LONDON, MOVED, POINT_B), storedPath)
        assertEquals(storedPath, drawnPath)
    }

    @Test
    fun `onMarkerDragEnd leaves the device's location where it is in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)
        viewModel.onMapClick(POINT_A)
        viewModel.onMapLongClick(POINT_B)
        val mapState = viewModel.uiState.value.mapState

        viewModel.onMarkerDragEnd(0, MOVED)
        viewModel.onMarkerDrag(0, MOVED)

        assertEquals(listOf(LONDON, POINT_A, POINT_B), storedPath)
        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `onMarkerDragEnd ignores a point that is not there`() {
        givenDistanceDrawn()
        val mapState = viewModel.uiState.value.mapState

        viewModel.onMarkerDragEnd(2, MOVED)
        viewModel.onMarkerDragEnd(-1, MOVED)

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `onMarkerDragEnd does nothing when there are no points`() {
        viewModel.onMarkerDragEnd(0, MOVED)

        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    @Test
    fun `onMarkerDrag moves only the lines while the finger is down`() {
        givenDistanceDrawn()
        val markersBefore = markers
        val elevationBefore = viewModel.uiState.value.triggerElevationUpdate

        viewModel.onMarkerDrag(1, MOVED)

        assertEquals(listOf(POINT_A, MOVED), drawnPath)
        assertEquals(listOf(POINT_A, POINT_B), storedPath)
        assertEquals(markersBefore, markers)
        assertEquals(elevationBefore, viewModel.uiState.value.triggerElevationUpdate)
    }

    @Test
    fun `onMarkerDrag draws no lines while the user is still placing points`() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        viewModel.onMarkerDrag(1, MOVED)

        assertEquals(emptyList<Coordinates>(), drawnPath)
        assertEquals(listOf(POINT_A, POINT_B), storedPath)
    }

    @Test
    fun `onMarkerDrag ignores a point that is not there`() {
        givenDistanceDrawn()
        val mapState = viewModel.uiState.value.mapState

        viewModel.onMarkerDrag(5, MOVED)

        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `every tapped point has a draggable marker with the index of its point`() {
        viewModel.onDistanceFromAnyPositionSet()

        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)

        assertEquals(listOf(0, 1), markers.map { it.index })
        assertEquals(listOf(true, true), markers.map { it.isDraggable })
    }

    @Test
    fun `the marker of the device's location can't be dragged in current position mode`() = runTest {
        givenLocationTracked()
        locations.emit(LONDON)

        viewModel.onMapClick(POINT_A)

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

    @Test
    fun `a loaded distance keeps its first marker after a point is moved in current position mode`() = runTest {
        val positions = listOf(Position(0.0, 1.0), Position(0.0, 2.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceToShowSelected(1L, "Home")

        viewModel.onMarkerDragEnd(1, MOVED)

        assertEquals(listOf(0, 1), markers.map { it.index })
        assertEquals(listOf(POINT_B, MOVED), storedPath)
    }

    @Test
    fun `onUndoClick after a point was moved removes the last point and keeps the moved one`() {
        givenThreePointsDrawn()
        viewModel.onMarkerDragEnd(1, MOVED)

        viewModel.onUndoClick()

        assertEquals(listOf(POINT_A, MOVED), storedPath)
    }

    private fun createViewModel() =
        MainViewModel(
            getDistancesUseCase,
            getStoredDistancesUseCase,
            getPositionListUseCase,
            connectionManager,
            resourceProvider,
            settingsRepository,
            distanceModeRepository,
            LocationTracker(locationRepository, permissionChecker),
            coordinatesRepository,
            DistanceCalculator(),
            UnitFormatter(UnitConverter()),
            buildConfigProvider,
            MapStateMapper(context),
            MapLabelsMapper(UnitFormatter(UnitConverter()), resourceProvider),
            loadDistancesMapper,
            MapHintProcessor(hintRepository)
        )

    // Grants location and tracks it, as MainActivity does while started; emit to locations to deliver one
    private fun TestScope.givenLocationTracked() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)
        viewModel.onLocationPermissionChanged()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.trackLocation() }
    }

    // Draws POINT_A to POINT_B in any position mode
    @Test
    fun `a shape can be closed from three points on`() {
        viewModel.onDistanceFromAnyPositionSet()
        assertFalse(viewModel.buttons.value.canCloseShape)

        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)
        assertFalse(viewModel.buttons.value.canCloseShape)

        viewModel.onMapClick(APEX)
        assertTrue(viewModel.buttons.value.canCloseShape)
    }

    @Test
    fun `onCloseShapeClick draws the shape with its area and perimeter and leaves the camera and the points`() {
        givenShapeLabels()
        givenTriangleDrawn()
        val camera = viewModel.uiState.value.mapState.cameraUpdate

        viewModel.onCloseShapeClick()

        val mapState = viewModel.uiState.value.mapState
        assertEquals(TRIANGLE, storedPath)
        assertEquals(TRIANGLE, mapState.polygon?.points?.map { Coordinates(it.latitude, it.longitude) })
        assertEquals(PolylineData.LineColor.GREEN, mapState.polygon?.color)
        assertEquals(
            MarkerData.InfoWindow.Visible(title = areaLabelOf(TRIANGLE), snippet = perimeterLabelOf(TRIANGLE)),
            mapState.markers.last().infoWindow
        )
        assertEquals(camera, mapState.cameraUpdate)
        assertFalse(viewModel.buttons.value.canCloseShape)
    }

    @Test
    fun `onCloseShapeClick does nothing with fewer than three points`() {
        givenDistanceDrawn()
        val mapState = viewModel.uiState.value.mapState

        viewModel.onCloseShapeClick()

        assertNull(viewModel.uiState.value.mapState.polygon)
        assertEquals(mapState, viewModel.uiState.value.mapState)
    }

    @Test
    fun `onCloseShapeClick draws the lines too when the points are still being placed`() {
        givenShapeLabels()
        viewModel.onDistanceFromAnyPositionSet()
        TRIANGLE.forEach(viewModel::onMapClick)
        assertEquals(emptyList<Coordinates>(), drawnPath)

        viewModel.onCloseShapeClick()

        assertEquals(TRIANGLE, drawnPath)
        assertNotNull(viewModel.uiState.value.mapState.polygon)
    }

    @Test
    fun `onUndoClick on a closed shape opens it again and keeps all its points`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()

        viewModel.onUndoClick()

        assertEquals(TRIANGLE, storedPath)
        assertEquals(TRIANGLE, drawnPath)
        assertNull(viewModel.uiState.value.mapState.polygon)
        assertEquals(MarkerData.InfoWindow.Visible(distanceLabelOf(TRIANGLE)), markers.last().infoWindow)
        assertTrue(viewModel.buttons.value.canCloseShape)
    }

    @Test
    fun `onUndoClick after reopening a shape removes the last point`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()
        viewModel.onUndoClick()

        viewModel.onUndoClick()

        assertEquals(listOf(POINT_A, POINT_B), storedPath)
    }

    @Test
    fun `a long press on a closed shape adds a point and opens it`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()

        viewModel.onMapLongClick(POINT_C)

        assertEquals(TRIANGLE + POINT_C, storedPath)
        assertNull(viewModel.uiState.value.mapState.polygon)
    }

    @Test
    fun `a tap after closing a shape starts a new path`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()

        viewModel.onMapClick(POINT_C)

        assertEquals(listOf(POINT_C), storedPath)
        assertNull(viewModel.uiState.value.mapState.polygon)
        assertEquals(emptyList<Coordinates>(), drawnPath)
    }

    @Test
    fun `the shape follows a dragged corner and stays closed once it is dropped`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()
        val moved = listOf(POINT_A, POINT_B, MOVED)

        viewModel.onMarkerDrag(2, MOVED)
        assertEquals(moved, viewModel.uiState.value.mapState.polygon?.points?.map { Coordinates(it.latitude, it.longitude) })

        viewModel.onMarkerDragEnd(2, MOVED)

        assertEquals(moved, storedPath)
        assertEquals(moved, viewModel.uiState.value.mapState.polygon?.points?.map { Coordinates(it.latitude, it.longitude) })
        assertEquals(
            MarkerData.InfoWindow.Visible(title = areaLabelOf(moved), snippet = perimeterLabelOf(moved)),
            markers.last().infoWindow
        )
        assertFalse(viewModel.buttons.value.canCloseShape)
    }

    @Test
    fun `a corner dragged while the shape is open does not close it`() {
        givenTriangleDrawn()

        viewModel.onMarkerDrag(2, MOVED)

        assertNull(viewModel.uiState.value.mapState.polygon)
    }

    @Test
    fun `a stored distance replaces a closed shape and is open`() = runTest {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()
        val positions = listOf(Position(0.0, 1.0), Position(0.0, 2.0), Position(1.0, 2.0))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))

        viewModel.onDistanceToShowSelected(1L, "Home")

        assertNull(viewModel.uiState.value.mapState.polygon)
        assertTrue(viewModel.buttons.value.canCloseShape)
    }

    @Test
    fun `closing a stored distance makes it a manual one`() = runTest {
        givenShapeLabels()
        val positions = listOf(Position(0.0, 0.0), Position(0.0, 1.0), Position(1.0, 0.5))
        whenever(getPositionListUseCase(1L)).thenReturn(PositionListResult.Found(positions))
        viewModel.onDistanceToShowSelected(1L, "Home")

        viewModel.onCloseShapeClick()

        val mapState = viewModel.uiState.value.mapState
        assertEquals(PolylineData.LineColor.GREEN, mapState.polygon?.color)
        assertEquals(PolylineData.LineColor.GREEN, mapState.polylines.first().color)
    }

    @Test
    fun `changing the distance mode clears the shape`() {
        givenShapeLabels()
        givenTriangleDrawn()
        viewModel.onCloseShapeClick()

        viewModel.onDistanceFromCurrentPositionSet()

        assertNull(viewModel.uiState.value.mapState.polygon)
        assertEquals(emptyList<Coordinates>(), storedPath)
    }

    // Draws a triangle with two taps and a long press in any position mode, which is a path that can be closed
    private fun givenTriangleDrawn() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(TRIANGLE[0])
        viewModel.onMapClick(TRIANGLE[1])
        viewModel.onMapLongClick(TRIANGLE[2])
    }

    // The labels that tell the area and the perimeter, which the resources would write in the user's language
    private fun givenShapeLabels() {
        whenever(resourceProvider.get(eq(R.string.map_shape_area), anyVararg())).thenAnswer { "Area: ${it.getArgument<Any>(1)}" }
        whenever(resourceProvider.get(eq(R.string.map_shape_perimeter), anyVararg()))
            .thenAnswer { "Perimeter: ${it.getArgument<Any>(1)}" }
    }

    private fun areaLabelOf(shape: List<Coordinates>) =
        "Area: " + UnitFormatter(UnitConverter()).formatArea(DistanceCalculator().calculateArea(shape), UnitSystem.METRIC)

    private fun perimeterLabelOf(shape: List<Coordinates>) =
        "Perimeter: " + UnitFormatter(UnitConverter())
            .formatDistance(DistanceCalculator().calculatePerimeter(shape), UnitSystem.METRIC)

    private fun givenDistanceDrawn() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapLongClick(POINT_B)
    }

    // Draws POINT_A, POINT_B and POINT_C in any position mode
    private fun givenThreePointsDrawn() {
        viewModel.onDistanceFromAnyPositionSet()
        viewModel.onMapClick(POINT_A)
        viewModel.onMapClick(POINT_B)
        viewModel.onMapLongClick(POINT_C)
    }

    // The label that the map shows for a path, in the metric system the tests use
    private fun distanceLabelOf(path: List<Coordinates>) =
        UnitFormatter(UnitConverter()).formatDistance(DistanceCalculator().calculateTotalDistance(path), UnitSystem.METRIC)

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
