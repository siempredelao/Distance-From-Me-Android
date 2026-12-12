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

package gc.david.dfm.main.presentation.screen

import androidx.compose.runtime.Immutable
import com.google.android.gms.maps.model.LatLng
import gc.david.dfm.address.presentation.model.AddressUiModel
import gc.david.dfm.main.presentation.model.MarkerData
import gc.david.dfm.main.presentation.model.SideNavigationItemId
import gc.david.dfm.onboarding.domain.model.MapHint

/**
 * Everything the user can do on [MainScreen], grouped by the part of the screen that offers it, so that each part
 * takes only its own. The lambdas are made once per Activity, which keeps the groups stable for Compose.
 */
@Immutable
data class MainScreenActions(
    val map: MapActions,
    val buttons: ButtonActions,
    val top: TopActions,
    val rail: RailActions,
    val dialogs: DialogActions
)

/** What the user does on the map itself. */
@Immutable
data class MapActions(
    val onMapClick: (LatLng) -> Unit,
    val onMapLongClick: (LatLng) -> Unit,
    val onMarkerClick: (MarkerData) -> Unit,
    val onMarkerDrag: (index: Int, position: LatLng) -> Unit,
    val onMarkerDragEnd: (index: Int, position: LatLng) -> Unit,
    val onCameraUpdateHandled: () -> Unit,
    val onMapClearHandled: () -> Unit
)

/** The buttons at the bottom right. */
@Immutable
data class ButtonActions(
    val onMyLocationClick: () -> Unit,
    val onUndoClick: () -> Unit,
    val onCloseShapeClick: () -> Unit,
    val onProjectPointClick: () -> Unit,
    val onShowChartClick: () -> Unit
)

/** The search bar, its hint and the chart under it. */
@Immutable
data class TopActions(
    val onSearchQuery: (String) -> Unit,
    val onHintClose: (MapHint) -> Unit,
    val onElevationChartClose: () -> Unit,
    val onLineOfSightToggle: () -> Unit
)

/** The navigation rail. */
@Immutable
data class RailActions(
    val onItemClick: (SideNavigationItemId) -> Unit
)

/** The dialogs over the map. */
@Immutable
data class DialogActions(
    val onDistanceSelected: (id: Long, name: String) -> Unit,
    val onRateAppClick: () -> Unit,
    val onDistanceSelectionDismiss: () -> Unit,
    val onAddressSelected: (AddressUiModel) -> Unit,
    val onAddressSuggestionsDismiss: () -> Unit,
    val onProjectPoint: (distance: Double, bearingInDegrees: Double) -> Unit,
    val onProjectPointDismiss: () -> Unit
)
