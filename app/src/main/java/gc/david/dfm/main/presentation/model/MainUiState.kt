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

package gc.david.dfm.main.presentation.model

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.distance.domain.model.DistanceMode
import kotlinx.collections.immutable.ImmutableList

data class MainUiState(
    val mapState: MapUiState = MapUiState(),
    val distanceMode: DistanceMode = DistanceMode.FROM_CURRENT_POINT,
    val sideNavigationState: SideNavigationUiState = SideNavigationUiState(),
    val showConnectionIssue: Boolean = false,
    val errorMessage: String? = null,
    val selectFromDistancesLoaded: ImmutableList<DistanceSelectionUiModel>? = null,
    val searchAddress: String? = null,
    val showLocationPermissionSnackbar: Boolean = false,
    val requestLocationPermission: Boolean = false,
    val isLocationPermissionGranted: Boolean = false,
    val isMyLocationButtonVisible: Boolean = false,
    val openShowInfo: Boolean = false,
    val triggerElevationUpdate: List<Coordinates>? = null,
    /** The dialog to project a point is open while this is not null. */
    val projectPointDialog: ProjectPointDialogUiModel? = null,
)
