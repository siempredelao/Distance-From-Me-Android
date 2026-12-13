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

package gc.david.dfm.main.presentation.components

import androidx.compose.runtime.Immutable
import com.google.android.gms.maps.model.LatLng
import gc.david.dfm.main.presentation.model.MarkerData

/** What the user does on the map that [MapContent] draws. */
@Immutable
data class MapActions(
    val onMapClick: (LatLng) -> Unit,
    val onMapLongClick: (LatLng) -> Unit,
    val onMarkerClick: (MarkerData) -> Unit,
    val onMarkerDrag: (index: Int, position: LatLng) -> Unit,
    val onMarkerDragEnd: (index: Int, position: LatLng) -> Unit,
    val onCameraUpdateHandled: () -> Unit,
    val onMapClearHandled: () -> Unit,
    val onMapLoaded: () -> Unit
)
