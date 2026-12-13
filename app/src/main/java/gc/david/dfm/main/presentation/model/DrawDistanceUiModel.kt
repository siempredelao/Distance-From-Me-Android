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
import gc.david.dfm.core.settings.domain.model.CameraAnimation

data class DrawDistanceUiModel(
    val positionList: List<Coordinates>,
    val distanceName: String,
    val formattedDistance: String,
    val source: Source,
    /** Whether the first point is the device's location, which only starts the path and isn't the user's to move. */
    val startsAtLocation: Boolean,
    val cameraAnimation: CameraAnimation,
    /** Set when the points are a closed shape, with a last leg back to the first point. */
    val closedShape: ClosedShapeUiModel? = null
) {

    enum class Source { MANUAL, DATABASE }
}