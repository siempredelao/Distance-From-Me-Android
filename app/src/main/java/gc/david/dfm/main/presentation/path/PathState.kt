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

import gc.david.dfm.core.coordinates.domain.model.Coordinates
import gc.david.dfm.main.presentation.model.MapUiState
import gc.david.dfm.main.presentation.model.ProjectPointDialogUiModel

/**
 * What [PathEditor] has to tell the screen: how the map draws the path, when the elevation must be measured, and the
 * dialog that projects a point.
 */
data class PathState(
    val mapState: MapUiState = MapUiState(),
    val triggerElevationUpdate: List<Coordinates>? = null,
    /** The dialog to project a point is open while this is not null. */
    val projectPointDialog: ProjectPointDialogUiModel? = null
)
