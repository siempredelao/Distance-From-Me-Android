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

package gc.david.dfm.main.presentation.location

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.location.domain.LocationRepository
import gc.david.dfm.location.domain.PermissionChecker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class LocationTrackerTest {

    private val locationRepository = mock<LocationRepository>()
    private val locations = MutableSharedFlow<Coordinates>(extraBufferCapacity = 1)
    private val permissionChecker = mock<PermissionChecker>()
    private val tracker = LocationTracker(locationRepository, permissionChecker)
    private val firstLocations = mutableListOf<Coordinates>()

    @BeforeEach
    fun setup() {
        whenever(locationRepository.observeLocation()).thenReturn(locations)
    }

    @Test
    fun `starts without a location and without location access`() {
        assertNull(tracker.currentLocation.value)
        assertFalse(tracker.isPermissionGranted.value)
    }

    @Test
    fun `refreshPermission exposes a grant`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)

        tracker.refreshPermission()

        assertTrue(tracker.isPermissionGranted.value)
    }

    @Test
    fun `refreshPermission exposes a revocation`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true, false)
        tracker.refreshPermission()

        tracker.refreshPermission()

        assertFalse(tracker.isPermissionGranted.value)
    }

    @Test
    fun `isPermissionCurrentlyGranted reads the permission without exposing it`() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)

        assertTrue(tracker.isPermissionCurrentlyGranted())
        assertFalse(tracker.isPermissionGranted.value)
    }

    @Test
    fun `track does not observe the location without location access`() = runTest {
        givenTracking()

        verify(locationRepository, never()).observeLocation()
    }

    @Test
    fun `track keeps the last location it receives`() = runTest {
        givenGrantedAndTracking()

        locations.emit(LONDON)
        locations.emit(PARIS)

        assertEquals(PARIS, tracker.currentLocation.value)
    }

    @Test
    fun `track tells only the first location of the screen`() = runTest {
        givenGrantedAndTracking()

        locations.emit(LONDON)
        locations.emit(PARIS)

        assertEquals(listOf(LONDON), firstLocations)
    }

    @Test
    fun `track starts observing when location access is granted later`() = runTest {
        givenTracking()

        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)
        tracker.refreshPermission()
        locations.emit(LONDON)

        assertEquals(LONDON, tracker.currentLocation.value)
        assertEquals(listOf(LONDON), firstLocations)
    }

    @Test
    fun `track stops following the location when location access is revoked`() = runTest {
        givenGrantedAndTracking()
        locations.emit(LONDON)

        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(false)
        tracker.refreshPermission()
        locations.emit(PARIS)

        assertEquals(LONDON, tracker.currentLocation.value)
    }

    private fun TestScope.givenTracking() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { tracker.track { firstLocations += it } }
    }

    private fun TestScope.givenGrantedAndTracking() {
        whenever(permissionChecker.isLocationPermissionGranted()).thenReturn(true)
        tracker.refreshPermission()
        givenTracking()
    }

    private companion object {

        val LONDON = Coordinates(51.5074, -0.1278)
        val PARIS = Coordinates(48.8566, 2.3522)
    }
}
