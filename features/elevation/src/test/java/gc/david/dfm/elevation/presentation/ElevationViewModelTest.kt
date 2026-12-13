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

package gc.david.dfm.elevation.presentation

import gc.david.dfm.core.coordinates.domain.DistanceCalculator
import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.core.settings.domain.SettingsRepository
import gc.david.dfm.core.units.domain.model.UnitSystem
import gc.david.dfm.core.units.presentation.UnitFormatter
import gc.david.dfm.elevation.domain.GetElevationByCoordinatesUseCase
import gc.david.dfm.elevation.domain.LineOfSightCalculator
import gc.david.dfm.elevation.domain.model.ElevationError
import gc.david.dfm.elevation.domain.model.ElevationResult
import gc.david.dfm.elevation.domain.model.LineOfSight
import gc.david.dfm.elevation.presentation.model.ElevationUiModel
import gc.david.dfm.elevation.presentation.model.LineOfSightUiModel
import gc.david.dfm.support.android.domain.ConnectionManager
import gc.david.dfm.support.test.CoroutineExtension
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.IOException

/**
 * Created by david on 11.01.17.
 */
class ElevationViewModelTest {

    @JvmField
    @RegisterExtension
    val coroutineExtension = CoroutineExtension()

    private val getElevationByCoordinatesUseCase = mock<GetElevationByCoordinatesUseCase>()
    private val connectionManager = mock<ConnectionManager>()
    private val settingsRepository = mock<SettingsRepository>()
    private val unitFormatter = mock<UnitFormatter>()
    private val distanceCalculator = mock<DistanceCalculator>()
    private val lineOfSightCalculator = mock<LineOfSightCalculator>()

    private val viewModel =
        ElevationViewModel(
            getElevationByCoordinatesUseCase,
            connectionManager,
            settingsRepository,
            unitFormatter,
            distanceCalculator,
            lineOfSightCalculator
        )

    @Test
    fun `hides chart when show elevation chart preference is false`() {
        whenever(settingsRepository.shouldShowElevationChart()).thenReturn(false)

        viewModel.onCoordinatesSelected(PATH)

        assertFalse(viewModel.uiState.value.showChart)
        verifyNoInteractions(getElevationByCoordinatesUseCase)
    }

    @Test
    fun `hides chart when no connection available`() {
        whenever(settingsRepository.shouldShowElevationChart()).thenReturn(true)
        whenever(connectionManager.isOnline()).thenReturn(false)

        viewModel.onCoordinatesSelected(PATH)

        assertFalse(viewModel.uiState.value.showChart)
        verifyNoInteractions(getElevationByCoordinatesUseCase)
    }

    @Test
    fun `hides chart without requesting elevation when there are no coordinates`() {
        givenChartEnabled()

        viewModel.onCoordinatesSelected(emptyList())

        assertFalse(viewModel.uiState.value.showChart)
        verifyNoInteractions(getElevationByCoordinatesUseCase)
    }

    @Test
    fun `shows chart with formatted samples when elevation is found`() = runTest {
        givenChartEnabled(UnitSystem.IMPERIAL, altitudeUnit = "ft")
        whenever(unitFormatter.formatAltitude(100.5, UnitSystem.IMPERIAL)).thenReturn(329.72)
        whenever(unitFormatter.formatAltitude(200.7, UnitSystem.IMPERIAL)).thenReturn(658.46)
        whenever(getElevationByCoordinatesUseCase(PATH)).thenReturn(ElevationResult.Found(listOf(100.5, 200.7)))

        viewModel.onCoordinatesSelected(PATH)

        assertEquals(ElevationUiModel(persistentListOf(329.72, 658.46), "ft"), viewModel.uiState.value.elevation)
        assertTrue(viewModel.uiState.value.showChart)
    }

    @Test
    fun `a path of two points has a clear line of sight in the units of the profile`() = runTest {
        givenChartEnabled(UnitSystem.IMPERIAL, altitudeUnit = "ft")
        givenElevation(PATH, SAMPLES)
        whenever(distanceCalculator.calculateTotalDistance(PATH)).thenReturn(1_500.0)
        // The calculation gets the metres, and the heights of a person looking at the ground
        whenever(lineOfSightCalculator.calculate(SAMPLES, 1_500.0, 1.7, 0.0))
            .thenReturn(LineOfSight.Clear(clearance = 4.0, sightLine = listOf(101.7, 118.0)))
        whenever(unitFormatter.formatAltitude(101.7, UnitSystem.IMPERIAL)).thenReturn(333.66)
        whenever(unitFormatter.formatAltitude(118.0, UnitSystem.IMPERIAL)).thenReturn(387.14)

        viewModel.onCoordinatesSelected(PATH)

        assertEquals(
            LineOfSightUiModel.Clear(persistentListOf(333.66, 387.14)),
            viewModel.uiState.value.elevation?.lineOfSight
        )
    }

    @Test
    fun `a blocked line of sight tells where it is blocked and how far it reaches, in the units of the settings`() =
        runTest {
            givenChartEnabled(UnitSystem.IMPERIAL, altitudeUnit = "ft")
            givenElevation(PATH, SAMPLES)
            whenever(distanceCalculator.calculateTotalDistance(PATH)).thenReturn(1_500.0)
            whenever(lineOfSightCalculator.calculate(SAMPLES, 1_500.0, 1.7, 0.0))
                .thenReturn(
                    LineOfSight.Blocked(
                        blockedIndex = 0.5,
                        blockedDistance = 11.0,
                        reachIndex = 1,
                        reachDistance = 750.0,
                        sightLine = listOf(101.7, 118.0)
                    )
                )
            whenever(unitFormatter.formatDistance(11.0, UnitSystem.IMPERIAL)).thenReturn("12.03 yd")
            whenever(unitFormatter.formatDistance(750.0, UnitSystem.IMPERIAL)).thenReturn("820.21 yd")
            whenever(unitFormatter.formatAltitude(101.7, UnitSystem.IMPERIAL)).thenReturn(333.66)
            whenever(unitFormatter.formatAltitude(118.0, UnitSystem.IMPERIAL)).thenReturn(387.14)

            viewModel.onCoordinatesSelected(PATH)

            assertEquals(
                LineOfSightUiModel.Blocked("12.03 yd", 0.5, "820.21 yd", 1, persistentListOf(333.66, 387.14)),
                viewModel.uiState.value.elevation?.lineOfSight
            )
        }

    @Test
    fun `the line of sight is off until the user turns it on`() = runTest {
        givenChartEnabled()
        givenElevation(PATH, SAMPLES)

        viewModel.onCoordinatesSelected(PATH)

        assertFalse(viewModel.uiState.value.elevation!!.isLineOfSightShown)
    }

    @Test
    fun `turning the line of sight on and off changes the chart without asking for the elevation again`() = runTest {
        givenChartEnabled()
        givenElevation(PATH, SAMPLES)
        viewModel.onCoordinatesSelected(PATH)

        viewModel.onLineOfSightToggled()
        assertTrue(viewModel.uiState.value.elevation!!.isLineOfSightShown)
        viewModel.onLineOfSightToggled()
        assertFalse(viewModel.uiState.value.elevation!!.isLineOfSightShown)

        verify(getElevationByCoordinatesUseCase, times(1)).invoke(any())
    }

    @Test
    fun `the next path keeps the line of sight on or off as the user left it`() = runTest {
        givenChartEnabled()
        givenElevation(PATH, SAMPLES)
        givenElevation(LATER_PATH, SAMPLES)
        viewModel.onCoordinatesSelected(PATH)
        viewModel.onLineOfSightToggled()

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertTrue(viewModel.uiState.value.elevation!!.isLineOfSightShown)
    }

    @Test
    fun `turning the line of sight on before there is a profile is remembered for the one that comes`() = runTest {
        givenChartEnabled()
        givenElevation(PATH, SAMPLES)

        viewModel.onLineOfSightToggled()
        assertNull(viewModel.uiState.value.elevation)
        viewModel.onCoordinatesSelected(PATH)

        assertTrue(viewModel.uiState.value.elevation!!.isLineOfSightShown)
    }

    @Test
    fun `a path that is not of two points has no line of sight`() = runTest {
        givenChartEnabled()
        val onePoint = listOf(Coordinates(1.0, 2.0))
        val threePoints = PATH + Coordinates(5.0, 6.0)
        givenElevation(onePoint, listOf(1.0))
        givenElevation(threePoints, listOf(1.0, 2.0, 3.0))

        viewModel.onCoordinatesSelected(onePoint)
        assertNull(viewModel.uiState.value.elevation?.lineOfSight)
        viewModel.onCoordinatesSelected(threePoints)
        assertNull(viewModel.uiState.value.elevation?.lineOfSight)

        verify(lineOfSightCalculator, never()).calculate(any(), any(), any(), any())
    }

    @Test
    fun `no line of sight when the calculation can't tell`() = runTest {
        givenChartEnabled()
        givenElevation(PATH, SAMPLES)
        whenever(lineOfSightCalculator.calculate(any(), any(), any(), any())).thenReturn(null)

        viewModel.onCoordinatesSelected(PATH)

        assertTrue(viewModel.uiState.value.showChart)
        assertNull(viewModel.uiState.value.elevation?.lineOfSight)
    }

    @Test
    fun `onShowChartHandled clears show chart flag`() = runTest {
        givenChartEnabled()
        whenever(getElevationByCoordinatesUseCase(PATH)).thenReturn(ElevationResult.Found(listOf(1.0)))
        viewModel.onCoordinatesSelected(PATH)

        viewModel.onShowChartHandled()

        assertFalse(viewModel.uiState.value.showChart)
    }

    @Test
    fun `does not show chart when there is no elevation data`() = runTest {
        givenChartEnabled()
        whenever(getElevationByCoordinatesUseCase(PATH)).thenReturn(ElevationResult.NoData)

        viewModel.onCoordinatesSelected(PATH)

        assertNull(viewModel.uiState.value.elevation)
        assertFalse(viewModel.uiState.value.showChart)
    }

    @Test
    fun `does not show chart when the request is rejected`() = runTest {
        givenChartEnabled()
        whenever(getElevationByCoordinatesUseCase(PATH))
            .thenReturn(ElevationResult.Rejected(ElevationError.OVER_QUERY_LIMIT))

        viewModel.onCoordinatesSelected(PATH)

        assertNull(viewModel.uiState.value.elevation)
        assertFalse(viewModel.uiState.value.showChart)
    }

    @Test
    fun `does not show chart when the use case throws`() = runTest {
        givenChartEnabled()
        whenever(getElevationByCoordinatesUseCase(PATH)).thenAnswer { throw IOException("Network error") }

        viewModel.onCoordinatesSelected(PATH)

        assertNull(viewModel.uiState.value.elevation)
        assertFalse(viewModel.uiState.value.showChart)
    }

    @Test
    fun `shows the latest path when an earlier request finishes later`() = runTest {
        givenChartEnabled()
        val earlierResult = CompletableDeferred<ElevationResult>()
        whenever(getElevationByCoordinatesUseCase(PATH)).doSuspendableAnswer { earlierResult.await() }
        whenever(getElevationByCoordinatesUseCase(LATER_PATH)).thenReturn(ElevationResult.Found(listOf(2.0)))
        viewModel.onCoordinatesSelected(PATH)
        viewModel.onCoordinatesSelected(LATER_PATH)

        earlierResult.complete(ElevationResult.Found(listOf(1.0)))

        assertEquals(ElevationUiModel(persistentListOf(2.0), "m"), viewModel.uiState.value.elevation)
    }

    @Test
    fun `does not show a pending request once the chart is turned off`() = runTest {
        givenChartEnabled()
        val pendingResult = CompletableDeferred<ElevationResult>()
        whenever(getElevationByCoordinatesUseCase(PATH)).doSuspendableAnswer { pendingResult.await() }
        viewModel.onCoordinatesSelected(PATH)
        whenever(settingsRepository.shouldShowElevationChart()).thenReturn(false)
        viewModel.onCoordinatesSelected(LATER_PATH)

        pendingResult.complete(ElevationResult.Found(listOf(1.0)))

        assertNull(viewModel.uiState.value.elevation)
        assertFalse(viewModel.uiState.value.showChart)
    }

    @Test
    fun `clears the previous profile when the next path is selected offline`() = runTest {
        givenPreviousProfileShown()
        whenever(connectionManager.isOnline()).thenReturn(false)

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    @Test
    fun `clears the previous profile when the chart is turned off`() = runTest {
        givenPreviousProfileShown()
        whenever(settingsRepository.shouldShowElevationChart()).thenReturn(false)

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    @Test
    fun `clears the previous profile when the next path has no elevation data`() = runTest {
        givenPreviousProfileShown()
        whenever(getElevationByCoordinatesUseCase(LATER_PATH)).thenReturn(ElevationResult.NoData)

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    @Test
    fun `clears the previous profile when the next request is rejected`() = runTest {
        givenPreviousProfileShown()
        whenever(getElevationByCoordinatesUseCase(LATER_PATH))
            .thenReturn(ElevationResult.Rejected(ElevationError.OVER_QUERY_LIMIT))

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    @Test
    fun `clears the previous profile when the next request throws`() = runTest {
        givenPreviousProfileShown()
        whenever(getElevationByCoordinatesUseCase(LATER_PATH)).thenAnswer { throw IOException("Network error") }

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    @Test
    fun `clears the previous profile while the next request is pending`() = runTest {
        givenPreviousProfileShown()
        val pendingResult = CompletableDeferred<ElevationResult>()
        whenever(getElevationByCoordinatesUseCase(LATER_PATH)).doSuspendableAnswer { pendingResult.await() }

        viewModel.onCoordinatesSelected(LATER_PATH)

        assertNull(viewModel.uiState.value.elevation)
    }

    private suspend fun givenPreviousProfileShown() {
        givenChartEnabled()
        whenever(getElevationByCoordinatesUseCase(PATH)).thenReturn(ElevationResult.Found(listOf(1.0)))
        viewModel.onCoordinatesSelected(PATH)
        viewModel.onShowChartHandled()
        assertEquals(ElevationUiModel(persistentListOf(1.0), "m"), viewModel.uiState.value.elevation)
    }

    private fun givenElevation(path: List<Coordinates>, samples: List<Double>) = runTest {
        whenever(getElevationByCoordinatesUseCase(path)).thenReturn(ElevationResult.Found(samples))
    }

    private fun givenChartEnabled(unitSystem: UnitSystem = UnitSystem.METRIC, altitudeUnit: String = "m") {
        whenever(settingsRepository.shouldShowElevationChart()).thenReturn(true)
        whenever(connectionManager.isOnline()).thenReturn(true)
        whenever(settingsRepository.getUnitSystemPreference()).thenReturn(unitSystem)
        whenever(unitFormatter.getAltitudeUnitLabel(unitSystem)).thenReturn(altitudeUnit)
        whenever(unitFormatter.formatAltitude(any(), any())).thenAnswer { it.arguments[0] as Double }
    }

    private companion object {

        val PATH = listOf(Coordinates(1.0, 2.0), Coordinates(3.0, 4.0))
        val SAMPLES = listOf(100.0, 120.0)
        val LATER_PATH = listOf(Coordinates(5.0, 6.0), Coordinates(7.0, 8.0))
    }
}
