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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * Follows the device's location for the map screen: it knows whether location access is granted and the last
 * position received. There is one per screen, so it starts again with it.
 */
class LocationTracker(
    private val locationRepository: LocationRepository,
    private val permissionChecker: PermissionChecker
) {

    private val _currentLocation = MutableStateFlow<Coordinates?>(null)

    /** The device's last known position, or null until the first location arrives. */
    val currentLocation: StateFlow<Coordinates?> = _currentLocation.asStateFlow()

    private val _isPermissionGranted = MutableStateFlow(false)

    /** Whether location access was granted the last time [refreshPermission] checked. */
    val isPermissionGranted: StateFlow<Boolean> = _isPermissionGranted.asStateFlow()

    // Tells the first position of the screen, which the map moves to
    private var appHasJustStarted = true

    /** Checks location access now, without changing what [isPermissionGranted] tells. */
    fun isPermissionCurrentlyGranted() = permissionChecker.isLocationPermissionGranted()

    /**
     * Checks location access again, as it may have changed: after the permission dialog, and on every resume, which
     * covers a grant made in the system settings.
     */
    fun refreshPermission() {
        _isPermissionGranted.value = permissionChecker.isLocationPermissionGranted()
    }

    /**
     * Follows the device's location while location access is granted, and tells [onFirstLocation] about the first
     * position of the screen. The caller chooses how long: MainActivity runs it while the screen is started, so
     * location updates stop in the background.
     */
    suspend fun track(onFirstLocation: (Coordinates) -> Unit) {
        isPermissionGranted.collectLatest { granted ->
            if (granted) {
                locationRepository.observeLocation().collect { coordinates ->
                    _currentLocation.value = coordinates

                    if (appHasJustStarted) {
                        appHasJustStarted = false
                        onFirstLocation(coordinates)
                    }
                }
            }
        }
    }
}
